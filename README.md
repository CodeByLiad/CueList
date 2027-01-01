# CueList

**Everything you watch, in one place, for one person.**

CueList is an Android tracker for films, TV series, web series, anime and cartoons. It keeps a
wishlist of what you mean to watch, your place in what you're watching now, and a record of
what you've finished. It works fully offline with no account; an optional account exists only
to carry your library to your next phone.

It has no friends, no chat, no feed and no sharing. That is the product, not a gap.

| The opening | Starting out | What you watch | The road | This week | My list | A title | On the home screen |
| --- | --- | --- | --- | --- | --- | --- | --- |
| <img src="Docs/screenshots/open.png" width="170" alt="The opening: a white C mark above the CUELIST wordmark on black"> | <img src="Docs/screenshots/start.png" width="170" alt="The welcome screen: a wall of posters fading into the ground, the CUELIST wordmark, and a skippable sign-in"> | <img src="Docs/screenshots/genres.png" width="170" alt="The genre step: posters three across, four of them picked"> | <img src="Docs/screenshots/road.png" width="170" alt="The road: two episodes ready, Harry Potter still airing, Severance out now below it, the ground tinted from the lead poster"> | <img src="Docs/screenshots/week.png" width="170" alt="Seven days, six of them empty, Harry Potter's third episode on Sunday"> | <img src="Docs/screenshots/list.png" width="170" alt="My list: eight titles as a wall of posters, each stamped Released or Airing, above chips for status, release and genre"> | <img src="Docs/screenshots/title.png" width="170" alt="Severance: its poster, 8.4 from 3,258, its creator, and two seasons folded into their own episode grids"> | <img src="Docs/screenshots/widget.png" width="170" alt="The widget on a home screen: 52 ready to watch, three titles listed"> |

> **Status: working app, January 2027.** 316 unit tests, 0 failures.
>
> **[Download the latest APK](https://github.com/CodeByLiad/CueList/releases/latest)** — signed,
> installs on Android 8 and later. Your phone will warn you that it came from outside the Play
> Store, which is true. The keystore that signed it is not in this repository, and neither is
> any API key: film search reaches TMDB through an edge function that holds the key server-side,
> so the download works as it is, with nothing to configure.

## What it does

**The road** is the home screen, and it is the one idea the app is built around. Everything you
are waiting for, in three bands: out now and unwatched, dated and coming, and announced with no
date yet. Each title appears once, placed by the soonest thing you can do with it. Each stop
counts down in days, says where it will be, and says so when a date moves rather than quietly
changing it. Three chips at the top narrow it to what is released or what is still to come.

A show part-way through its run is marked as still airing rather than out: "out now" is a claim
about the whole thing, and on a series two episodes into seven it is simply false.

- **An opening that draws itself.** A line travels the arc of a C, thickens into the mark and
  the wordmark wipes in behind it, in whichever accent is set. Cold starts only; switching back
  to the app goes straight to the road. The first run's fetching happens underneath it, so the
  screen it hands over to is already finished rather than filling in a second later.
- **Opening screens that show what is actually trending**, asked of TMDB week by week rather
  than a fixed list baked into the app. The welcome screen is a wall of this week's posters
  dissolving into the ground, and the genre step is a grid of pictures rather than a row of
  words.
- **A first run that asks rather than assumes.** Sign in or skip, three screens on what the
  road is for, then pick some genres and some titles to start from. Every step is skippable,
  and skipping leaves a genuinely empty list — the app never invents one for you.
- **Filter by genre.** Genres arrive with the title from whichever catalogue found it, and My
  list offers only the ones something on it actually has. Every search row says them too, so
  what a title is reads off the row rather than off its page.
- **Track by episode, season by season.** Tap an episode number to mark through to it, tap it
  again to unmark. A series with more than one season folds into sections, each with its own
  count and its own grid numbered the way you would say it; the season you are in the middle of
  is the one left open. A whole season goes in one tap, and where that marks the seasons before
  it too the button says so rather than quietly doing it. Films get a watched date instead of a
  counter.
- **Scores on the search results.** Each poster carries the Tomatometer on the left and the
  catalogue's own score on the right, so a column of results can be read for what is worth an
  evening without opening any of them. Either is absent where nobody has scored it, rather
  than drawn as a nought.
- **Search two catalogues.** AniList for anime, TMDB for everything else. A result arrives with
  its poster, its synopsis, its episode count, its next air date and what the world scored it.
- **Search by who is in it.** Type an actor's or a director's name and the answer is their work,
  under a heading saying whose it is. A search counts as a name when the best answer the
  catalogue can give is a person whose name begins with what you typed, so it lands before you
  have finished typing it. Searching for a title is untouched: Reacher is still the series, and
  Oppenheimer is still the film rather than the career of an actor who shares the name.
- **A title page that says enough to decide on.** The score and how many people gave it, the
  director — or whoever a series is credited to — the certificate, how long it runs, and the
  cast with their faces.
- **Check back.** One tap in Settings asks both services what has aired since. Counts only ever
  go up, and a date that has shifted keeps the date it was first announced for.
- **Reminders** the evening before something airs, per title, off until asked for.
- **This week**, a calendar of the next seven days. Every day is drawn, including the empty
  ones, because the shape of the week is most of what you open it for.
- **A home-screen widget**: what is out now, then what is dated, one line per title. Each line
  opens that title rather than just the app.
- **Lists of your own** — "Rewatch", "With my sister". Separate from the status, so a title can
  be watched and still be on your rewatch list.
- **Which episode to put on.** "8 episodes ready" says there is something to watch, not what.
  The title page says "Next: S2 E8 · 42 min", the season worked out of the season list and the
  length left off where no catalogue gave one.
- **Import** a MyAnimeList XML export, an IMDb CSV export, or a Letterboxd export, from the
  file itself. Letterboxd's diary carries the day you watched each film, so it arrives as a
  diary rather than as a hundred films you apparently watched this afternoon. Statuses,
  episode counts and scores come across; episode and game rows are skipped and counted. A
  pasted list is a column of names and nothing more, so importing then looks each one up and
  takes its poster, its episodes and its dates from the catalogue that has it — a name is
  only matched when it matches letter for letter, because a list of your own is full of
  things no catalogue has heard of.
- **Where you watch it** — nine of the usual services, or anywhere else you type in.
- **Your list**, as a wall of posters. Which titles and which genre open from two controls
  the width of a word each; where a title stands — released, airing, still to come — stays
  open as four words sharing the row, and where certificates are known an 18+ row finds them
  or keeps them off the screen. Under no filter every poster carries its state across the top
  of the picture — and when something is still to come, the date instead.
- **A diary.** Every mark you make records the day, and the diary lays a month out as a
  calendar with the poster sitting on the day you watched it. Months before the app kept that
  record are empty, honestly: it does not know what you watched then and will not invent it.
- **An order to your list**, not just a filter: your own order, what you added last, name,
  your rating, release date, or how far in you are. The last is a share rather than a count,
  so a series you are three episodes into does not outrank one you are three from the end of.
- **Your year** as a ticket stub: anime, series and films you got to the end of, the hours
  they came to, and the twelve months printed along the bottom as the barcode. Counting what
  you finished rather than episodes ticked, because finishing a series is the thing that takes
  a year. Save it as a PNG from the screen. An empty one still reads as a ticket — it says
  NOT YET TORN. The hours are counted from the real running time each service gives: TMDB's
  per-film and per-episode minutes, AniList's duration. Where nobody said — a title you typed
  in yourself — it falls back to a rate per kind (anime 24 minutes, cartoons 22, web series
  35, drama 42, films 118), and the stub says "roughly" for exactly as long as something is
  still being guessed at.
- **Eight accent colours**, light and dark. The app repaints at once; the launcher icon
  follows the next time you leave the app, so changing it never closes what you were doing.
- **Export** your whole library as JSON, with no account and no server involved.
- **Backup** to a Supabase project of your own, if you want a second device. Sign-in is an
  emailed code or link; there is no password.

Every title also has artwork drawn from its own name — nine compositions over three colours.
It is not a placeholder for a poster. It is what shows offline, for a title you typed in
yourself, and for anyone who turns posters off.

## What it sends, and when

- **Your list never leaves the phone** unless you turn Backup on and sign in.
- **Searching** sends the words in the search box to AniList and TMDB. Neither is told what is
  on your list, what you have watched, or who you are. In a published build the TMDB half is
  relayed by CueList's own server, which holds the key — so that server sees the search terms,
  and nothing else. A build with its own TMDB key talks to TMDB directly and skips the relay.
- **Critic scores** are asked of OMDb through the same relay, and the answer is kept on the
  server against the catalogue's own id. The budget is a thousand requests a day shared by
  everybody running this build, so asking once per person per title would not survive a week;
  asking once for everybody does. The second person to look up a film, and the thousandth,
  cost nothing. Nothing about who asked is stored -- the table holds an id and two numbers.
- **A poster** is fetched once from the service the title came from, then kept on the phone.
  **Settings → Show posters** turns this off, and then nothing is ever fetched.
- No advertising network, no crash reporter, no analytics, signed in or not.

## Building it

Needs JDK 17 and the Android SDK. Copy `local.properties.example` to `local.properties`, set
`sdk.dir`, and run:

```
./gradlew testDebugUnitTest assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. **Everything in `local.properties` beyond
`sdk.dir` is optional** — with all of it empty the app is a complete offline tracker whose
search finds anime but not films. Backup needs a Supabase project; films and series need a free
TMDB key. Both are explained in the data document below.

What goes into a release build is decided one value at a time in `app/build.gradle.kts`, not
by habit. Supabase's publishable key ships: it is built to sit in client apps, it can read and
write nothing on its own, and Row Level Security stands behind it. The TMDB key does not — it
is one shared secret carrying one quota, and an APK is a zip anyone can open.

So a published build carries no TMDB key and asks a small proxy instead: an edge function
(`supabase/functions/tmdb`) that holds the key, forwards exactly five request shapes
(`search/multi`, `movie/{id}`, `tv/{id}`, `discover/{movie,tv}` filtered by genre, and
`trending/{all,movie,tv}/{day,week}`) and
refuses everything else. Film search therefore
works for anyone who installs the APK, the key can be rotated without a release, and the proxy
builds every upstream URL itself rather than passing one through. Deploy it with
`supabase functions deploy tmdb` and set `TMDB_API_KEY` as a function secret.

`release.embedTmdbKey=true` on the building machine compiles a key in instead, which skips the
relay for a build you keep to yourself. With neither route a release simply has no film search,
and the app says so where it would have searched.

Sign-in is Google or an email, and no password either way. Google goes out to the real browser
and comes back through the same deep link as the email, so the app never sees a Google token or
a password; it needs the provider turned on under **Authentication → Sign In / Providers**, and
Google's own screen will name whatever the project's OAuth client is called.

By email it takes either a six-digit code or the link. The code only exists where the
project's email template names `{{ .Token }}`, and Supabase's stock templates do not — and on
a Free-plan project created after 3 June 2026 the templates cannot be changed at all, in the
dashboard or through the Management API. So the link is the path that always works: the app
registers `cuelist://auth` and asks Supabase to send the browser back to it, which turns the
stock email's own button into a sign-in. That address has to be added to the project's
**Authentication → URL Configuration → Redirect URLs**, or Supabase falls back to the Site
URL. [Docs/email](Docs/email) has the whole of it, templates included, for a project that can
use them.

To sign your own release, put a keystore path, its passwords and the key alias in
`local.properties` under `release.*` and run `./gradlew assembleRelease`. Without them the
release build is unsigned rather than broken, so the repository stays buildable by anyone.

## Where things are

| | |
| --- | --- |
| Requirements | [Docs/CueList — Product Requirements Document.md](Docs/CueList%20%E2%80%94%20Product%20Requirements%20Document.md) |
| Posters, air dates, Supabase | [Docs/CueList — Data and backend.md](Docs/CueList%20%E2%80%94%20Data%20and%20backend.md) |
| Screen-by-screen flows | [Docs/CueList — UX Flows.md](Docs/CueList%20%E2%80%94%20UX%20Flows.md) |
| The rules every screen follows | [Docs/CueList — UI Standards.md](Docs/CueList%20%E2%80%94%20UI%20Standards.md) |
| How sign-in gets into the app from an email | [Docs/email/README.md](Docs/email/README.md) |
| Design iterations, oldest first | `Design/*.html` — `road-ahead.html` is the one that was built |
| Configuration | `local.properties`, git-ignored. `local.properties.example` is the template |
| Sibling project | [CuePlay](https://github.com/CodeByLiad/CuePlay) — the same tracker with a social layer, paused |

## Still open

1. **A second device.** The backup push and pull are written and unit-tested, and the request
   path has been exercised against a real project, but one full sign-in round trip has never
   been done end to end.
2. **Payment model, or none.** Nothing in the app is gated, and nothing should be until this
   is decided.
3. **A second language.** Only English, and the PRD asked that a language be claimed only once
   it is actually translated.
4. **Rate limiting the proxy, properly.** There are now two ceilings — 30 requests a minute
   per address and 300 per isolate — but they live in each isolate's memory, so they are lost
   when one is recycled and invisible to the others. They stop a retry loop or a script
   hammering the endpoint; they do not stop someone spread across addresses. An exact limit
   needs shared state, which would mean a database write per keystroke.

## Licence

GPL-3.0. See [LICENSE](LICENSE).

Fonts: Unbounded and Onest, both SIL Open Font Licence 1.1.
