# CueList — Product Requirements Document

Dec 29, 2026 · @Liad Bin Aowlad · Draft 1

## Overview

CueList is an Android app for one person to track everything they watch — films, TV series, web
series, anime and cartoons — in one place. It keeps a wishlist of what you mean to watch, your place
in what you're watching now, and a record of what you've finished.

It has no friends, no chat, no feed and no sharing. That is not a gap to be filled later; it is the
product. Everything in this document that looks like a limitation is a decision.

**Why it exists.** Its sibling, [CuePlay](https://github.com/CodeByLiad/CuePlay), is the same
tracker with a full social layer — friends, activity, recommendations, one-to-one chat, moderation
and an admin queue. The client was built in its entirety and the social half is what made it too
large to finish: the server it needs, the moderation it needs, and the privacy rules it needs all
land together or not at all. CueList is the same core with that half removed, so it can ship.

**Target user.** One: the person holding the phone. There is no second user whose experience must
be designed for, which is the single largest simplification in this document.

### Goals

- One tracker for films, series, web series, anime and cartoons, in any language.
- Tracking works fully offline, with no account required.
- An optional account whose only job is to carry your data to your next phone.
- Small enough that one developer can finish it.

### Non-goals

Stated plainly, because each one deletes a large amount of work:

- **No friends, no follow, no profiles of other people.** There is no concept of another user.
- **No chat, no comments, no reactions, no activity feed.**
- **No public sharing.** No shared lists, no public profile, no links that show your library to
  anyone. A list is a thing you make for yourself.
- **No moderation, no reporting, no blocking, no admin tooling.** All of which exist only because
  other users do.
- **No recommendations from people.** Algorithmic suggestions from your own history are open (see
  Open items); suggestions from humans are not.
- **No streaming or playing video.** No iOS, no web app.
- **No ads, ever.**

### What "no other users" buys

Worth stating because it is the justification for the whole project:

| CuePlay needs | CueList needs |
| --- | --- |
| Row-level security policies across friendships, visibility tiers and block lists | One rule: a row belongs to one user id |
| Per-title privacy, per-list visibility, "view as friend" | Nothing. It is all private |
| Report queue, block, auto-hidden avatars, admin role | Nothing |
| Realtime for chat and feed | Nothing. Sync can be a periodic push |
| Username uniqueness, QR codes, handles | Nothing. An email address is the whole identity |
| Abuse review before any store listing | Nothing to abuse |

## Platform, stack and distribution

Native Android, Kotlin and Jetpack Compose, Material 3. No Google Play Services and no Firebase, so
the app can be listed on F-Droid and IzzyOnDroid as well as GitHub Releases.

| | |
| --- | --- |
| Language | Kotlin, Jetpack Compose |
| Min SDK | 26 (Android 8.0) — matching CuePlay |
| Target / compile SDK | 35 |
| Package | `com.jinatra.cuelist` |
| Backend | Supabase (Postgres + Auth). CueList's own project, to be created; nothing shared with CuePlay |
| Catalogue | TMDB and AniList, read directly from the app in v1 |
| Licence | Undecided — see Open items |

### A decision to take early: fork CuePlay's core, or start fresh

This is the highest-leverage choice in the document and it should be made before any code.

CuePlay's tracking layer is built, works on a device and has 298 passing unit tests behind it. Its
core — the library model, episode and season logic, statuses, scores, notes, rewatch counting, the
Track sheet, Search, the Library screen, lists, import and export, stats, calendar, the widget and
the whole Painted Hoarding theme — has **no dependency on the social layer**. The social code sits
beside it in `ui/social/` and `data/`, not underneath it.

**Superseded. See the resolution below. The original recommendation was: fork it and delete.** Copy the repository, remove `ui/social/`, `ui/admin/` and
their repositories, drop the social routes and the four or five call sites that open them, rename
the package, and what remains is most of this product with its tests intact. The alternative is
rebuilding six weeks of solved problems — including a set of right-to-left bugs that took a dedicated
pass to find, and which would be found again the same slow way.

Against it: CueList inherits CuePlay's in-memory stand-ins and its file-based persistence, both of
which were written as placeholders and would need replacing anyway. That is true, but it is true of a
fresh start as well.

**Resolved 29 December 2026: started fresh.** The recommendation above assumed the core was
separable from the social layer. It is not. CuePlay is a single `:app` module, and eleven of its
twenty-four `data/` files reference friends, chats, feeds, replies or reports — `LibraryRepository.kt`
among them, which is the one file a fork would most want. Untangling that is slower than writing a
personal-only data layer, and CueList's model differs anyway: no sharing, no moderation, no
visibility rules on a list. CuePlay's AniList and TMDB clients remain worth reading when the
network layer is built, but nothing was copied wholesale and the 298 tests do not transfer.


## Data sources

The brief lists five content kinds and they do not come from one place.

| Kind | Source | Notes |
| --- | --- | --- |
| Films | TMDB | |
| TV series | TMDB | |
| Web series | TMDB | Covered as TV. Regional web series — Bangla, Hindi — have patchy coverage; see Risks |
| Cartoons | TMDB | Western animation is TMDB's Animation genre, not a separate source |
| Anime | AniList | Public GraphQL endpoint, no key required. Better episode data and air dates than TMDB |

**v1 reads both APIs directly from the app.** CuePlay planned a Cloudflare Worker as a caching proxy
and never built it; CueList should not build one either until there is a reason. The reason would be
a TMDB key shipped in the client, which is why the key is debug-only and a release build gets an
empty string.

**Both are now built** — `data/Lookup.kt`, December 2026 — and the shape above is what shipped,
with one change: TVmaze was never needed, because AniList's air dates have been good enough.

**Still open: a TMDB key has never been obtained.** Without it, films, series and cartoons
cannot be searched at all and have to be added by hand; the Add screen says so rather than
reporting an empty result, because "nobody supplied a key" and "no such title" are different
answers. AniList needs nothing and works today. The steps, and the attribution TMDB's terms
require before shipping a build that uses it, are in the data document.

## Accounts and data storage

**The app works fully, forever, with no account.** This is the default state, not a trial. Everything
below describes an optional upgrade.

An account exists for exactly one reason: to move your library to another phone, and to get it back
if you lose this one. Nothing is shared, nothing is published, nothing is visible to anyone else.
The app should say this in those words on the sign-in screen, because "create an account" in a media
app usually means the opposite.

**Identity is an email address.** Supabase Auth, email plus a six-digit code (or a magic link —
see Open items). No username, because a username exists to be seen by other people. No display name
and no avatar for the same reason, though a local avatar for the Profile tab is harmless.

**Local storage is the source of truth.** The device holds the whole library and every read goes to
it. Sync is a push of local state to the server and a pull on a fresh install, not a live connection.
This is what makes offline-first honest rather than aspirational.

**Server rules.** One table set, every row carrying `user_id`, and a row-level security policy of
`auth.uid() = user_id` on select, insert, update and delete. That single rule is the entire
authorisation model.

**CueList gets its own Supabase project.** Not a schema inside CuePlay's, and not CuePlay's project
reused — a separate one, created for this app. The two then share no quota, no connection limit and
no blast radius: either can be paused, migrated, exceeded or deleted without touching the other, and
neither inherits the other's pricing tier. The one thing worth deciding before the first row exists
is the region, since moving it afterwards is a migration. The nearest region to the intended users is
the right answer, not the default one the dashboard offers.

**Security carried over from CuePlay's review.** These were found the hard way once and should be in
place from the first commit, not retrofitted: `allowBackup=false` with explicit data-extraction
rules, so the library and private notes are not eligible for Google Drive backup or `adb backup`; a
network security config with cleartext off and user certificate authorities in debug only; bounded
reads on every imported file and HTTP body; and session tokens in `EncryptedSharedPreferences` from
the start, which CuePlay deferred and never got to.

## Core tracking

The heart of the app, and the part that already exists in CuePlay.

**Statuses:** Watching, Plan to Watch, Completed, On Hold, Dropped, Rewatching.

**Episodes.** Progress is per episode, grouped by season, with ranges ("mark everything up to here")
and a rewatch count. Marking the last episode of a series offers to complete it; marking a later
episode when earlier ones are unmarked asks whether to fill the gap. Films get a watched date rather
than episodes.

**Scores** from 1 to 10, **private notes**, free-form, stored locally and synced with everything else.

**One-tap logging is the promise.** The home screen leads with the single thing you are most likely
to want — the next unwatched episode of what you're watching — and marking it takes one tap from
cold start.

## The wishlist

The brief names this explicitly and it deserves to be more than a status.

Plan to Watch is the wishlist, and it is the list that grows fastest and rots quietest. The design
question is not how to add things to it, which is trivial, but how to make it answerable at the
moment someone opens it with forty minutes free and no idea what to watch. v1 should at minimum
support filtering it by type and runtime; anything cleverer is an Open item rather than a promise.

## Lists

Named lists of your own, for your own use. Create, rename, reorder, delete; drag to rank where the
list is a ranking. No visibility setting, because there is nobody to hide them from.

**No free cap.** CuePlay capped free accounts at three lists and twenty titles because lists were a
premium lever. With no payment model decided here, there is no reason to cap anything and every
reason not to.

## Search, discovery and the rest

- **Search** across all five content kinds in one field, with the type shown on each result.
- **Episode alerts** for titles you are watching: a local notification when a new episode airs,
  driven by cached air dates, with per-title mute. No push server; the device schedules its own.
- **Calendar** of what airs this week, from the same data.
- **Stats** over your own history — hours, counts, by type, by year.
- **Import and export.** MAL XML and IMDb CSV in, and a full JSON export out. Export is not a
  premium feature; it is how someone without an account keeps their data, and it is the honest
  answer to "what happens if this app disappears".
- **Home-screen widget** showing the next thing to watch, with mark-watched from the widget.

## UI and languages

**Theme.** Undecided. CuePlay's Painted Hoarding — crimson shell bar, Anton condensed poster
lettering, four paints with day and night shades — is built and well tested, and forking brings it
along. Whether CueList should look like its sibling or distinguish itself is a design decision, and
is exactly what the ten design directions are for.

**Languages.** CuePlay declared ten and translated two. CueList should declare only what it
translates. English first; Arabic second if the existing translation is forked, but only after a
native review, which CuePlay's never had.

**Right-to-left is not a late pass.** CuePlay's Arabic work turned up four real faults that only
right-to-left exposed, one of which crashed the app on every device below Android 15. If the fork
happens, the fixes and the written-down reasoning come with it. If it does not, budget for finding
them again.

## Payment

**Deliberately undecided.** The brief does not mention money, and inventing a business model the user
did not ask for would be the wrong kind of initiative. The options, for a later decision:

1. **Free, no payment.** Simplest; no Paddle, no store compliance, no restore flow, no receipts.
2. **A one-time unlock** for extras, as CuePlay planned at $2.99 lifetime.
3. **Donation link only**, which F-Droid permits and which costs nothing to build.

Until this is decided, nothing in the app should be gated and no paywall should be designed.

## Architecture and data model

```
UI (Compose)  →  Repositories (StateFlow)  →  Local store (source of truth)
                                           →  Supabase (push/pull, optional)
                                           →  TMDB / AniList (read-through cache)
```

**Entities.** `title` (catalogue cache: id, source, name, type, year, poster, episode counts, air
dates), `entry` (one per tracked title: status, score, note, rewatch count, watched date, updated
at), `episode_watch` (title, season, episode, date), `list` and `list_item`.

**Local persistence is an open decision.** CuePlay writes one JSON file and it works, but it rewrites
the whole library on every change, which is fine at a few hundred titles and poor at several
thousand. Room is the conventional answer. Decide it with the sync design, since a store that cannot
tell you what changed since the last sync forces you to push everything every time.

## Design direction

**Locked on 29 December 2026: "The Road Ahead".**

The home screen is one vertical road that **starts at today**. Three bands, in scroll order:

| Band | What is in it |
| --- | --- |
| Ready to watch | Out and unwatched, fewest episodes left first |
| Coming up | Dated, with the gap above each stop drawn to the length of the wait |
| No date yet | Announced, nothing promised |

The road is **not one continuous line**. Each stop carries its own short segment with its
dot and date centred on it, and the line stops dead at every gap and at every band name, which
is set at the page margin in the same face and weight as the count. A band is a change of
subject, and a rule running straight through it would say the opposite.

Four more things make it that design rather than a styled list, and none is optional:

1. **The gaps are the wait.** `16 + days * 2.4` points, capped at 152, labelled "N days of
   nothing" over nine days. A month of nothing looks like a month of nothing.
2. **Scroll moves focus.** The tile nearest a line 140pt down goes full size; the rest shrink to
   93% and fade to 60%.
3. **The focused title's own colour floods the whole screen**, head included, over 600ms. This
   is why the theme accent never touches the road: the artwork owns that pixel.
4. **The count means whatever is in focus** — episodes ready, days to go, or titles waiting on a
   date. Crossing a band changes the word, not the mechanism, so it is never empty and never
   counting down to nothing.

A title can be in two bands at once. Severance has one episode out and unwatched *and* episode 9
on the 7th, and the detail screen says both.

Why the road starts at today, which is the correction that made the idea work: it was adapted
from a wishlist tracker for unreleased games, where everything is in the future and a countdown
always has a target. A watch list is the opposite — most of it came out long ago and has no date
at all, so a countdown-first home screen would be meaningless on most days.

**Eight accents**, each with a light and a dark mode: Porcelain, Matcha, Lagoon, Saffron,
Cinnabar, Wisteria, Blush, Graphite. Graphite is the default because the road wants white on a
tint and Graphite is exactly that. They dress the buttons, chips and selections; they never
colour the road.

**Two typefaces**, both bundled, both SIL OFL 1.1: Unbounded for the count, the headings and the
names on the tiles; Onest for anything you read a sentence of.

**Reminders are real.** "Remind me the day before" sets an inexact alarm for 8pm the evening
before, per dated episode, cancelled when the title is dropped, un-reminded or erased, and set
again after a restart. It is the only thing in the app that asks for a permission, and the
reason the app ships with POST_NOTIFICATIONS and RECEIVE_BOOT_COMPLETED and still no INTERNET.

The interface standards that govern every screen are in `CueList — UI Standards.md` and are
binding. The prototype is `Design/road-ahead.html` (generators in `Design/_gen/`). Four earlier
sets are kept as a record of what was rejected and why: `ten-directions.html`,
`six-directions.html`, `now-watching.html`, `pursio-shell.html` and `release-road.html` — the
last of which copied this design's furniture without its mechanics, which is the specific
failure to avoid.


## Risks and open items

| Risk | Impact | Mitigation |
| --- | --- | --- |
| Regional web series missing from TMDB | The brief's "web series" is half-served for South Asian content | Allow a manually added title with a user-supplied name and poster |
| TMDB commercial-use terms if payment is ever added | Blocks monetisation | Stays moot while the app is free; ask before deciding payment |
| Scope creeps back toward CuePlay | The same failure again | The Non-goals list is the defence; treat additions to it as a reopened PRD |
| Supabase project shared with another app | Shared quota and blast radius; one app's outage is both | CueList has its own project from the start |
| Supabase free tier pauses on inactivity | Sync silently stops | Already happened — the project is paused now. Treat an unreachable server as offline, never as an error the user must resolve |

**Open questions, and what became of them**

1. ~~**Fork CuePlay's core, or start fresh?**~~ Started fresh. Nothing was carried over.
2. **Payment model**, or none. Still open. Nothing is gated, and nothing should be until this
   is answered.
3. ~~**Licence.**~~ GPL-3.0, like CuePlay. `LICENSE` is in the repository and the About screen
   says so.
4. ~~**Supabase region.**~~ `ap-northeast-2`, and on a project shared with another app of the
   owner's rather than a fresh one — against the recommendation above, and the risk named in
   the table (shared quota, one outage for both) stands.
5. ~~**Local store.**~~ DataStore Preferences holding one serialised JSON blob. Room was more
   machinery than a single list needs.
6. ~~**Sign-in method.**~~ Both. `Cloud.verifyCode` takes a six-digit code or a pasted link,
   so sign-in works against an untouched Supabase project and keeps working if the email
   template is changed later.
7. **Algorithmic suggestions from your own history** — still open, and still the one feature
   that could reasonably be called "social-adjacent" without involving another person.
8. ~~**Theme direction.**~~ Its own. The road, from `Design/road-ahead.html`, after five
   rejected sets.

**Built since, from the list this document asked for:**

- **A home-screen widget.** One figure and three lines: what is out now, then what is dated,
  one line per title. Built with `RemoteViews` rather than Glance — the whole thing is four
  pieces of text, and a Compose runtime on the home screen for that is a megabyte and a second
  set of theming rules. It follows the accent and the light-or-dark choice, and each line opens
  its own title.
- **A calendar of the week.** Seven days, always all seven. A day with nothing on it is drawn
  as one quiet line rather than hidden, because the shape of the week — three empty days, then
  two things on Thursday — is most of what the screen is for. It reaches the same `Due` dates
  the road uses, so the two cannot disagree.
- **Named lists of your own.** "Rewatch", "With my sister": separate from the status, so a
  title can be watched and still be on your rewatch list. No list is stored anywhere — a list
  exists exactly as long as some title names it, so the last title leaving takes it with it and
  there is no second place that can disagree about which lists there are.
- **MyAnimeList and IMDb import, from the real export files.** A file picker, the XML and CSV
  parsers, and a proper comma reader, because splitting on commas truncated every title with
  one in it. Statuses, episode counts and scores come across; an episode row or a game is
  skipped and counted rather than silently dropped.

**Still unbuilt:** a second language. This document asked that one be declared only once
translated, so only English is.

## Roadmap

No dates. CuePlay's twelve-week estimate was the thing that broke, and repeating the mistake with a
new number would not improve it. The order, which is what actually matters:

1. **Decide the fork question**, the local store and the licence.
2. **Core loop** — library model, Home, Title detail with episodes, Track sheet, Search, Library.
3. **Wishlist and lists.**
4. **Onboarding, settings, export and import.**
5. **Account and sync** — Supabase schema, RLS, auth, push and pull. The first thing here that
   cannot be faked locally, and the thing that killed the last project. It is deliberately after a
   complete offline app, so that if it stalls, what exists is still a finished product.
6. **Alerts, calendar, stats, widget.**
7. **Beta** on GitHub Releases and IzzyOnDroid, then F-Droid.

The difference from last time is step 5's position. CuePlay could not ship without a server because
half its features were other people. CueList can.
