# CueList — UX Flows

Dec 29, 2026 · Grounded in Mobbin research, iOS, Dec 2026

Twenty-two reference screens were examined across three searches: continue-watching home
screens, season-and-episode detail screens, and add-to-watchlist flows. The apps were Roku,
Netflix, Paramount+, Tubi, Hulu, Disney+, Apple TV, HBO Max, Google TV, Blinkist, IMDb,
Letterboxd and Hypelist.

## The one thing to keep in mind about the references

Ten of the thirteen are streaming services. Their screens are built around **playing** something,
which CueList never does. So the structures transfer and the actions do not — and the single most
useful observation in this document is what fills the gap:

> In every streamer's episode row, the trailing edge holds one icon: a download arrow. CueList has
> nothing to download. **That slot is where the watched checkbox goes.** The row shape is already
> proven; only the verb changes.

The three non-streamers — IMDb, Letterboxd and Hypelist — are the real shape of the competition,
and they are where the library and profile patterns come from.

---

## 1. Home — the continue-watching screen

**Finding: this block is first in all eight home screens examined, without exception.** Roku, Netflix,
Tubi, Hulu, Disney+ and Apple TV all open with it; Blinkist, which is not video at all, opens with
"In progress". Nothing competes with it for the top of the screen.

### What the unit of progress actually is

Not a percentage. Every app labels the thing you are resuming the same way:

| App | Label |
| --- | --- |
| Roku | `S2 E8, 57m left` |
| Tubi | `S05E02` |
| Paramount+ | `S1 E1: Klamath Falls` · `16M LEFT` |
| Disney+ | `Watch Next Episode` · `S1:E4` |
| Apple TV | `S1, E1 · 33m` |

**The season-and-episode code is the identity of the thing in progress.** A thin accent bar under
the thumbnail carries how far through you are — 2 to 3 px, brand colour, and never a number.

CueList's version drops the time remaining, which it cannot know, and keeps the code. The bar
becomes *episodes watched within the season* rather than *minutes into this episode*, which is a
better fit anyway: the thing a tracker knows is where you are in the run, not where you are in the
file.

### Two image shapes, and the split is consistent

Every single app uses **16:9 stills for in-progress** and **portrait posters for everything else**.
Not one mixes them. The still says "you are inside this"; the poster says "this is a thing you
might pick up".

This is a real decision for CueList and it is load-bearing for the visual directions: a home screen
built on stills looks like a streaming app, and a home screen built on posters looks like a
collection. Several of the ten directions take different sides of it deliberately.

### Roku's structural lesson

Roku is the only reference that gives continue-watching **the entire screen** — a two-column grid of
what you are part-way through, with no browse rows underneath. Every other app treats it as one row
above a catalogue.

CueList has no catalogue to browse. It should take Roku's side, and the home screen should be
mostly or entirely "what you are in the middle of". This is the clearest structural borrowing in
the whole research set.

### Blinkist's lesson, for a tracker rather than a streamer

Blinkist is the only personal-library reference among the home screens, and its structure is
different in a way worth noting: "In progress" at the top, then **flat navigation rows** — Saved,
10 items; Downloads, 0 items; My Extracts, 1 item — each a labelled row with a count and a chevron.

That is a list-of-lists, and it suits an app with no catalogue far better than a wall of posters
does. It is the alternative home structure, and some directions should explore it.

### The flow

```
Cold start
  └─ Home
       ├─ Continue watching       ← first block, always
       │    └─ tap a card  → Title detail
       │    └─ tap "mark watched" → episode advances in place, toast + Undo
       ├─ Airing this week        (from cached air dates)
       └─ Wishlist, n titles      (a row, not a wall)
```

**The one-tap promise:** from cold start, marking the next episode of what you are watching takes
one tap. Nothing else on the home screen may outrank that.

---

## 2. Title detail — seasons and episodes

### Finding: the season selector is a dropdown in all six references. Unanimously.

HBO Max, Google TV, Paramount+, Netflix, Disney+ and Tubi all use a **menu that opens over the
list**, showing the current season as its label with a chevron. Not tabs, not a segmented control,
not a horizontal scroller.

The reason is visible in the HBO Max screen: Game of Thrones has eight seasons. Tabs stop working
somewhere around five, and a horizontal scroller hides the later ones behind a swipe. A dropdown
is flat at any length and shows a tick against the current one.

CueList copies this exactly. Anime makes the case stronger, not weaker — long-running shows have
far more than eight.

### The episode row, and the slot that matters

Every reference uses the same row:

```
[16:9 still]  1. Winter Is Coming          [  ◻  ]
              TV-MA · 1h 2m · 2011
              Lord Ned Stark is troubled by…
```

Thumbnail at the leading edge, number and title, a metadata line, an optional description, and
**exactly one control at the trailing edge**. In the streamers that control is download. In
CueList it is the watched checkbox — and because the slot already exists in the pattern the user
knows, it needs no explanation.

### Google TV's two gifts

Google TV is the most useful single reference in this set, because it is a tracker wearing a
streamer's clothes.

**Unaired episodes get a lock glyph and an air date** — `Episode 3`, `S2E3 · Jan 21, 2026`, greyed,
with a padlock over the thumbnail. CueList needs exactly this, for a different reason: an episode
that has not aired must not be markable. The lock is the honest affordance and it is already
conventional.

**Its action row is icon-above-label columns:** Watchlisted · Watched · Liked · Dislike, each a
glyph with a word under it, the active one filled. This is the closest thing in the references to
a tracker's status control, and it is the model for CueList's status row — with the labels changed
to the six statuses and the two opinion buttons replaced by a score.

### Paramount+ on showing position

Paramount+ marks the episode you are on with a **filled solid glyph** while the rest show outline
download arrows. A single filled marker in a column of outlines reads instantly as "you are here",
with no extra label and no colour needed. Worth keeping, since a tracker's whole job is answering
"where was I".

### The flow

```
Title detail
  ├─ Hero: poster or backdrop, title, year, type
  ├─ Status row       (Watching / Plan / Completed / On hold / Dropped / Rewatching)
  ├─ Score, note
  ├─ [ Season 2  ⌄ ]  ← dropdown, opens over the list
  └─ Episode rows
       ├─ aired     → tappable checkbox at the trailing edge
       └─ unaired   → lock glyph + air date, not markable
```

**Range marking:** long-pressing or tapping a later episode when earlier ones are unmarked offers
"mark everything up to here". No reference does this, because streamers have no reason to — but it
is the single most-requested behaviour in trackers, and it is where CueList earns its keep.

---

## 3. Adding a title, and the wishlist

### Finding: there are two distinct patterns, and the difference is whether the thing already exists

**Google TV — one tap, toast, Undo.** Tap the Watchlist icon on a title and a toast appears:
*"Added to your Google watchlist · UNDO"*. No sheet, no form, no Save button. The icon fills.

**Hypelist — a sheet with an explicit Save.** Search, pick a result, and a New Item sheet opens with
the poster, the title, a Watched toggle, a row of optional attachments (note, rating, location,
link), and a black **Save** button.

The split is the same one found when designing CuePlay's privacy sheet, and it holds here: **a
picker that composes something new ends in Save; a toggle on something that already exists commits
on the tap.** Adding to the wishlist is the second kind, so it should be one tap and a toast —
Google TV's pattern — and CueList already has the house Undo to make that safe.

The Hypelist sheet is still the right model for the *richer* add, where you want to set a status
and score while adding. It should be optional and reached deliberately, never the default path.

### How the two real trackers show a watchlist

**IMDb** — list rows. Portrait poster thumbnail with a **yellow bookmark ribbon overlapping its
top-left corner**, a checkmark when watched. Title, then one metadata line: `2001 · PG · 2h 32m ·
★7.7`. An overflow at the trailing edge. Dense, scannable, and it survives long titles.

**Letterboxd** — a poster grid with **no labels at all**. Five posters, nothing else, a view toggle
and a filter control in the nav bar. Zero chrome. It only works because posters are recognisable,
and it fails badly on a title whose poster you have never seen.

These are the two honest options and CueList should offer both, with the grid as default and the
list a toggle away. Which one leads is a visual-direction decision rather than a product one.

### Letterboxd's profile, for the stats screen

A plain list of right-aligned numbers: Films `7 / 4 this year`, Diary `4 / 4 this year`, Reviews `3`,
Lists `1`, Watchlist `0`, Likes `5`, Tags `2`, Stats `›`. Above it, a small bar chart of rating
distribution with a star at each end.

For a personal tracker this is better than any dashboard: it is quiet, it reads at a glance, and it
grows without redesign. CueList's stats screen starts here.

### Hypelist's empty state

*"Add your first item to your Hypelist"* with a hand-drawn arrow curving down to the `+` button.
Worth noting because an empty tracker is the first thing every new user sees, and pointing at the
one button that fixes it is more useful than any illustration.

### The flow

```
Search  →  result row  →  [ + ]  →  toast "Added to wishlist · UNDO"
                      └─  tap row → Title detail → status row → richer add

Wishlist
  ├─ grid (default)  ⇄  list (toggle)
  ├─ filter: type, runtime
  └─ empty → arrow pointing at the + button
```

---

## What the research settled

1. Continue-watching is the home screen, not a row on it. Roku's structure, not Netflix's.
2. The season selector is a dropdown. Six out of six.
3. The episode row's trailing slot is the watched checkbox. It is the download slot, repurposed.
4. Unaired episodes get a lock and an air date, and cannot be marked. Google TV.
5. Adding to the wishlist is one tap plus an Undo toast, never a form. Google TV.
6. The library offers both a poster grid and a labelled list. Letterboxd and IMDb respectively.
7. Stats are a list of right-aligned numbers, not a dashboard. Letterboxd.
8. Stills mean in-progress, posters mean not-started. Thirteen out of thirteen.

## What the research did not settle

- **Whether home leads with stills or posters.** Both are defensible and they produce very
  different-looking apps. Left open deliberately, for the ten visual directions to answer.
- **Whether the home screen is a wall or a list of lists.** Roku says wall, Blinkist says list.
  Also left to the directions.
- **Range marking.** No reference does it, so there is no convention to borrow and it must be
  designed from scratch.
