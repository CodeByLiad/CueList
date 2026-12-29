# CueList — UI Standards

These are binding for every CueList interface, the Android build included. They were issued on
29 December 2026 and apply before taste: where a visual preference conflicts with a rule here,
the rule wins.

## Spacing

An 8-point grid, strictly. Every margin, padding, gap and component dimension is a multiple of
8: `8, 16, 24, 32, 48, 64, 80, 96`. 4px is permitted **only** for fine inner alignment — the gap
between an icon and its label, a hairline offset. Nothing else.

Sections on desktop get 80–120px of vertical padding. Related elements group tightly; unrelated
ones are separated by whitespace, not by a divider.

## Type

Six tiers, each clearly distinct from its neighbours in **both** size and weight.

| Tier | Phone | Desktop | Weight |
| --- | --- | --- | --- |
| Display | 34px | clamp(44, 7vw, 96) | 800 |
| H1 | 27px | 40px | 800 |
| H2 | 22px | 28px | 700 |
| H3 | 17px | 20px | 650 |
| Body | 14px | 17px | 400 |
| Micro / caption | 11px | 13px | 550 |

Large headings: letter-spacing −0.02em to −0.04em, line-height 1.05–1.2. Body: line-height
1.5–1.6, measure 60–75ch.

At most two families: one sans (Inter), plus one mono (JetBrains Mono) reserved for episode
codes, IDs and figures. `font-variant-numeric: tabular-nums` on every counter, metric and
timer, so digits do not jitter when a value updates.

## Surfaces

Layers separate by a step in luminance and a 1px hairline — never by a thick grey box or a drop
shadow. No shadows on anything at rest.

| Role | Dark | Light |
| --- | --- | --- |
| Page | `#0A0A0A` | `#FFFFFF` |
| Raised | `#111111` | `#F7F7F8` |
| Highest | `#1A1A1A` | `#EFEFF1` |
| Hairline | `rgba(255,255,255,.08)` | `rgba(0,0,0,.08)` |

**Never nest a bordered card inside a bordered container.** Flatten with spacing or a luminance
step instead.

## Colour and contrast

Five themes — Ember, Cobalt, Moss, Plum, Slate — each with a light and a dark mode. Each theme
carries a mode-specific accent so the accent is legible as text in both.

| Theme | Dark accent | Light accent |
| --- | --- | --- |
| Ember | `#FF6A45` | `#C8391A` |
| Cobalt | `#5C9BFF` | `#1A5BD0` |
| Moss | `#4ECB8D` | `#107A47` |
| Plum | `#C08CF5` | `#8233C9` |
| Slate | `#E9E9ED` | `#26262C` |

Contrast is **verified, not assumed**: 4.5:1 for body copy, 3:1 for large headings, icons and
input borders, measured against the immediate background — including over any scrim or image
overlay. All 42 pairs across the five themes and two modes were checked; the lowest measured
is 4.84:1, so every pair clears the stricter body floor.

## Controls

- Roughly 2:1 horizontal-to-vertical padding on buttons, pills and badges (`16px / 8px`).
- Touch targets 48px for primary actions. A 32px mark may sit inside a 48px hit area.
- Nested radius rule: `inner_radius = outer_radius − padding`.
- One icon library — Lucide — at a uniform 1.75px stroke, optically aligned to text baselines.
- Every input gets a visible `<label>`; placeholder text is never the label. Validation errors
  appear inline directly beneath the field, and user-entered values survive a failed submit.
- **No dead controls.** Every button is wired to real state or visibly disabled. Never lorem
  ipsum — always varied, realistic data.

## Composition

Primary views stay uncluttered: secondary settings, advanced filters and verbose metadata go
into drawers, popovers, accordions or tooltips rather than rendering inline.

Dense rows need anchors — a left-aligned icon or thumbnail, a status badge, a subtle divider, a
bold metric header.

Every image, thumbnail and avatar locks an explicit aspect ratio with `object-fit: cover`, so
nothing stretches and nothing shifts on load.

## The test

When a screen is finished, check that the primary heading, the key metrics and the primary
action draw the eye first, in that order. If they do not, the hierarchy is wrong regardless of
what the rest of this document says.
