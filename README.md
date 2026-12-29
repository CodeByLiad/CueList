# CueList

**Everything you watch, in one place, for one person.**

CueList is an Android tracker for films, TV series, web series, anime and cartoons. It keeps a
wishlist of what you mean to watch, your place in what you're watching now, and a record of what
you've finished. It works fully offline with no account; an optional account exists only to carry
your library to your next phone.

It has no friends, no chat, no feed and no sharing. That is the product, not a gap.

> **Status: just started, Dec 2026.** There is a PRD and nothing else yet. No code, no designs.

## Where things are

| | |
| --- | --- |
| Requirements | [Docs/CueList — Product Requirements Document.md](Docs/CueList%20%E2%80%94%20Product%20Requirements%20Document.md) |
| Credentials | `.env`, git-ignored. `.env.example` is the template |
| Sibling project | [CuePlay](https://github.com/CodeByLiad/CuePlay) — the same tracker with a social layer, paused |

## First decisions

Three things in the PRD need answering before any code is written:

1. **Fork CuePlay's tracking core, or start fresh?** Its core has no dependency on its social layer
   and carries 298 passing tests. The PRD recommends forking.
2. **Payment model, or none.** Nothing is gated until this is decided.
3. **Licence.** CuePlay is GPL-3.0; CueList is undecided.
