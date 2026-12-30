# CueList

**Everything you watch, in one place, for one person.**

CueList is an Android tracker for films, TV series, web series, anime and cartoons. It keeps a
wishlist of what you mean to watch, your place in what you're watching now, and a record of
what you've finished. It works fully offline with no account; an optional account exists only
to carry your library to your next phone.

It has no friends, no chat, no feed and no sharing. That is the product, not a gap.

> **Status: working app, December 2026.** Debug builds only — a release APK needs a signing
> key that is not in this repository. 114 unit tests, 0 failures.

## What it does

**The road** is the home screen, and it is the one idea the app is built around. Everything you
are waiting for, in three bands: out now and unwatched, dated and coming, and announced with no
date yet. Each stop counts down in days, says where it will be, and says so when a date moves
rather than quietly changing it.

- **Track by episode.** Tap an episode number to mark through to it, tap it again to unmark.
  Films get a watched date instead of a counter.
- **Search two catalogues.** AniList for anime, TMDB for everything else. A result arrives with
  its poster, its synopsis, its episode count and its next air date.
- **Check back.** One tap in Settings asks both services what has aired since. Counts only ever
  go up, and a date that has shifted keeps the date it was first announced for.
- **Reminders** the evening before something airs, per title, off until asked for.
- **Your year** — episodes, films, hours, where you watched them, month by month.
- **Eight accent colours**, light and dark, and the launcher icon repaints itself to match
  without the app restarting.
- **Export** your whole library as JSON, with no account and no server involved.
- **Backup** to a Supabase project of your own, if you want a second device. Sign-in is an
  emailed code or link; there is no password.

Every title also has artwork drawn from its own name — nine compositions over three colours.
It is not a placeholder for a poster. It is what shows offline, for a title you typed in
yourself, and for anyone who turns posters off.

## What it sends, and when

- **Your list never leaves the phone** unless you turn Backup on and sign in.
- **Searching** sends the words in the search box to AniList and TMDB. Neither is told what is
  on your list, what you have watched, or who you are.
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

No key reaches a release build: `app/build.gradle.kts` writes an empty string into every one
of them for release, because a key compiled into a shippable APK is a key given away.

## Where things are

| | |
| --- | --- |
| Requirements | [Docs/CueList — Product Requirements Document.md](Docs/CueList%20%E2%80%94%20Product%20Requirements%20Document.md) |
| Posters, air dates, Supabase | [Docs/CueList — Data and backend.md](Docs/CueList%20%E2%80%94%20Data%20and%20backend.md) |
| Screen-by-screen flows | [Docs/CueList — UX Flows.md](Docs/CueList%20%E2%80%94%20UX%20Flows.md) |
| The rules every screen follows | [Docs/CueList — UI Standards.md](Docs/CueList%20%E2%80%94%20UI%20Standards.md) |
| Design iterations, oldest first | `Design/*.html` — `road-ahead.html` is the one that was built |
| Configuration | `local.properties`, git-ignored. `local.properties.example` is the template |
| Sibling project | [CuePlay](https://github.com/CodeByLiad/CuePlay) — the same tracker with a social layer, paused |

## Still open

1. **A TMDB key.** Without one, films, series and cartoons cannot be searched and have to be
   added by hand. Anime works today. Getting one is five minutes and free; the data document
   has the steps, including the attribution TMDB's terms require before shipping.
2. **A release build.** Needs a signing keystore, which belongs to whoever ships it.
3. **Payment model, or none.** Nothing in the app is gated, and nothing should be until this
   is decided.
4. **A second device.** The backup push and pull are written and unit-tested, and the request
   path has been exercised against a real project, but one full sign-in round trip has never
   been done end to end.
5. **A second language.** Only English, and the PRD asked that a language be claimed only once
   it is actually translated.

## Licence

GPL-3.0. See [LICENSE](LICENSE).

Fonts: Unbounded and Onest, both SIL Open Font Licence 1.1.
