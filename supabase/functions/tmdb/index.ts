// CueList — a deliberately narrow TMDB proxy.
//
// WHY THIS EXISTS
// The app used to carry a TMDB key compiled into it. An APK is a zip, so every copy handed
// to anybody was the key handed to them too: one shared secret, one quota, revocable by TMDB
// the moment somebody abused it. The key lives here instead, as a function secret, and never
// leaves the server. It can also be rotated without shipping a new version of the app.
//
// WHAT IT IS NOT
// It is not a general TMDB proxy and must never become one. It forwards five request shapes
// and nothing else, it builds every outgoing URL itself from values it has validated, and it
// never passes a caller-supplied URL, host or path through to fetch. That is what stops this
// from being an open relay for anyone who finds the address, and an SSRF hole against the
// rest of the project.
//
// WHAT IT DOES NOT SOLVE
// Anyone who unzips the APK still has the project's publishable key and can call this
// endpoint directly. The ceilings below raise the cost of abusing the quota; they do not
// make it impossible. Treat them as a speed bump, not a lock.

const TMDB = "https://api.themoviedb.org/3";
const KEY = Deno.env.get("TMDB_API_KEY") ?? "";

// OMDb, for the one thing TMDB does not carry: the Rotten Tomatoes percentage, and the
// Metacritic score beside it. Same reasoning as the TMDB key above -- it lives here, not in
// the APK -- but a much tighter budget. The free tier is a thousand requests a DAY across
// everyone using this build, where TMDB allows about that many a minute. The app is expected
// to ask once per title and keep the answer; the ceiling below is what stops a bug or a
// prodder from spending the day's allowance in a couple of minutes.
const OMDB = "https://www.omdbapi.com/";
const OMDB_KEY = Deno.env.get("OMDB_API_KEY") ?? "";

const CORS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
};

const JSON_HEADERS = { ...CORS, "Content-Type": "application/json" };

// ------------------------------------------------------------------ ceilings
//
// Two sliding windows, both held in memory.
//
// Be clear about what this is worth. Edge functions run as many short-lived isolates, each
// with its own memory and no view of the others, so these counters are per-isolate and are
// lost whenever one is recycled. A determined attacker spread across addresses and isolates
// gets through. What this does stop is the realistic case: one client in a retry loop, a
// script hammering the endpoint it found in the APK, or a bug in our own app — each of which
// would otherwise eat the whole TMDB quota before anybody noticed.
//
// A counter table in Postgres would be exact across isolates. It would also put a write on
// the project's database for every keystroke anyone types into the search box, on a database
// that serves more than this app. That is a worse trade for a personal tracker.

// 30 was set against a person typing into a search box, and throttled the app instead. A
// first run over a list somebody pasted asks about every title on it -- two calls each, a
// name and then its episodes -- so a list of sixty is a hundred and twenty requests that are
// all legitimate and all from one address. At 30 a minute the sweep spent its allowance on
// the first fifteen titles and left the rest painted, which is the bug this number caused.
// 120 still stops a runaway loop and a script prodding the endpoint out of the APK, which is
// what the ceiling is actually for; the app itself now waits out a 429 rather than giving up,
// so a list long enough to reach even this one still finishes.
const PER_ADDRESS = 120; // requests
const PER_ISOLATE = 600; // requests, across every address this isolate happens to serve
const WINDOW_MS = 60_000;

// A fraction of the TMDB allowance, because the daily budget behind it is about a
// thousandth. This is a speed bump against a loop, not the real protection: no per-minute
// ceiling can guard a per-day budget, and what actually guards it is the table below, which
// means a title is asked about once for everybody rather than once per person.
//
// Counted in its own bucket, keyed by [omdbBucket]. Sharing the address's ordinary bucket
// meant a dozen searches used up the score allowance and scores quietly stopped appearing
// for the rest of the minute -- and a single screen of results is eight of them.
const OMDB_PER_ADDRESS = 20;

const omdbBucket = (address: string): string => `omdb:${address}`;

/**
 * Where a kept answer lives, and how long it stands.
 *
 * Both of these are injected into every edge function by the platform; neither is ever
 * returned to a caller or written to a log. The service role is what lets this function
 * read and write a table the app itself is not permitted to touch.
 */
const SUPA_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SERVICE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";

/** The most ids one call will answer about: a long filmography, and no more. */
const BATCH_IDS = 60;

/**
 * The most unknown titles one call will go and fetch.
 *
 * Small on purpose. See the note on the batch route: this is the number that stops one
 * search emptying a shared daily allowance.
 */
const BATCH_FILLS = 6;

/**
 * Ninety days. A Tomatometer moves by a point a year once a film is out, so this is less
 * about freshness than about eventually picking up the score of something that had none on
 * the day it was first asked about.
 */
const KEEP_MS = 90 * 24 * 60 * 60 * 1000;

type Scores = { tomato: number; metacritic: number };

const whole = (n: number): number => Math.max(0, Math.min(100, Number.isFinite(n) ? n | 0 : 0));

/**
 * What we already know about a title, or null if we do not know it or it has gone stale.
 *
 * A failure here is never fatal: it returns null and the caller goes and asks, which is the
 * same thing it would have done on a miss. The cache is an economy, not a dependency.
 */
async function kept(sourceId: string): Promise<Scores | null> {
  if (!SUPA_URL || !SERVICE_KEY) return null;
  try {
    const url = new URL(`${SUPA_URL}/rest/v1/cuelist_ratings`);
    url.searchParams.set("source_id", `eq.${sourceId}`);
    url.searchParams.set("select", "tomato,metacritic,checked_at");
    url.searchParams.set("limit", "1");
    const r = await fetch(url, {
      headers: { apikey: SERVICE_KEY, Authorization: `Bearer ${SERVICE_KEY}` },
      signal: AbortSignal.timeout(5_000),
    });
    if (!r.ok) return null;
    const rows = await r.json();
    const row = Array.isArray(rows) ? rows[0] : null;
    if (!row) return null;
    if (Date.now() - Date.parse(row.checked_at) > KEEP_MS) return null;
    return { tomato: whole(row.tomato), metacritic: whole(row.metacritic) };
  } catch {
    return null;
  }
}

/**
 * The same, for a screenful of results at once.
 *
 * A search shows dozens of rows and each one wants two numbers. Asked one at a time that is
 * one request per row from the phone and one table read per row here, for a screen somebody
 * scrolls past in a second. Asked together it is a single `in` query, and the phone makes
 * one call whatever the screen is showing.
 *
 * Returns only what is known and fresh; a missing key means "not known", which the caller
 * reads as "draw no score" rather than as an error.
 */
async function keptMany(ids: string[]): Promise<Record<string, Scores>> {
  const out: Record<string, Scores> = {};
  if (!SUPA_URL || !SERVICE_KEY || ids.length === 0) return out;
  try {
    const url = new URL(`${SUPA_URL}/rest/v1/cuelist_ratings`);
    // Quoted, because the ids contain a slash and PostgREST splits this list on commas.
    url.searchParams.set("source_id", `in.(${ids.map((i) => `"${i}"`).join(",")})`);
    url.searchParams.set("select", "source_id,tomato,metacritic,checked_at");
    const r = await fetch(url, {
      headers: { apikey: SERVICE_KEY, Authorization: `Bearer ${SERVICE_KEY}` },
      signal: AbortSignal.timeout(5_000),
    });
    if (!r.ok) return out;
    const rows = await r.json();
    if (!Array.isArray(rows)) return out;
    for (const row of rows) {
      if (Date.now() - Date.parse(row.checked_at) > KEEP_MS) continue;
      out[row.source_id] = {
        tomato: whole(row.tomato),
        metacritic: whole(row.metacritic),
      };
    }
  } catch {
    // An empty map, which is the same as knowing nothing. The rows draw without scores.
  }
  return out;
}

/** Write what we learned, so the next person to search for it pays nothing. */
async function keep(sourceId: string, imdbId: string, s: Scores): Promise<void> {
  if (!SUPA_URL || !SERVICE_KEY) return;
  try {
    await fetch(`${SUPA_URL}/rest/v1/cuelist_ratings`, {
      method: "POST",
      headers: {
        apikey: SERVICE_KEY,
        Authorization: `Bearer ${SERVICE_KEY}`,
        "Content-Type": "application/json",
        Prefer: "resolution=merge-duplicates",
      },
      body: JSON.stringify({
        source_id: sourceId,
        imdb_id: imdbId,
        tomato: s.tomato,
        metacritic: s.metacritic,
        checked_at: new Date().toISOString(),
      }),
      signal: AbortSignal.timeout(5_000),
    });
  } catch {
    // Losing the write costs one future request, not this answer.
  }
}

/** The IMDb id TMDB holds for one of its own titles, or "" if it holds none. */
async function imdbFor(kind: string, id: string): Promise<string> {
  try {
    const url = new URL(`${TMDB}/${kind}/${id}/external_ids`);
    url.searchParams.set("api_key", KEY);
    const r = await fetch(url, {
      headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(8_000),
    });
    if (!r.ok) return "";
    const o = await r.json();
    const got = typeof o?.imdb_id === "string" ? o.imdb_id : "";
    return /^tt[0-9]{1,9}$/.test(got) ? got : "";
  } catch {
    return "";
  }
}

/**
 * What the critics said, from OMDb.
 *
 * A title nobody has scored comes back as two noughts rather than as null, because that is a
 * real answer worth keeping: without it an obscure film is asked about every single time
 * somebody scrolls past it, which is exactly how a thousand a day disappears.
 */
async function askOmdb(imdbId: string): Promise<Scores | null> {
  try {
    const url = new URL(OMDB);
    url.searchParams.set("i", imdbId);
    url.searchParams.set("apikey", OMDB_KEY);
    const r = await fetch(url, {
      headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(8_000),
    });
    if (!r.ok) return null;
    const o = await r.json();
    if (o?.Response === "False") return { tomato: 0, metacritic: 0 };
    let tomato = 0;
    const list = Array.isArray(o?.Ratings) ? o.Ratings : [];
    for (const x of list) {
      if (x?.Source === "Rotten Tomatoes") tomato = parseInt(String(x?.Value ?? ""), 10);
    }
    return { tomato: whole(tomato), metacritic: whole(parseInt(String(o?.Metascore ?? ""), 10)) };
  } catch {
    return null;
  }
}

const hits = new Map<string, number[]>();

/** Records one hit and says whether the caller is over, with seconds until it clears. */
function overLimit(address: string, ceiling = PER_ADDRESS): number {
  const now = Date.now();
  const cutoff = now - WINDOW_MS;

  // Prune first, so an idle isolate does not hold addresses for ever. Doing it on every
  // request keeps the map the size of current traffic rather than of all traffic ever seen.
  let total = 0;
  for (const [key, times] of hits) {
    const live = times.filter((t) => t > cutoff);
    if (live.length === 0) hits.delete(key);
    else {
      hits.set(key, live);
      total += live.length;
    }
  }

  const mine = hits.get(address) ?? [];
  if (mine.length >= ceiling) {
    return Math.max(1, Math.ceil((mine[0] + WINDOW_MS - now) / 1000));
  }
  if (total >= PER_ISOLATE) return Math.ceil(WINDOW_MS / 1000);

  mine.push(now);
  hits.set(address, mine);
  return 0;
}

/**
 * Who is calling, as well as we can tell.
 *
 * x-forwarded-for is set by the platform in front of us and its first entry is the client.
 * It can be spoofed by anyone talking to us directly, which is one more reason the ceilings
 * above are a speed bump: we fall back to one shared bucket when there is no header at all,
 * so a caller hiding its address gets the strictest treatment rather than the loosest.
 */
function caller(req: Request): string {
  const fwd = req.headers.get("x-forwarded-for");
  return fwd?.split(",")[0]?.trim() || "unknown";
}

function fail(status: number, message: string): Response {
  return new Response(JSON.stringify({ error: message }), {
    status,
    headers: JSON_HEADERS,
  });
}

/**
 * Turns what the caller asked for into a URL we are willing to fetch, or null.
 *
 * Everything is rebuilt from scratch: the caller's string is matched against a pattern and
 * then thrown away, so nothing it contains can reach the outgoing request except the pieces
 * named here. A caller cannot reach another host, another path, or another query parameter.
 */
type Aim = { url: URL; from: "tmdb" | "omdb" };

function target(path: string, params: URLSearchParams): Aim | null {
  // What everyone else made of it, from the one source that carries Rotten Tomatoes.
  // Keyed by IMDb id, which TMDB hands us in external_ids, so the app never has to search
  // OMDb by name and never has to guess which film it got. The id's shape is checked and
  // then the URL is written here, like every other route: "tt" and up to nine digits is the
  // whole of what a caller can influence.
  const rated = /^ratings\/(tt[0-9]{1,9})$/.exec(path);
  if (rated) {
    const url = new URL(OMDB);
    url.searchParams.set("i", rated[1]);
    return { url, from: "omdb" };
  }

  if (path === "search/multi") {
    const q = (params.get("query") ?? "").trim();
    if (!q || q.length > 120) return null;
    const url = new URL(`${TMDB}/search/multi`);
    url.searchParams.set("query", q);
    url.searchParams.set("include_adult", "false");
    return { url, from: "tmdb" };
  }

  // Popular work in a few genres, for the opening screens. Everything the caller sends is
  // checked against a pattern and then discarded: only a comma-separated list of plain
  // numbers survives, so no caller can reach another parameter, another path or another host
  // through this. sort_by and the vote floor are ours, not theirs, which is what stops this
  // becoming a general query interface onto TMDB.
  if (path === "discover/movie" || path === "discover/tv") {
    // "," is AND to TMDB and "|" is OR. Both are allowed through because both are harmless
    // once the shape is this strict, and the app wants OR: somebody who picked four genres
    // wants well-known work from any of them, not the rare thing that is all four at once.
    //
    // Empty is allowed now, and means no genre constraint. The browse screen can ask for an
    // age without a genre -- "anything, but nothing 18+" is a whole question on its own --
    // and before this that request had no route and fell back to trending, which cannot be
    // filtered at all.
    const genres = (params.get("with_genres") ?? "").trim();
    if (genres && !/^[0-9]{1,6}([,|][0-9]{1,6}){0,9}$/.test(genres)) return null;

    // One of two words, or nothing. The word chooses between values written here; none of
    // the caller's text reaches the outgoing URL, which is the rule this whole function is
    // built on. TMDB spells the same question differently on each side -- G..NC-17 for a
    // film, TV-Y..TV-MA for a series -- and knows only the American ratings well enough to
    // filter by, so the country is fixed here too rather than guessed from the phone.
    const age = (params.get("age") ?? "").trim();
    if (age !== "" && age !== "adult" && age !== "family") return null;

    const url = new URL(`${TMDB}/${path}`);
    if (genres) url.searchParams.set("with_genres", genres);
    url.searchParams.set("sort_by", "popularity.desc");
    url.searchParams.set("include_adult", "false");
    // Without a floor the first page is thick with things nobody has heard of, which makes a
    // poor first screen: somebody picking four titles should recognise what they are offered.
    url.searchParams.set("vote_count.gte", "300");
    if (age) {
      const tv = path === "discover/tv";
      url.searchParams.set("certification_country", "US");
      if (age === "adult") url.searchParams.set("certification.gte", tv ? "TV-MA" : "R");
      else url.searchParams.set("certification.lte", tv ? "TV-14" : "PG-13");
    }
    return { url, from: "tmdb" };
  }

  // What TMDB itself says is trending right now. The opening screen asks for this rather
  // than for discover, because discover sorted by popularity returns the same evergreen
  // blockbusters for months, and the point of that screen is to look alive. Nothing of the
  // caller's survives but the two words below, each checked against a fixed set.
  const trend = /^trending\/(all|movie|tv)\/(day|week)$/.exec(path);
  if (trend) {
    const url = new URL(`${TMDB}/trending/${trend[1]}/${trend[2]}`);
    url.searchParams.set("include_adult", "false");
    return { url, from: "tmdb" };
  }

  // Everything one person has been in, for a search that is a name rather than a title.
  // Only the id survives from the caller, and the rest of the path is written here, so this
  // reaches person/<id>/combined_credits and nothing else under person/.
  const credits = /^person\/([0-9]{1,9})\/combined_credits$/.exec(path);
  if (credits) {
    return { url: new URL(`${TMDB}/person/${credits[1]}/combined_credits`), from: "tmdb" };
  }

  // "movie/693134" and "tv/95396" are the only other shapes the app ever asks for.
  const detail = /^(movie|tv)\/([0-9]{1,9})$/.exec(path);
  if (detail) {
    const url = new URL(`${TMDB}/${detail[1]}/${detail[2]}`);
    // The title page wants the cast, the IMDb id and the age rating, and TMDB will put all
    // three inside this one answer rather than three more round trips on a phone connection.
    //
    // Written here rather than forwarded from the caller, which keeps the rule this whole
    // function exists for: nothing the caller sent reaches the outgoing request. It also
    // means only one place has to know that age ratings live under a different name on each
    // side -- release_dates for a film, content_ratings for a series -- and that TMDB drops
    // an append it does not recognise without a word of complaint, which is exactly how a
    // series quietly ends up with no certificate.
    const age = detail[1] === "movie" ? "release_dates" : "content_ratings";
    // videos rides along for the same reason as the rest: the title page wants a trailer and
    // a second round trip on a phone connection to learn there isn't one is a second round
    // trip wasted. TMDB returns an empty list rather than an error when it has none.
    url.searchParams.set("append_to_response", `credits,external_ids,videos,${age}`);
    return { url, from: "tmdb" };
  }

  return null;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: CORS });
  if (req.method !== "GET" && req.method !== "POST") {
    return fail(405, "Use GET.");
  }

  // Shape is checked before configuration: a request this proxy would never forward is a bad
  // request whatever the server happens to hold, and answering 503 to it would tell a prodder
  // something about the deployment while hiding that they were refused on their own merits.
  const asked = new URL(req.url);
  const path = (asked.searchParams.get("path") ?? "").replace(/^\/+/, "");

  // Scores for a whole screen of results, in one request.
  //
  // Neither ratings route is a straight relay, because the app holds a TMDB id and OMDb only
  // knows IMDb ids; resolving between them on the device would cost a request per row of
  // every search. Here it costs nothing the second time anybody asks, for anybody.
  //
  // How many misses one call is allowed to chase is the whole design here. Chasing all of
  // them would let a single search for a prolific actor spend forty of the day's thousand
  // OMDb requests in one go. Chasing none would mean a title never gets its score unless
  // somebody opens it. So a call fills a few and leaves the rest: the screen draws at once
  // from what is known, and the gaps close over the next few searches, which is the right
  // trade when the cache is shared by everybody and lasts three months.
  if (path === "ratings") {
    const hold = overLimit(caller(req));
    if (hold > 0) {
      return new Response(
        JSON.stringify({ error: "Too many requests just now. Try again shortly." }),
        { status: 429, headers: { ...JSON_HEADERS, "Retry-After": String(hold) } },
      );
    }

    const wanted = (asked.searchParams.get("ids") ?? "")
      .split(",")
      .map((s) => s.trim())
      .filter((s) => /^(movie|tv)\/[0-9]{1,9}$/.test(s));
    if (wanted.length === 0) return fail(400, "No titles asked about.");

    // Duplicates cost a slot each otherwise, and a search can easily repeat an id.
    const ids = [...new Set(wanted)].slice(0, BATCH_IDS);
    const known = await keptMany(ids);

    const misses = ids.filter((i) => !(i in known));
    if (KEY && OMDB_KEY) {
      let spent = 0;
      for (const id of misses) {
        if (spent >= BATCH_FILLS) break;
        if (overLimit(omdbBucket(caller(req)), OMDB_PER_ADDRESS) > 0) break;
        const [kind, tmdbId] = id.split("/");
        const imdbId = await imdbFor(kind, tmdbId);
        if (!imdbId) continue;
        const got = await askOmdb(imdbId);
        if (!got) continue;
        await keep(id, imdbId, got);
        known[id] = got;
        spent += 1;
      }
    }

    return new Response(JSON.stringify(known), {
      headers: { ...JSON_HEADERS, "Cache-Control": "public, max-age=3600" },
    });
  }

  const mine = /^ratings\/(movie|tv)\/([0-9]{1,9})$/.exec(path);
  if (mine) {
    const sourceId = `${mine[1]}/${mine[2]}`;

    // The ordinary ceiling, not the OMDb one: a kept answer costs a read of our own table
    // and nothing upstream, and a search showing eight rows would trip a twelve-a-minute
    // limit before the first screenful had finished drawing.
    const hold = overLimit(caller(req));
    if (hold > 0) {
      return new Response(
        JSON.stringify({ error: "Too many requests just now. Try again shortly." }),
        { status: 429, headers: { ...JSON_HEADERS, "Retry-After": String(hold) } },
      );
    }

    const known = await kept(sourceId);
    if (known) {
      return new Response(JSON.stringify({ ...known, kept: true }), {
        headers: { ...JSON_HEADERS, "Cache-Control": "public, max-age=86400" },
      });
    }

    if (!KEY || !OMDB_KEY) {
      return fail(503, "This server cannot look up scores just now.");
    }

    // Only a miss spends the daily allowance, so only a miss is counted against it. Over the
    // ceiling we answer "nothing known" rather than an error: the row simply shows no score,
    // which is what it would show for an unscored film anyway, and nothing is written down
    // so the real answer is still there to be fetched later.
    if (overLimit(omdbBucket(caller(req)), OMDB_PER_ADDRESS) > 0) {
      return new Response(JSON.stringify({ tomato: 0, metacritic: 0, kept: false }), {
        headers: { ...JSON_HEADERS, "Cache-Control": "no-store" },
      });
    }

    const imdbId = await imdbFor(mine[1], mine[2]);
    if (!imdbId) {
      // TMDB knows this title and has no IMDb id for it. That will not change today, and
      // writing it down stops us resolving it again on every search that returns it.
      await keep(sourceId, "", { tomato: 0, metacritic: 0 });
      return new Response(JSON.stringify({ tomato: 0, metacritic: 0, kept: false }), {
        headers: JSON_HEADERS,
      });
    }

    const got = await askOmdb(imdbId);
    if (!got) return fail(502, "OMDb did not answer.");
    await keep(sourceId, imdbId, got);
    return new Response(JSON.stringify({ ...got, kept: false }), {
      headers: { ...JSON_HEADERS, "Cache-Control": "public, max-age=86400" },
    });
  }

  const aim = target(path, asked.searchParams);
  if (!aim) return fail(400, "That is not a request this proxy forwards.");
  const { url, from } = aim;

  const key = from === "omdb" ? OMDB_KEY : KEY;
  if (!key) {
    // Said plainly, because the app shows this to somebody who cannot do anything about it
    // and the person who can needs to recognise it instantly in a log. A missing OMDb key is
    // not a missing TMDB key: one loses the scores, the other loses search altogether, and a
    // log that says which is which saves somebody an hour.
    return fail(
      503,
      from === "omdb"
        ? "This server has no OMDb key set. Scores are unavailable."
        : "This server has no TMDB key set. Film search is unavailable.",
    );
  }

  // Counted only once a request is one we would really forward, so a prodder trying paths we
  // refuse cannot spend somebody else's allowance, and a 400 costs no quota.
  const who = caller(req);
  const wait = from === "omdb"
    ? overLimit(omdbBucket(who), OMDB_PER_ADDRESS)
    : overLimit(who, PER_ADDRESS);
  if (wait > 0) {
    return new Response(
      JSON.stringify({ error: "Too many searches just now. Try again shortly." }),
      { status: 429, headers: { ...JSON_HEADERS, "Retry-After": String(wait) } },
    );
  }

  // Each service spells it its own way.
  url.searchParams.set(from === "omdb" ? "apikey" : "api_key", key);

  try {
    const upstream = await fetch(url, {
      headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(10_000),
    });
    const body = await upstream.text();

    // TMDB's own status is passed through, so the app can tell "no results" from "rate
    // limited" from "the key was revoked". The body is forwarded untouched, which is what
    // lets the parsers in Lookup.kt stay exactly as they were.
    return new Response(body, {
      status: upstream.status,
      headers: {
        ...JSON_HEADERS,
        // Searches are typed one keystroke apart and details never change; a minute of
        // cache at the edge takes a noticeable bite out of the quota. A score moves by
        // fractions over months and the budget behind it is a thousand a day, so that one
        // is held for six hours.
        "Cache-Control": from === "omdb"
          ? "public, max-age=21600"
          : "public, max-age=60",
      },
    });
  } catch (e) {
    const service = from === "omdb" ? "OMDb" : "TMDB";
    const why = e instanceof Error && e.name === "TimeoutError"
      ? `${service} did not answer in time.`
      : `${service} could not be reached.`;
    return fail(502, why);
  }
});
