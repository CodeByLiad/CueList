# -*- coding: utf-8 -*-
"""CueList — The Road Ahead. Data, artwork, icons."""
import ps0

# ---------------------------------------------------------------- colour
def _lin(c):
    c = c / 255.0
    return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4

def lum(h):
    h = h.lstrip("#")
    return (0.2126 * _lin(int(h[0:2], 16)) + 0.7152 * _lin(int(h[2:4], 16))
            + 0.0722 * _lin(int(h[4:6], 16)))

def ratio(a, b):
    la, lb = lum(a), lum(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)

# The eight families kept from Pursio. Graphite is the default: it is the
# white-on-tint look the road wants, and it is already one of the eight.
THEMES = ps0.THEMES
DEFAULT = "graphite"

# ------------------------------------------------------------- the titles
# Every tint is deep enough to carry white text; checked in build().
WORK = {
 # key:            (tint,     shape ink, accent,   motif)
 "Severance":      ("#123A63", "#E8F1F8", "#5FA3D8", "split"),
 "Frieren":        ("#3B2A57", "#EFE6F7", "#C79BD6", "arcs"),
 "Arcane":         ("#0E3A40", "#F2E6C9", "#D8486F", "bands"),
 "Dune: Part Two": ("#7A4A12", "#F6D79A", "#2A1A0C", "sun"),
 "Shogun":         ("#6E1520", "#F3E8D4", "#CE944C", "diag"),
 "Vinland Saga":   ("#1F3A4C", "#DCC68A", "#8FA6B8", "tri"),
 "Panchayat":      ("#38591C", "#E8D26A", "#9FBF55", "grid"),
 "Spirited Away":  ("#17483A", "#F5EDE1", "#CB503B", "circle"),
 "The Boys":       ("#5A0F12", "#F2F2F2", "#E02A24", "slash"),
}

def _wide(m, fg, ac):
    """A 300 x 170 composition in the title's own palette."""
    if m == "split":
        return (f'<circle cx="112" cy="92" r="62" fill="{fg}"/>'
                f'<rect x="112" y="18" width="78" height="148" fill="{ac}"/>'
                f'<circle cx="246" cy="52" r="26" fill="{ac}" opacity=".5"/>'
                f'<rect x="196" y="112" width="104" height="14" fill="{fg}" opacity=".5"/>')
    if m == "arcs":
        return "".join(
          f'<circle cx="150" cy="150" r="{r}" fill="none" '
          f'stroke="{fg if i % 2 == 0 else ac}" stroke-width="7"/>'
          for i, r in enumerate((44, 72, 100, 128)))
    if m == "bands":
        return (f'<rect x="0" y="26" width="300" height="20" fill="{fg}"/>'
                f'<rect x="0" y="62" width="300" height="38" fill="{ac}"/>'
                f'<rect x="0" y="116" width="300" height="14" fill="{fg}"/>'
                f'<rect x="0" y="144" width="300" height="8" fill="{ac}"/>')
    if m == "sun":
        return (f'<circle cx="150" cy="104" r="64" fill="{fg}"/>'
                f'<path d="M0 170 Q75 118 150 142 Q225 166 300 126 L300 170 Z" fill="{ac}"/>')
    if m == "diag":
        return (f'<path d="M0 170 L300 20 L300 170 Z" fill="{fg}"/>'
                f'<path d="M0 170 L150 86 L0 86 Z" fill="{ac}"/>')
    if m == "tri":
        return (f'<path d="M150 22 L252 162 L48 162 Z" fill="{fg}"/>'
                f'<path d="M150 74 L204 162 L96 162 Z" fill="{ac}"/>'
                f'<path d="M48 104 L96 162 L0 162 Z" fill="{ac}" opacity=".7"/>')
    if m == "grid":
        return "".join(
          f'<rect x="{66 + q * 42}" y="{22 + r * 42}" width="32" height="32" rx="3" '
          f'fill="{fg if (r + q) % 2 == 0 else ac}"/>'
          for r in range(3) for q in range(4))
    if m == "circle":
        return (f'<circle cx="150" cy="86" r="58" fill="{fg}"/>'
                f'<circle cx="150" cy="86" r="24" fill="{ac}"/>'
                f'<rect x="0" y="152" width="300" height="18" fill="{ac}" opacity=".6"/>')
    return (f'<path d="M30 170 L132 10 L176 10 L74 170 Z" fill="{fg}"/>'
            f'<path d="M140 170 L226 36 L226 170 Z" fill="{ac}"/>')

def _poster(m, fg, ac):
    if m == "split":
        return (f'<circle cx="50" cy="58" r="30" fill="{fg}"/>'
                f'<rect x="50" y="28" width="34" height="60" fill="{ac}"/>')
    if m == "arcs":
        return "".join(f'<circle cx="50" cy="62" r="{r}" fill="none" '
                       f'stroke="{fg if i%2==0 else ac}" stroke-width="4"/>'
                       for i, r in enumerate((14, 24, 34)))
    if m == "bands":
        return (f'<rect x="0" y="30" width="100" height="14" fill="{fg}"/>'
                f'<rect x="0" y="52" width="100" height="24" fill="{ac}"/>'
                f'<rect x="0" y="84" width="100" height="8" fill="{fg}"/>')
    if m == "sun":
        return (f'<circle cx="50" cy="64" r="30" fill="{fg}"/>'
                f'<path d="M0 110 Q25 84 50 96 Q75 108 100 88 L100 110 Z" fill="{ac}"/>')
    if m == "diag":
        return (f'<path d="M0 110 L100 28 L100 110 Z" fill="{fg}"/>'
                f'<path d="M0 110 L58 62 L0 62 Z" fill="{ac}"/>')
    if m == "tri":
        return (f'<path d="M50 24 L86 100 L14 100 Z" fill="{fg}"/>'
                f'<path d="M50 56 L70 100 L30 100 Z" fill="{ac}"/>')
    if m == "grid":
        return "".join(f'<rect x="{24+q*20}" y="{34+r*20}" width="15" height="15" rx="2" '
                       f'fill="{fg if (r+q)%2==0 else ac}"/>'
                       for r in range(3) for q in range(3))
    if m == "circle":
        return (f'<circle cx="50" cy="60" r="28" fill="{fg}"/>'
                f'<circle cx="50" cy="60" r="11" fill="{ac}"/>')
    return (f'<path d="M14 104 L62 20 L82 20 L34 104 Z" fill="{fg}"/>'
            f'<path d="M50 104 L86 44 L86 104 Z" fill="{ac}"/>')

def slug(t):
    return "".join(c.lower() if c.isalnum() else "-" for c in t).strip("-")

def sprite():
    out = []
    for t, (bg, fg, ac, m) in WORK.items():
        s = slug(t)
        out.append(f'<symbol id="w-{s}" viewBox="0 0 300 170">'
                   f'<rect width="300" height="170" fill="{bg}"/>{_wide(m, fg, ac)}</symbol>')
        out.append(f'<symbol id="p-{s}" viewBox="0 0 100 150">'
                   f'<rect width="100" height="150" fill="{bg}"/>{_poster(m, fg, ac)}</symbol>')
    return ('<svg width="0" height="0" aria-hidden="true" focusable="false" '
            'style="position:absolute">%s</svg>' % "".join(out))

def wide(t, cls=""):
    return (f'<svg class="w {cls}" viewBox="0 0 300 170" preserveAspectRatio="xMidYMid slice" '
            f'role="img" aria-label="Artwork for {t}"><use href="#w-{slug(t)}"/></svg>')

def poster(t, cls=""):
    return (f'<svg class="p {cls}" viewBox="0 0 100 150" preserveAspectRatio="xMidYMid slice" '
            f'role="img" aria-label="Artwork for {t}"><use href="#p-{slug(t)}"/></svg>')

def tint(t):
    return WORK[t][0]

# ------------------------------------------------------------ the catalogue
# Today is fixed at 4 January 2027.
MONTH = ["Jan", "Feb", "Mar", "Apr", "May", "Jun",
         "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"]

class Stop:
    def __init__(self, title, due, sub, day, month, days):
        self.t, self.due, self.sub = title, due, sub
        self.day, self.month, self.days = day, month, days
    @property
    def when(self):
        return f"{MONTH[self.month - 1]}<br>{self.day}"
    @property
    def short(self):
        return f"{MONTH[self.month - 1]} {self.day}"

ROAD = [
 Stop("Severance",      "Episode 9",        "Apple TV+ \u00b7 Thursday",   7,  1, 3),
 Stop("Frieren",        "Episode 20",       "Crunchyroll \u00b7 Saturday", 9,  1, 5),
 Stop("Severance",      "Episode 10",       "Season 2 finale",            14, 1, 10),
 Stop("Frieren",        "Episode 21",       "Crunchyroll \u00b7 Saturday", 16, 1, 12),
 Stop("Dune: Part Two", "In cinemas",       "Moved from 12 December",     29, 1, 25),
 Stop("Shogun",         "Season 2 begins",  "Disney+",                     4, 3, 59),
 Stop("Vinland Saga",   "Season 3 begins",  "Announced, date may move",    2, 4, 88),
]
MOVED = 1   # how many stops carry a changed date

class Item:
    def __init__(self, t, kind, status, eps, seen, note, rate=0, where=""):
        self.t, self.kind, self.status = t, kind, status
        self.eps, self.seen, self.note = eps, seen, note
        self.rate, self.where = rate, where
    @property
    def left(self): return self.eps - self.seen
    @property
    def pct(self): return 0 if not self.eps else round(self.seen * 100 / self.eps)
    @property
    def line(self):
        if self.kind == "Film":
            return "Watched" if self.seen else "Not watched yet"
        return f"Episode {self.seen} of {self.eps}"

ITEMS = [
 Item("Severance",      "Series", "Watching", 10, 8,  "Airing weekly", 5, "Apple TV+"),
 Item("Frieren",        "Anime",  "Watching", 28, 19, "Airing weekly", 5, "Crunchyroll"),
 Item("Arcane",         "Series", "Watching",  9, 7,  "Out in full",   4, "Netflix"),
 Item("Dune: Part Two", "Film",   "Wishlist",  1, 0,  "In cinemas 29 January"),
 Item("Shogun",         "Series", "Wishlist", 10, 0,  "Season 2 in March"),
 Item("Vinland Saga",   "Anime",  "On hold",  24, 11, "Paused in July", 4, "Netflix"),
 Item("Panchayat",      "Series", "Watched",   8, 8,  "Finished in November", 5, "Prime Video"),
 Item("Spirited Away",  "Film",   "Watched",   1, 1,  "Watched in June", 5, "Netflix"),
 Item("The Boys",       "Series", "Dropped",   8, 3,  "Stopped in May", 2, "Prime Video"),
]
BY = {x.t: x for x in ITEMS}
READY = [BY["Arcane"], BY["Panchayat"], BY["Spirited Away"], BY["Vinland Saga"],
         BY["The Boys"], BY["Severance"]]
WAITING = sorted([x for x in ITEMS if 0 < x.seen < x.eps
                  and x.status in ("Watching", "On hold")], key=lambda x: x.left)
STATUS = ["Wishlist", "Watching", "Watched", "On hold", "Dropped"]
SERVICES = ["Netflix", "Apple TV+", "Prime Video", "Disney+", "Crunchyroll",
            "JioHotstar", "A disc on the shelf"]

ICON = {
 "settings": '<path d="M4 7h9M19 7h1M4 17h1M11 17h9"/><circle cx="16" cy="7" r="2.6"/>'
             '<circle cx="8" cy="17" r="2.6"/>',
 "back":     '<path d="M19 12H5"/><path d="m12 19-7-7 7-7"/>',
 "plus":     '<path d="M12 5v14M5 12h14"/>',
 "check":    '<path d="M20 6 9 17l-5-5"/>',
 "chevronr": '<path d="m9 6 6 6-6 6"/>',
 "star":     '<path d="m12 2 3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1z"/>',
 "sun":      '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
 "moon":     '<path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/>',
}

def ic(name, size=22, cls=""):
    return (f'<svg class="i {cls}" width="{size}" height="{size}" viewBox="0 0 24 24" '
            f'fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" '
            f'stroke-linejoin="round" aria-hidden="true">{ICON[name]}</svg>')
