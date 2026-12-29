# -*- coding: utf-8 -*-
"""Ten icon directions for CueList, drawn from film's own vocabulary.

The first set was all bars and dots lifted from the road, and read like a transit map. These
start from the things the subject is actually made of - strips, reels, frames, leaders, a
clapper, a marquee - and carry the app's one idea inside them: a cue, the mark that says this
one is ready.

Every mark sits inside the centre 66 of the 108 viewBox, which is the only area an adaptive
icon guarantees against cropping.
"""
import io, os, math

INK = "#F7F3EA"   # warm cream, not white: film is not a spreadsheet


def disc(cx, cy, r, c="INK"):
    return f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{c}"/>'


def ring(cx, cy, r, sw=5, c="INK"):
    return f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="none" stroke="{c}" stroke-width="{sw}"/>'


def rr(x, y, w, h, r, c="INK"):
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{c}"/>'


def rro(x, y, w, h, r, sw=6, c="INK"):
    return (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="none" '
            f'stroke="{c}" stroke-width="{sw}"/>')


def poly(pts, c="INK"):
    p = " ".join(f"{x},{y}" for x, y in pts)
    return f'<polygon points="{p}" fill="{c}"/>'


def perfs(xs, ys, c="BG", w=7, h=9):
    return "".join(rr(x - w / 2, y - h / 2, w, h, 2, c) for x in xs for y in ys)


def wedge(cx, cy, r, a0, a1, c="ACC"):
    x0, y0 = cx + r * math.cos(math.radians(a0)), cy + r * math.sin(math.radians(a0))
    x1, y1 = cx + r * math.cos(math.radians(a1)), cy + r * math.sin(math.radians(a1))
    large = 1 if (a1 - a0) % 360 > 180 else 0
    return (f'<path d="M{cx},{cy} L{x0:.1f},{y0:.1f} A{r},{r} 0 {large},1 {x1:.1f},{y1:.1f} Z" '
            f'fill="{c}"/>')


def arc_discs(cx, cy, r, a0, a1, n, rr_, accent_at):
    out = []
    for i in range(n):
        a = math.radians(a0 + (a1 - a0) * i / (n - 1))
        out.append(disc(round(cx + r * math.cos(a), 1), round(cy + r * math.sin(a), 1),
                        rr_, "ACC" if i == accent_at else "BG"))
    return "".join(out)


ICONS = [
    ("Filmstrip", "#123A63", "#F59A4D",
     "The strip itself, perforations and all, with one frame lit. The thing the app is about, "
     "carrying the one mark the app adds to it.",
     rr(30, 18, 48, 72, 6) + perfs([35.5, 72.5], [27, 54, 81]) + disc(54, 54, 12, "ACC")),

    ("Cue mark", "#6E1520", "#F7D08A",
     "The changeover cue punched in the corner of a reel: the signal to the projectionist "
     "that the next one is ready. It is where the name comes from.",
     rro(28, 28, 52, 52, 10, 6) + perfs([22], [38, 54, 70], "INK", 6, 8)
     + disc(68, 40, 9, "ACC")),

    ("Clapper", "#17483A", "#F59A4D",
     "The one object everybody reads as film before they read anything else. The slate is the "
     "list; the stripe that is lit is what is ready.",
     poly([(24, 36), (84, 24), (84, 40), (24, 52)])
     + poly([(32, 34.5), (40, 33), (36, 49.5), (28, 51)], "BG")
     + poly([(50, 31), (58, 29.5), (54, 46), (46, 47.5)], "BG")
     + poly([(68, 27.5), (76, 26), (72, 42.5), (64, 44)], "BG")
     + rr(24, 56, 60, 30, 6) + disc(38, 71, 7, "ACC")),

    ("Reel", "#3B2A57", "#C79BD6",
     "The reel, with one of its three windows lit. Round, heavy, unmistakable at any size.",
     disc(54, 54, 30) + disc(54, 54, 6, "BG")
     + disc(54, 32, 8, "ACC") + disc(35, 65, 8, "BG") + disc(73, 65, 8, "BG")),

    ("Play, cut", "#0E3A40", "#FF6B5E",
     "The one shape nobody has to learn, broken the way the road breaks, with the moment "
     "sitting in the break.",
     poly([(38, 24), (38, 84), (84, 54)]) + rr(30, 48, 60, 12, 0, "BG")
     + disc(49, 54, 7, "ACC")),

    ("Leader", "#5A0F12", "#F7D08A",
     "The academy leader that runs before a print: the crosshair and the sweeping hand that "
     "counts down to the first frame. The app is a countdown, so it may as well be this one.",
     ring(54, 54, 28, 5) + wedge(54, 54, 25, -90, -20)
     + rr(52, 22, 4, 64, 2) + rr(22, 52, 64, 4, 2) + disc(54, 54, 6)),

    ("Screen", "#1F3A4C", "#F59A4D",
     "A screen in the dark with one thing on it. The quietest of the ten and the one that "
     "would disappear most politely into a launcher.",
     rr(24, 34, 60, 40, 7) + rr(31, 41, 46, 26, 3, "BG") + disc(54, 54, 9, "ACC")),

    ("Ticket", "#7A4A12", "#F7D08A",
     "The stub, torn and punched. It says you are going to watch something rather than that "
     "you have a list of things.",
     rr(24, 36, 60, 36, 6) + disc(24, 54, 8, "BG") + disc(84, 54, 8, "BG")
     + disc(44, 54, 7, "ACC") + rr(58, 50, 16, 4, 2, "BG") + rr(58, 58, 10, 4, 2, "BG")),

    ("Marquee", "#38591C", "#F7D08A",
     "The initial spelled in bulbs, the way a cinema front spells its name. A solid letter "
     "with the bulbs set into it, so it reads as a C and not as a spinner.",
     '<path d="M76,36 A26,26 0 1,0 76,72" fill="none" stroke="INK" stroke-width="15" '
     'stroke-linecap="round"/>' + arc_discs(54, 54, 26, 118, 242, 5, 4.2, 2)),

    ("Set", "#123A63", "#F59A4D",
     "The box itself. A projector beam kept reading as a skip-back arrow at icon size; a set "
     "with its ears up never reads as anything else.",
     '<path d="M44,40 L33,23 M64,40 L75,23" stroke="INK" stroke-width="5" '
     'stroke-linecap="round" fill="none"/>'
     + rr(22, 38, 64, 46, 9) + rr(29, 45, 40, 32, 4, "BG") + disc(49, 61, 8, "ACC")
     + disc(77, 53, 4, "BG") + disc(77, 66, 4, "BG")),
]

CARD = """
<section class="card">
  <h2>{n}. {name}</h2>
  <p>{why}</p>
  <div class="row">
    <div class="unit"><div class="big">{big}</div><span>launcher</span></div>
    <div class="unit"><div class="small">{small}</div><span>48dp</span></div>
    <div class="unit"><div class="mono">{mono}</div><span>themed</span></div>
    <div class="unit"><div class="big circle">{big2}</div><span>circle mask</span></div>
  </div>
</section>"""


def svg(body, size, bg, ink, acc):
    b = body.replace("INK", ink).replace("ACC", acc).replace("BG", bg)
    return (f'<svg viewBox="0 0 108 108" width="{size}" height="{size}">'
            f'<rect width="108" height="108" fill="{bg}"/>{b}</svg>')


cards = []
for i, (name, bg, acc, why, body) in enumerate(ICONS, 1):
    cards.append(CARD.format(
        n=i, name=name, why=why,
        big=svg(body, 128, bg, INK, acc),
        big2=svg(body, 128, bg, INK, acc),
        small=svg(body, 48, bg, INK, acc),
        # Themed icons are one colour on one ground, so the lit mark has to hold its own
        # shape rather than its own colour. Where it cannot, the direction is weaker.
        mono=svg(body, 64, "#D7D8DC", "#1F1F23", "#6E6E78"),
    ))

html = """<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8">
<title>CueList — ten icons, from film's own vocabulary</title>
<style>
  *{box-sizing:border-box;margin:0;padding:0}
  body{background:#0A0A0C;color:#F5F5F7;
       font:400 15px/1.55 ui-sans-serif,system-ui,sans-serif;padding:48px 40px 80px}
  header{margin-bottom:48px;max-width:70ch}
  h1{font-size:40px;font-weight:800;letter-spacing:-.03em;line-height:1.1;margin-bottom:16px}
  header p{color:#B4B4BE}
  .grid{display:grid;grid-template-columns:repeat(2,1fr);gap:24px;max-width:1240px}
  .card{background:#131318;border:1px solid rgba(255,255,255,.1);border-radius:20px;padding:24px}
  .card h2{font-size:20px;font-weight:800;letter-spacing:-.02em;margin-bottom:8px}
  .card p{color:#B4B4BE;font-size:14px;margin-bottom:24px;min-height:63px}
  .row{display:flex;gap:24px;align-items:flex-end}
  .unit{display:flex;flex-direction:column;gap:8px;align-items:center}
  .unit span{font-size:11px;color:#8A8A94;letter-spacing:.02em}
  .big svg{border-radius:28px;display:block}
  .circle svg{border-radius:999px}
  .small svg{border-radius:11px;display:block}
  .mono svg{border-radius:999px;display:block}
</style></head>
<body>
<header>
  <h1>Ten icons that know what they are about</h1>
  <p>The first set was bars and dots taken from the road, and read like a transit map. These
  start from what the subject is actually made of — a strip, a reel, a frame, a leader, a
  clapper, a marquee, a beam — and carry the app's one idea inside them: a cue, the mark that
  says this one is ready. Colour does half the work, so each is shown on a ground taken from
  the app's own artwork palette. Every mark sits inside the centre 66 of the 108 grid, and
  each is shown at launcher size, at 48dp where most of them live, as a monochrome themed
  icon, and under a circle mask.</p>
</header>
<div class="grid">%s</div>
</body></html>""" % "".join(cards)

out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "icons2.html")
io.open(out, "w", encoding="utf-8").write(html)
print("written", len(html), out)
