# -*- coding: utf-8 -*-
"""CueList — The Road Ahead. Page assembly."""
import io, json, rd1, rd2, rd3

STOPS = [{"kind": s.kind, "t": s.t, "n": s.n, "unit": s.unit, "what": s.what,
          "when": s.when, "due": s.due, "sub": s.sub, "days": s.days}
         for s in rd1.STOPS]
TINT = {t: rd1.tint(t) for t in rd1.WORK}
ITEMS = [{"t": x.t, "kind": x.kind, "status": x.status, "eps": x.eps,
          "aired": x.aired, "seen": x.seen, "ready": x.ready, "note": x.note,
          "rate": x.rate, "where": x.where} for x in rd1.ITEMS]
THEMES = [list(t) for t in rd1.THEMES]

THEME_CSS = "\n".join(
  f'html[data-theme="{k}"][data-mode="dark"]{{--acc:{d};--acc-on:{di}}}\n'
  f'html[data-theme="{k}"][data-mode="light"]{{--acc:{l};--acc-on:{li}}}'
  for k, _lab, d, di, l, li in rd1.THEMES)
SWATCH_CSS = (
  'html[data-mode="dark"]{%s}\n'
  % ";".join(f'--sw-{k}:{d}' for k, _l, d, _di, _li, _lo in rd1.THEMES)
  + 'html[data-mode="light"]{%s}'
  % ";".join(f'--sw-{k}:{li}' for k, _l, _d, _di, li, _lo in rd1.THEMES))

js = (rd3.JS
      .replace("__STOPS__", json.dumps(STOPS))
      .replace("__TINT__", json.dumps(TINT))
      .replace("__ITEMS__", json.dumps(ITEMS))
      .replace("__THEMES__", json.dumps(THEMES))
      .replace("__ICON__", json.dumps(rd1.ICON))
      .replace("__SERVICES__", json.dumps(rd1.SERVICES))
      .replace("__MOVED__", str(rd1.MOVED)))

SCREEN_LIST = [
 ("The road", [("home", "Home, the road")]),
 ("A title", [("title", "Title and episodes"), ("status", "Change status"),
              ("where", "Where you watch it")]),
 ("Your list", [("list", "My list"), ("add", "Add a title"),
                ("byhand", "Add one by hand"), ("import", "Bring a list"),
                ("stats", "Your year")]),
 ("Settings", [("settings", "Settings"), ("appearance", "Appearance")]),
 ("Along the road", [("months", "Jump to a month"), ("moved", "Dates that moved")]),
]

def menu():
    out = []
    out.append('<h1 class="u">CueList</h1>'
               '<p class="lede">One road that starts at today. What you can watch now sits '
               'at the top; dated things stretch below it, spaced by how long the wait '
               'is. The card nearest the top takes focus, the whole app repaints in that '
               'title\u2019s colour, and the number above changes to mean whatever you '
               'are looking at.</p>')
    out.append('<p class="g">Accent</p><div class="sws">%s</div>' % "".join(
      f'<button type="button" class="sw" data-pick="{k}" aria-pressed="false" '
      f'title="{lab}" aria-label="{lab}"><i style="background:var(--sw-{k})"></i></button>'
      for k, lab, *_ in rd1.THEMES))
    out.append('<p class="g">Mode</p><div class="seg">'
               '<button type="button" data-mode-pick="light" aria-pressed="false">Light</button>'
               '<button type="button" data-mode-pick="dark" aria-pressed="false">Dark</button>'
               '</div>')
    out.append('<p class="g">What is on the road</p><div class="seg" style="flex-direction:column">'
               + "".join(
      f'<button type="button" data-state-pick="{k}" aria-pressed="{"true" if i==0 else "false"}">'
      f'{lab}</button>' for i, (k, lab) in enumerate(
        [("both", "Ready and dated"), ("ready", "Nothing dated yet"),
         ("dated", "Nothing ready now"), ("empty", "Nothing at all")]))
               + '</div>')
    for head, items in SCREEN_LIST:
        out.append(f'<p class="g">{head}</p>' + "".join(
          f'<button type="button" class="nav" data-show="{k}" aria-current="false">{n}</button>'
          for k, n in items))
    out.append('<p class="g">All of it</p>'
               '<button type="button" class="nav" data-all>See every screen side by side</button>')
    return "".join(out)

PAGE = """<!doctype html>
<html lang="en" data-theme="graphite" data-mode="dark">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<title>CueList \u2014 The Road Ahead</title>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Onest:wght@400;500;600;700&family=Unbounded:wght@500;800&display=swap" rel="stylesheet">
<style>%s</style>
<style>%s</style>
</head>
<body>
%s
<div class="wrap">
  <nav class="menu" aria-label="Screens">%s</nav>
  <main class="phone" id="app" aria-label="CueList"></main>
</div>
<div class="gallery" id="gallery"></div>
<script>%s</script>
</body></html>
"""

html = PAGE % (rd2.CSS, THEME_CSS + "\n" + SWATCH_CSS, rd1.sprite(), menu(), js)
io.open(r"D:\Projects\CueList\Design\road-ahead.html", "w", encoding="utf-8").write(html)
print("written", len(html))
