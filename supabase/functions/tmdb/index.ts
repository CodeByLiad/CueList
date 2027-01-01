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

// A tenth of the TMDB allowance, because the daily budget behind it is about a thousandth.
// Twelve a minute is far more than looking at a title needs and far less than a loop can
// spend before somebody notices.
const OMDB_PER_ADDRESS = 12;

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
    const genres = (params.get("with_genres") ?? "").trim();
    if (!/^[0-9]{1,6}([,|][0-9]{1,6}){0,9}$/.test(genres)) return null;
    const url = new URL(`${TMDB}/${path}`);
    url.searchParams.set("with_genres", genres);
    url.searchParams.set("sort_by", "popularity.desc");
    url.searchParams.set("include_adult", "false");
    // Without a floor the first page is thick with things nobody has heard of, which makes a
    // poor first screen: somebody picking four titles should recognise what they are offered.
    url.searchParams.set("vote_count.gte", "300");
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
    url.searchParams.set("append_to_response", `credits,external_ids,${age}`);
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
  const wait = overLimit(caller(req), from === "omdb" ? OMDB_PER_ADDRESS : PER_ADDRESS);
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
    const who = from === "omdb" ? "OMDb" : "TMDB";
    const why = e instanceof Error && e.name === "TimeoutError"
      ? `${who} did not answer in time.`
      : `${who} could not be reached.`;
    return fail(502, why);
  }
});
