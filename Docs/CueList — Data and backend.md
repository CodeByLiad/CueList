# CueList — where the data comes from

Two questions, answered separately because they are separate decisions and only one of them
is necessary.

1. **Supabase** — does the list need a server at all, and how to set one up if you want it.
2. **Posters and episode dates** — where the artwork and the air dates come from.

**Both are now built.** The two sections below are the reasoning and the options as they stood
before either was written, kept because the choices they weigh are the ones somebody would
have to weigh again; what actually shipped is recorded at the bottom of this file, and where
the two disagree the record at the bottom is what the code does.

The position the app started from is worth stating, because it was a real one and not an
accident: everything on the phone, artwork drawn rather than fetched, and no network permission
at all. That is over. What replaced it is narrower than "the app is online now": the list still
lives on the phone and nothing about what you watch is sent anywhere, but searching sends the
words you type to two catalogues, and a title that came from one of them fetches its poster
once. Both are visible, both are explained on the About screen, and the posters can be turned
off entirely.

---

## 1. Supabase

### Do you need it?

CueList is personal-only: no friends, no feed, nothing shared. Everything already survives a
restart through DataStore. A server buys you exactly two things:

- your list survives a lost or wiped phone;
- the same list appears on a second device.

It costs you: an account to create and sign in to, the `INTERNET` permission back in the
manifest, the About screen's privacy claim rewritten, and a row-level-security policy that has
to be right or your list is readable by anyone who finds the URL.

If you only ever use one phone and you are willing to press **Export** in Settings now and
then, you do not need Supabase. That button already copies your whole library as JSON, and
**Paste a list** reads it back. Say the word and I will make Export write a dated `.json` file
to your Downloads folder instead, which turns it into a real backup in about twenty lines.

If you do want sync, here is the whole setup.

### Which project

You have decided to point CueList at the **existing CuePlay Supabase project** and give CuePlay
a fresh one later. That is fine and it saves a setup, with two things to keep in mind:

- **It is paused.** Free projects pause after about a week idle, and it currently reports
  `INACTIVE`, so nothing can read from it until it is restored from the dashboard. Restoring
  takes a couple of minutes and costs nothing.
- **Two apps will share one database.** Keep CueList's table named `library` and out of the way
  of anything CuePlay already has, and when CuePlay moves to its own project later, CueList's
  table simply stays behind. Its row-level-security policy is per user, not per app, so the two
  cannot read each other's rows regardless.

The project's URL and key go in `local.properties` and nowhere else — see below. Skip the
section immediately following unless you decide to make a separate project after all.

### Creating a project, if you ever want a separate one

1. Go to **supabase.com** → sign in → **New project**.
2. Organisation: make a new one, or reuse yours. The CuePlay project lives in an org called
   Jinatra; CueList should get its own project either way, so the two never share a database.
3. **Name**: `cuelist`. **Database password**: let the dashboard generate one and put it
   straight into your password manager — you cannot read it again afterwards.
4. **Region**: pick the one physically closest to you. From Bangladesh that is
   `ap-south-1` (Mumbai) or `ap-southeast-1` (Singapore); both will beat the `ap-northeast-2`
   (Seoul) that CuePlay used.
5. Wait for it to finish provisioning, then open **Project Settings → API** and copy two
   values: the **Project URL** and the **publishable (anon) key**.

### Where the keys go

Never in a tracked file. The repository is private today but it is meant to be able to go
public, and a key committed once stays in the history forever — exactly what happened with
CuePlay's old project ref, which is still in this repo's first two commits.

Put them in `local.properties`, which is already git-ignored:

```properties
cuelist.supabaseUrl=https://<your-ref>.supabase.co
cuelist.supabaseAnonKey=<the publishable key>
```

`app/build.gradle.kts` already reads `local.properties` into `BuildConfig` for debug builds —
that is how `LIFETIME_ACCOUNTS` works. The same three lines extended to these two keys is all
the wiring needed.

The anon key is *designed* to ship inside the app, so it being in the APK is not the problem.
The protection is row-level security, below. Without RLS the anon key is a skeleton key to the
whole table.

### The schema

Run this in the SQL editor. It is deliberately one table: the app already serialises its whole
library as a single JSON blob, so the simplest honest server is one row per user holding that
blob, with the phone staying the source of truth and the server acting as a copy.

```sql
create table public.library (
  user_id     uuid primary key references auth.users on delete cascade,
  payload     jsonb not null,
  device      text,
  updated_at  timestamptz not null default now()
);

alter table public.library enable row level security;

create policy "a user reads only their own library"
  on public.library for select
  using (auth.uid() = user_id);

create policy "a user writes only their own library"
  on public.library for insert
  with check (auth.uid() = user_id);

create policy "a user updates only their own library"
  on public.library for update
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);
```

**Check RLS is actually on before you put anything real in it.** In the dashboard the table
should show a green *RLS enabled* badge. Supabase's own advisor (Database → Advisors) will
shout if it is not. A table without RLS plus a shipped anon key means anybody who decompiles
the APK can read every user's list.

If you later want proper multi-device merge rather than last-write-wins, the blob stops being
enough and the tables become `titles`, `episodes`, `events` with per-row timestamps. That is a
much bigger change and it is not worth doing until two devices actually exist.

### Auth

Use **email magic link**. There is no password for you to store, no reset flow to build, and
no password field in the app — which matters because the app currently has no text input that
handles secrets at all. Enable it under **Authentication → Providers → Email**, and turn
**Confirm email** on.

### What changes in the app

- `AndroidManifest.xml` — `INTERNET` goes back in, with a comment saying why.
- `ui/screens/SettingsScreens.kt` — the About screen's "no network permission" paragraph has
  to be rewritten honestly, and Settings gains a **Sync** section with sign-in state.
- `data/Store.kt` — unchanged. It stays the source of truth; sync reads from and writes to it.
- A new `data/Sync.kt` — push on change (debounced), pull on sign-in, last-write-wins by
  `updated_at` with the phone winning ties.

---

## 2. Posters and episode dates

### What the app does now

`data/Catalog.kt` gives every title an `Artwork(tint, shape, accent, motif)` derived from its
name, and `ui/components/Art.kt` draws one of nine compositions on a Canvas. That is why every
title has distinct art with no network call and no licence worry — and why none of it is the
actual poster.

Episode dates are worse: they are typed by hand. `Due(id, label, sub, day)` entries only exist
because I seeded them. For a real list you would be entering every air date yourself, which
nobody will do, and the road is the part of the app that most needs them.

So the metadata question is really two: *posters* (nice to have) and *air dates* (the thing
that makes the road work).

### The three sources worth using

| Source | Covers | Key needed | Why |
| --- | --- | --- | --- |
| **TMDB** | Films, TV, cartoons | Yes, free | The standard. Posters, backdrops, overviews, full season/episode lists with air dates, and streaming availability per country via its JustWatch data. |
| **AniList** | Anime | No | GraphQL, no key, no rate-limit headaches. Far better than TMDB on anime: correct season numbering, romaji and English titles, next-episode countdown built in. |
| **TVmaze** | Western TV | No | Free, no key, and its episode air dates are the most reliable of the three. Good fallback when TMDB's schedule lags. |

**Recommendation: TMDB as the spine, AniList for anything the user marks as anime.** That
combination covers "movie, series, anime, cartoons etc" properly. TVmaze only if TMDB's dates
turn out to disappoint.

TMDB's terms require attribution — the line "This product uses the TMDB API but is not
endorsed or certified by TMDB" plus their logo, which belongs on the About screen. AniList
asks for nothing but is rate-limited to 90 requests a minute, which is far more than this app
would ever use.

### How posters would reach the screen

Posters are just URLs: `https://image.tmdb.org/t/p/w500/<poster_path>`. Three changes:

1. `Title` gains `tmdbId: Int?`, `posterPath: String?`, `backdropPath: String?`.
2. Add Coil (`io.coil-kt.coil3:coil-compose`), and make `TitleArt` try `AsyncImage` first.
3. **Keep the drawn artwork as the fallback.** Not as a placeholder — as the real answer when
   a title has no poster, when the phone is offline, or when the image fails. The nine motifs
   already exist, they are deterministic per title, and they pass the contrast tests. This is
   the part most apps get wrong: they show a grey rectangle.

### How air dates would reach the road

This is the bigger win. TMDB's season endpoint returns every episode with an `air_date`, which
maps straight onto the `Due` list the road already consumes. The road, the countdown, the
"moved from" line and the reminders all start working on real data with no change to
`data/Road.kt` at all — it was written against `Due`, not against a hand-typed list.

A once-a-day refresh of titles whose status is Watching is enough; nothing here needs to be
live.

### The API key problem, and the neat way out — built

TMDB's v3 key is a client key, so a key compiled into the APK is a key given away: an APK is a
zip. This section used to recommend an Edge Function as the better arrangement. It is now the
arrangement the app actually uses.

`supabase/functions/tmdb` holds the key as a function secret and forwards exactly five request
shapes — `search/multi`, `movie/{id}`, `tv/{id}`, `discover/{movie,tv}` and
`trending/{all,movie,tv}/{day,week}` — rebuilding every
upstream URL itself from values it has validated. The `discover` pair exists for the opening
screens, which suggest well-known work in the genres somebody has just picked; the only thing
a caller supplies is `with_genres`, and it has to match `^[0-9]{1,6}([,|][0-9]{1,6}){0,9}$`
before it is used. `sort_by` and the vote floor are the function's own, which is what keeps
`discover` from becoming a general query interface onto TMDB. It never passes a caller-supplied path, host or URL to `fetch`, which
is what keeps it from being an open TMDB relay or an SSRF hole against the rest of the project.
It is deployed with JWT verification on, so an anonymous caller gets 401.

**Genres.** Titles carry genres in one vocabulary, `Genres.offered`. TMDB sends numbers in a
search result and names in a detail one, and it numbers film and television differently for
near-identical things, so `Genres` folds both onto the same words — "Sci-Fi & Fantasy" lands
on Science Fiction and Fantasy, "Action & Adventure" on both of its halves. AniList sends
names already and keeps only the ones this app offers, so the filter row has one vocabulary
rather than two that overlap. Anything added by hand has no genres and the filter simply never
offers it one.

`Lookup.askTmdb` is the one place a TMDB request is built, and it picks the route: a key
compiled in from `local.properties` is used directly, which keeps a personal build off the
shared server and saves a hop; otherwise the proxy. `Lookup.tmdbViaProxy` tells the screens
which of the two is true, because "only what you type is sent, and only to TMDB" stops being
true once a server sits in between.

**The ceilings.** Two sliding windows guard the quota: 30 requests a minute from one address,
and 300 a minute across every address an isolate happens to serve. Over either, the function
answers `429` with a `Retry-After`, and the app says "Too many searches just now" rather than
"could not reach TMDB" — `Lookup.TooMany` keeps the two apart, because telling a rate-limited
person to check their connection sends them to look at the wrong thing.

**What this does not solve.** Edge functions run as many short-lived isolates, each with its
own memory and no view of the others, so those counters are per-isolate and are lost when one
is recycled. Anyone who unzips the APK has the publishable key and can call the function
directly, spread across addresses, and get through. An exact limit needs shared state — a
counter table in Postgres, which would mean a database write for every keystroke typed into
the search box, on a database that serves more than this app. For a personal tracker that is
the worse trade, so the ceilings stay a speed bump and this paragraph says so.

### What this costs

Everything in this section needs `INTERNET`, which means the About screen's current claim goes
away. It is worth being deliberate about that. One honest middle position: fetch metadata only
when the user explicitly adds or refreshes a title, never in the background, and say exactly
that on the About screen — the app talks to TMDB about titles you search for, and never about
what you have watched.

---

## Suggested order

1. **Nothing.** Use it for a fortnight as it is and find out whether the hand-typed dates
   actually bother you.
2. **Export to a file.** Twenty lines, no permissions, turns the existing button into a real
   backup. This covers "I lost my phone" without a server.
3. **TMDB for search, posters and air dates.** The biggest improvement per line of code, and
   it makes the road work on real data.
4. **Supabase**, only if you end up wanting a second device — and if you do it after step 3,
   put TMDB behind an Edge Function at the same time.


---

## What was actually built (2026-12-30)

The table exists and the app talks to it. Concretely:

**On the server.** `public.cuelist_library`, one row per user: `user_id` (primary key, references
`auth.users`, cascades on delete), `payload` jsonb, `device` text, `updated_at` timestamptz. Row
level security is on with four policies, each `to authenticated` and each checking
`auth.uid() = user_id`. A trigger stamps `updated_at` on insert and update, so the clock that
decides a conflict is the server's and not a phone's.

The name is prefixed because this project is shared with another app of yours (`listings`,
`listing_screenshots`, `contact_messages`). Two apps in one database is fine as long as every
table has its own RLS, which they do.

Verified from outside with the publishable key alone: a read returns `[]`, and an insert for a
made-up `user_id` is refused with `42501 new row violates row-level security policy`.

**In the app.** No SDK; four calls over `HttpURLConnection`. `Cloud.kt` is the transport,
`Sync.kt` is the decision (pure, unit-tested), `SyncRunner.kt` joins them, `SyncScreen.kt` is
the UI. Keys come from git-ignored `local.properties` through `BuildConfig`, and a release build
gets empty strings, so no key is compiled into a shippable APK.

**The rule.** Last-write-wins on the server's clock, except that a push only happens when this
phone changed something since it last synced. Without that, opening the app on a second phone
would push its older copy over a newer one. When both sides changed, the user is told the
server's copy replaced local edits rather than it happening silently.

**The sign-in email.** Supabase's default template sends a URL, not a six-digit code. Rather
than require the template to be edited before anyone can sign in, `Cloud.verifyCode` takes
either: a six-digit code goes to the `email` verify type, and anything else is read for a
`token`/`token_hash` parameter and goes to `magiclink`. Putting `{{ .Token }}` in the Auth
email template makes it a code instead, which is fewer taps; it is an improvement, not a
prerequisite.

**Still to do.** Nothing syncs automatically: it is a button.

---

## What was actually built — posters and dates (2026-12-30)

Both services, read straight from the app. No proxy and no Edge Function: that was the right
call when the only key was TMDB's and Supabase was being set up anyway, but AniList needs no
key at all, and a function in front of it would be a host to run for nothing.

**`data/Lookup.kt`** is the whole of it. `search(query)` asks both at once and merges; AniList
is always asked, TMDB whenever either route above is available. `detail(found)` is a
second call made only for the one title somebody adds, which is where TMDB's episode counts
and next-air dates come from — AniList says all of it in the first answer. `refresh(title)`
asks again later for a title already being tracked.

Every parser is pure, total and unit-tested against trimmed real responses: `parseAniList`,
`parseAniListOne`, `parseTmdb`, `parseTmdbDetail`, `merge` and `apply`. A service answering
with an error page rather than JSON returns an empty list, not an exception.

**Mapping.** AniList `format: MOVIE` becomes `Kind.Film`, so an anime film gets a watched date
instead of an episode counter; everything else from AniList is `Kind.Anime`. TMDB `movie` is
`Kind.Film`, a `tv` result carrying genre 16 is `Kind.Cartoon`, and the rest are `Kind.Series`.
`nextAiringEpisode` becomes the `Due` the road already consumed, so `data/Road.kt` did not
change by a line — it was written against `Due`, not against a hand-typed list.

**`data/Posters.kt`** rather than Coil. A hundred lines against a dependency and its
transitive weight, which is the same bargain `Cloud.kt` took against the Supabase SDK. Decoded
bitmaps are held to an eighth of the heap in an access-ordered `LinkedHashMap`; the bytes live
in `cacheDir/posters`, which the system may empty whenever it likes; a download is written to
a `.part` file and renamed, so a cut-off fetch is never read as a whole picture; and an address
that has failed once is not retried on every scroll.

**The drawn artwork stayed**, exactly as this file argued it should, and it is not a
placeholder. `ui/components/Cover` draws it first and leaves it underneath, so there is no
empty box while a poster loads and no jump in layout when one arrives. It is what shows
offline, for a title typed in by hand, and for anyone who turns **Show posters** off.

**Refresh rules**, because a bad answer must not damage a list. Counts only go up: a service
answering with zero mid-edit would otherwise wipe out a total somebody is watching against. A
date that has shifted keeps the *first* date it was announced for, which is what the road's
"moved from" line should say. Films are left out of the counting entirely — both services call
a film a one-episode work, and believing that marked every unreleased film on the wishlist as
out and waiting.

### The one thing still missing: a TMDB key

**Without it, films, series and cartoons cannot be searched.** Anime works today; everything
else falls back to adding by hand. The app says so on the Add screen rather than reporting an
empty result, because "no key" and "no such title" are different answers.

To fix it:

1. Make a free account at <https://www.themoviedb.org/signup>.
2. **Settings → API → Create → Developer**, and accept the terms. A personal, non-commercial
   use is the honest answer to what it asks.
3. Copy the **API Key (v3 auth)** — the short one, not the long read-access token.
4. Add one line to `local.properties`, which is git-ignored:

   ```
   tmdb.apiKey=<the key>
   ```

5. Rebuild. `BuildConfig.TMDB_API_KEY` fills itself from there for debug builds only; a
   release build gets an empty string, so the key is never compiled into a shippable APK.

**Attribution.** TMDB's terms require the line "This product uses the TMDB API but is not
endorsed or certified by TMDB", plus their logo. That belongs on the About screen and is not
there yet, because nothing currently calls TMDB. It must go in before any build that ships
with a key.

**AniList** asks for nothing. Its limit is 90 requests a minute; this app, searching as
somebody types with a third of a second held between keystrokes, is nowhere near it.
