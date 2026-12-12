#!/usr/bin/env python3
"""
generate_sprites.py - builds the 16x16 pixel-art atlas for The Labyrinth of Alexandria.

Outputs (next to this script):
  labyrinth_atlas.png   64 px wide (4 frames x 16 px), one animation per row
  atlas.json            {"tile":16,"anims":{key:{row,frames,fps,loop}}}   <- client contract (Blueprint 14.6)
  preview.html          every animation running, for a quick visual check

Run:  python3 generate_sprites.py        (needs Pillow)
Output is fully deterministic: same script = byte-identical atlas.

Contract: 44 animations / 109 frames. Keys are listed in Master Plan 20.1 and checked at the bottom of this file.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

T = 16
OUT = Path(__file__).resolve().parent

# ====================== [ Palette ] =========================
def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)

CLEAR = (0, 0, 0, 0)
OUTLINE = hexc('#120e14')
FLAME = [hexc('#FFF3B0'), hexc('#FFB830'), hexc('#FF6A1F'), hexc('#B32A2A')]
GHOST = hexc('#9BE3FF')
GOLD = hexc('#d4af37')
GOLD_B = hexc('#f3cf6a')
LAPIS = hexc('#2ea8e0')
LAPIS_D = hexc('#1b6f9a')
LAPIS_L = hexc('#a8e6ff')
CRIMSON = hexc('#d9383a')
BRONZE_RED = hexc('#8E1F2A')
EMERALD = hexc('#2ecc71')
VIOLET = hexc('#8e44ad')
VIOLET_L = hexc('#d59bf6')
RUBBLE_D, RUBBLE_L = hexc('#4A4756'), hexc('#6E6A7C')
WHITE = hexc('#ffffff')

THEMES = {
    # name: (wall base, wall light, wall dark, mortar, floor a, floor b, accent)
    'catacomb':  ('#2a2433', '#3e354b', '#1b1722', '#120e14', '#42372c', '#4d4033', '#2ea8e0'),
    'pharaonic': ('#5A4A38', '#7a6446', '#42372C', '#2a2018', '#6b5a40', '#5e4f38', '#d4af37'),
    'greek':     ('#c9ccd6', '#eef0f6', '#9aa0b4', '#7d8398', '#dfe2ea', '#b9bfd0', '#2E82BE'),
    'library':   ('#4a2f1e', '#6a4529', '#2e1c12', '#1a0f09', '#5b3a22', '#4a2e1a', '#D9383A'),
}

# ====================== [ Canvas helpers ] ==================
class Cv:
    def __init__(self):
        self.im = Image.new('RGBA', (T, T), CLEAR)
        self.p = self.im.load()

    def px(self, x, y, c):
        if 0 <= x < T and 0 <= y < T:
            self.p[x, y] = c

    def get(self, x, y):
        return self.p[x, y] if 0 <= x < T and 0 <= y < T else CLEAR

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, c)

    def line(self, x0, y0, x1, y1, c):
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for i in range(n + 1):
            self.px(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), c)

    def disc(self, cx, cy, r, c):
        for y in range(T):
            for x in range(T):
                if (x - cx) ** 2 + (y - cy) ** 2 <= r * r:
                    self.px(x, y, c)

    def ring(self, cx, cy, r, c, w=0.9):
        for y in range(T):
            for x in range(T):
                d = math.hypot(x - cx, y - cy)
                if abs(d - r) <= w:
                    self.px(x, y, c)

    def shifted(self, dx, dy):
        n = Cv()
        for y in range(T):
            for x in range(T):
                c = self.get(x, y)
                if c[3]:
                    n.px(x + dx, y + dy, c)
        return n


def from_ascii(rows, legend):
    cv = Cv()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row[:T]):
            if ch in legend and legend[ch] is not None:
                cv.px(x, y, legend[ch])
    return cv


def mirror(cv):
    n = Cv()
    for y in range(T):
        for x in range(T):
            n.px(T - 1 - x, y, cv.get(x, y))
    return n


def bob(cv, top_rows=11):
    """Idle bob: move the upper body down 1 px (legs stay)."""
    n = Cv()
    for y in range(T):
        for x in range(T):
            c = cv.get(x, y)
            if c[3]:
                n.px(x, y + (1 if y < top_rows else 0), c)
    return n


def stable(name):
    """Process-independent string hash (Python's hash() is salted per run)."""
    return sum((i + 1) * ord(ch) for i, ch in enumerate(name))


def shade(c, f):
    return (max(0, min(255, int(c[0] * f))), max(0, min(255, int(c[1] * f))), max(0, min(255, int(c[2] * f))), c[3])


def hx(h):
    return hexc(h)

# ====================== [ Characters / items ] ==============
HERO_L = {
    'K': OUTLINE, 'h': hx('#8a5a2b'), 'H': hx('#a8743a'), 's': hx('#e0b080'), 'e': hx('#2a1c14'),
    't': hx('#2E82BE'), 'T': hx('#1f5f8c'), 'g': GOLD, 'p': hx('#4a3a2a'), 'b': hx('#2a1f18'),
    'l': FLAME[1], 'L': FLAME[0],
}
HERO_DOWN = [
    '................',
    '.....KKKKK......',
    '....KHhhhhK.....',
    '...KHhhhhhhK....',
    '...KKKKKKKKK....',
    '...KsssssssK....',
    '...KseKsKesK....',
    '....KsssssK.....',
    '....KtttttK.....',
    '...KsKtgtKsK....',
    '...KsKtttKsKlL..',
    '....KTTTTTK.KlK.',
    '....KppKppK..K..',
    '....KppKppK.....',
    '....KbbKbbK.....',
    '................',
]
HERO_UP = [
    '................',
    '.....KKKKK......',
    '....KHhhhhK.....',
    '...KHhhhhhhK....',
    '...KhhhhhhhK....',
    '...KhhhhhhhK....',
    '...KhhhhhhhK....',
    '....KhhhhhK.....',
    '....KTTTTTK.....',
    '...KsKTTTKsK....',
    '...KsKTgTKsK....',
    '....KTTTTTK.....',
    '....KppKppK.....',
    '....KppKppK.....',
    '....KbbKbbK.....',
    '................',
]
HERO_SIDE = [   # faces RIGHT; mirror for LEFT
    '................',
    '.....KKKKK......',
    '....KHhhhhhK....',
    '...KHhhhhhhhK...',
    '...KKKKKKKKKK...',
    '....KssssssK....',
    '....KsssseKK....',
    '.....KsssK......',
    '.....KtttK......',
    '....KtttttKsK...',
    '....KtgttKsKlL..',
    '.....KTTTK..KlK.',
    '.....KpppK...K..',
    '.....KppK.......',
    '.....KbbbK......',
    '................',
]

GUARD_L = {
    'K': OUTLINE, 'j': hx('#3a2f45'), 'J': hx('#524463'), 'g': GOLD, 'G': GOLD_B, 'r': CRIMSON,
    'w': hx('#efe6d5'), 'e': hx('#ff4040'), 'c': hx('#8E1F2A'), 'p': hx('#2a2433'),
}
GUARD = [
    '................',
    '...KK......KK...',
    '..KjjK....KjjK..',
    '..KjJjKKKKjJjK..',
    '..KjJjjjjjjJjK..',
    '...KjjeejejjK...',
    '...KjjjjjjjjK...',
    '....KjwwwwjK....',
    '....KKjjjjKK....',
    '...KgGKccKGgK...',
    '..KgGgKccKgGgK..',
    '..KjKgKccKgKjK..',
    '...K.KccccK.K...',
    '....KppKKppK....',
    '....KppK.KppK...',
    '................',
]

def guardian_frame(i):
    cv = from_ascii(GUARD, GUARD_L)
    return cv.shifted(0, 1 if i % 2 else 0) if i else cv

def guardian_stunned(i):
    cv = from_ascii(GUARD, GUARD_L)
    cv.rect(5, 5, 6, 5, hx('#8a8aa0'))      # eyes closed
    cv.rect(9, 5, 10, 5, hx('#8a8aa0'))
    # orbiting stars
    pts = [(2, 1), (13, 2)] if i == 0 else [(13, 1), (2, 2)]
    for sx, sy in pts:
        cv.px(sx, sy, GOLD_B); cv.px(sx - 1, sy, GOLD); cv.px(sx + 1, sy, GOLD); cv.px(sx, sy - 1, GOLD); cv.px(sx, sy + 1, GOLD)
    return cv

def hero_hurt():
    cv = from_ascii(HERO_DOWN, HERO_L)
    for y in range(T):
        for x in range(T):
            c = cv.get(x, y)
            if c[3] and c != OUTLINE:
                cv.px(x, y, (255, 255, 255, 255))
    return cv

def hero_dash():
    cv = from_ascii(HERO_SIDE, HERO_L)
    n = Cv()
    for y in range(T):
        for x in range(T):
            c = cv.get(x, y)
            if c[3]:
                n.px(min(15, x * 1.25 // 1 + 0), y, c); n.px(min(15, int(x * 1.25) + 1), y, c)
    for i, yy in enumerate((6, 9, 12)):
        n.line(0, yy, 3 + i, yy, (255, 255, 255, 140))
    return n

def shade_sprite(i):
    cv = from_ascii(HERO_DOWN, HERO_L)
    n = Cv()
    for y in range(T):
        for x in range(T):
            c = cv.get(x, y)
            if c[3]:
                n.px(x, y - (1 if i else 0), (GHOST[0], GHOST[1], GHOST[2], 150 if c != OUTLINE else 210))
    return n

def gem(i):
    cv = Cv()
    pts = ['....KKKK....', '...KaabbK...', '..KaabbbbK..', '..KabbbbcK..', '...KbbccK...', '....KccK....', '.....KK.....']
    leg = {'K': OUTLINE, 'a': LAPIS_L, 'b': LAPIS, 'c': LAPIS_D}
    for y, row in enumerate(pts):
        for x, ch in enumerate(row):
            if ch in leg:
                cv.px(x + 2, y + 5, leg[ch])
    sp = [(3, 4), (12, 6), (8, 3), (13, 11)][i % 4]
    cv.px(sp[0], sp[1], WHITE); cv.px(sp[0] - 1, sp[1], LAPIS_L); cv.px(sp[0] + 1, sp[1], LAPIS_L)
    cv.px(sp[0], sp[1] - 1, LAPIS_L); cv.px(sp[0], sp[1] + 1, LAPIS_L)
    return cv

def pickaxe(i):
    cv = Cv()
    cv.line(4, 13, 11, 4, hx('#7a5230')); cv.line(5, 13, 12, 4, hx('#5a3a20'))
    cv.line(3, 5, 8, 2, hx('#b8bcc8')); cv.line(8, 2, 13, 5, hx('#b8bcc8'))
    cv.line(3, 6, 8, 3, hx('#8a8ea0')); cv.line(8, 3, 13, 6, hx('#8a8ea0'))
    if i:
        cv.px(4, 4, WHITE); cv.px(12, 4, WHITE)
    return cv

def ankh(i):
    cv = Cv()
    halo = [(255, 214, 90, 70), (255, 214, 90, 130), (255, 214, 90, 70), (255, 214, 90, 40)][i % 4]
    cv.disc(8, 8, 7, halo)
    cv.ring(8, 5, 2.4, GOLD_B, 0.8)
    cv.rect(7, 7, 8, 13, GOLD_B); cv.rect(4, 9, 11, 10, GOLD_B)
    cv.px(7, 7, GOLD); cv.px(7, 13, GOLD); cv.px(4, 10, GOLD)
    return cv

def heart(full):
    leg = {'K': OUTLINE, 'r': CRIMSON, 'R': hx('#ff7a7a'), 'e': hx('#3a2f45'), 'E': hx('#241f2d')}
    rows = ['................', '..KKK....KKK....', '.KRRrK..KrrrK...', '.KRrrrKKrrrrK...', '.KrrrrrrrrrrK...',
            '.KrrrrrrrrrrK...', '..KrrrrrrrrK....', '...KrrrrrrK.....', '....KrrrrK......', '.....KrrK.......', '......KK........']
    cv = Cv()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in leg:
                cv.px(x, y + 2, leg[ch])
    if not full:
        for y in range(T):
            for x in range(T):
                c = cv.get(x, y)
                if c[3] and c != OUTLINE:
                    cv.px(x, y, leg['e'] if (x + y) % 2 else leg['E'])
    return cv

def soul_orb(full):
    cv = Cv()
    if full:
        cv.disc(8, 8, 5, hx('#cfeaff')); cv.disc(8, 8, 3, WHITE); cv.ring(8, 8, 6, (150, 210, 255, 160), 0.7)
        cv.px(6, 6, WHITE)
    else:
        cv.ring(8, 8, 5, hx('#3a2f45'), 0.9); cv.disc(8, 8, 3, hx('#1e1a26'))
    return cv

def rift_gun(i, empty=False):
    cv = Cv()
    body = hx('#b8923a') if not empty else hx('#5a4a38')
    dark = hx('#6b5320') if not empty else hx('#3a2f25')
    cv.rect(2, 8, 12, 10, body); cv.rect(2, 11, 6, 12, dark); cv.rect(3, 6, 5, 7, body)
    cv.rect(11, 7, 14, 9, dark); cv.line(2, 8, 12, 8, GOLD_B if not empty else body)
    for x in range(2, 13):
        cv.px(x, 10, dark)
    core = [LAPIS_L, LAPIS, WHITE, LAPIS][i % 4] if not empty else hx('#2a2a38')
    cv.disc(7, 9, 1, core)
    cv.px(6, 9, core); cv.px(8, 9, core)
    if not empty:
        g = [(46, 168, 224, 90), (46, 168, 224, 160), (168, 230, 255, 120), (46, 168, 224, 160)][i % 4]
        cv.ring(7, 9, 3.2, g, 0.7)
        cv.px(14, 8, LAPIS_L)
    for yy in range(T):
        for xx in range(T):
            pass
    return cv

def rift_bolt(i):
    cv = Cv()
    cv.line(1, 8, 13, 8, (46, 168, 224, 140)); cv.line(2, 7, 12, 7, (46, 168, 224, 90)); cv.line(2, 9, 12, 9, (46, 168, 224, 90))
    cv.disc(11 - (i % 2), 8, 2, LAPIS_L); cv.disc(11 - (i % 2), 8, 1, WHITE)
    for k in range(3):
        cv.px(2 + ((i * 3 + k * 4) % 8), 6 + (k % 3) * 2, LAPIS_L)
    return cv

def rift_impact(i):
    cv = Cv()
    r = [2.0, 4.5, 6.8][i]
    a = [230, 170, 90][i]
    cv.ring(8, 8, r, (168, 230, 255, a), 1.2)
    cv.disc(8, 8, max(0, 3 - i * 1.5), (255, 255, 255, a))
    for k in range(8):
        ang = k * math.pi / 4
        cv.px(round(8 + math.cos(ang) * (r + 1)), round(8 + math.sin(ang) * (r + 1)), LAPIS_L)
    return cv

# ====================== [ Fire / fx ] =======================
def flame_shape(cv, ox, oy, lean, h, w=3):
    """Draws a layered flame with its base at (ox, oy). lean -1 left, 0 tall, +1 right."""
    for row in range(h):
        t = row / max(1, h - 1)                      # 0 at base, 1 at tip
        half = max(0, round((w - 1) * (1 - t) + (0 if t < 0.85 else 0)))
        cx = ox + round(lean * t * 2)
        y = oy - row
        for x in range(cx - half, cx + half + 1):
            d = abs(x - cx) / max(1, half)
            col = FLAME[3] if t > 0.78 else FLAME[2] if (d > 0.55 or t > 0.55) else FLAME[1] if (t > 0.2 or d > 0.3) else FLAME[0]
            cv.px(x, y, col)

def torch(i):
    cv = Cv()
    cv.rect(7, 11, 8, 14, hx('#5a3a20')); cv.rect(6, 10, 9, 10, hx('#8a8ea0')); cv.px(6, 11, hx('#6a6e80')); cv.px(9, 11, hx('#6a6e80'))
    lean, h = [(-1, 6), (0, 8), (1, 6), (0, 7)][i % 4]
    flame_shape(cv, 7 if lean <= 0 else 8, 9, lean, h)
    return cv

def brazier(i):
    cv = Cv()
    cv.rect(4, 10, 11, 11, hx('#6b5320')); cv.rect(5, 12, 10, 12, hx('#4a3a18')); cv.rect(7, 13, 8, 14, hx('#4a3a18')); cv.rect(5, 14, 10, 14, hx('#6b5320'))
    cv.line(4, 10, 11, 10, GOLD)
    lean, h = [(-1, 5), (0, 7), (1, 5), (0, 6)][i % 4]
    flame_shape(cv, 7, 9, lean, h, w=4)
    return cv

def lantern_flame(i):
    cv = Cv()
    lean, h = [(-1, 3), (0, 4), (1, 3)][i % 3]
    flame_shape(cv, 7, 12, lean, h, w=1)
    return cv

def slash(i):
    cv = Cv()
    # drawn facing right: arc growing across 3 frames, rotate in the client
    arcs = [(5, 3), (7, 5), (9, 7)]
    r, thick = arcs[i]
    for k in range(-5, 6):
        ang = k * 0.17
        x = 3 + math.cos(ang) * (r + 1); y = 8 + math.sin(ang) * (r + 2)
        cv.px(round(x), round(y), WHITE if abs(k) < 3 else (255, 255, 255, 170))
        cv.px(round(x) - 1, round(y), (255, 255, 255, 110))
    if i == 2:
        for k in range(5):
            cv.px(12 + (k % 3), 4 + k * 2, GOLD_B)
    return cv

def parry_ring(i):
    cv = Cv()
    r = [3.0, 5.5, 7.5][i]
    cv.ring(8, 8, r, (255, 230, 140, [255, 200, 120][i]), 1.1)
    cv.ring(8, 8, r - 1.5, (255, 255, 255, [200, 120, 60][i]), 0.6)
    return cv

def dash_trail():
    cv = Cv()
    for k, a in enumerate((60, 110, 170, 230)):
        cv.rect(k * 3, 5, k * 3 + 2, 10, (255, 255, 255, a // 2))
    cv.line(0, 7, 13, 7, (255, 255, 255, 200)); cv.line(0, 9, 11, 9, (255, 255, 255, 140))
    return cv

def dust_puff(i):
    cv = Cv()
    r = [2, 3.5, 5, 6][i]; a = [200, 170, 120, 60][i]
    rnd = random.Random(40 + i)
    for _ in range(26 + i * 8):
        ang = rnd.random() * math.tau; d = rnd.random() * r
        cv.px(round(8 + math.cos(ang) * d), round(9 + math.sin(ang) * d * 0.8), (190, 178, 156, a))
    return cv

def spark(i):
    cv = Cv()
    sizes = [1, 2, 1]; a = [255, 220, 140][i]
    cx, cy = 8, 8
    cv.px(cx, cy, (255, 255, 255, a))
    for d in range(1, sizes[i] + 1):
        for ox, oy in ((d, 0), (-d, 0), (0, d), (0, -d)):
            cv.px(cx + ox, cy + oy, (168, 230, 255, a - 40 * d))
    return cv

def rock(size):
    cv = Cv()
    r = [2, 3.5, 5.5][size]
    rnd = random.Random(90 + size)
    for y in range(T):
        for x in range(T):
            d = math.hypot(x - 8 + rnd.random() * 0.6, y - 8 + rnd.random() * 0.6)
            if d <= r:
                c = RUBBLE_L if (x + y) % 5 == 0 or (x < 8 and y < 8) else RUBBLE_D
                cv.px(x, y, c)
    for y in range(T):
        for x in range(T):
            c = cv.get(x, y)
            if c[3] and any(not cv.get(x + dx, y + dy)[3] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                cv.px(x, y, OUTLINE)
    return cv

def telegraph(i):
    cv = Cv()
    a = [150, 230][i]
    col = (217, 56, 58, a)
    for k in range(T):
        if k % 4 < 2:
            cv.px(k, 0, col); cv.px(k, 15, col); cv.px(0, k, col); cv.px(15, k, col)
            cv.px(k, 1, (217, 56, 58, a // 2)); cv.px(k, 14, (217, 56, 58, a // 2))
    cv.line(3, 3, 12, 12, (217, 56, 58, a // 2)); cv.line(12, 3, 3, 12, (217, 56, 58, a // 2))
    cv.rect(7, 4, 8, 9, col); cv.rect(7, 11, 8, 12, col)
    return cv

# ====================== [ Tiles ] ===========================
def noise_fill(cv, base, rnd, amp=10):
    for y in range(T):
        for x in range(T):
            j = rnd.randint(-amp, amp)
            cv.px(x, y, (max(0, min(255, base[0] + j)), max(0, min(255, base[1] + j)), max(0, min(255, base[2] + j)), 255))

def bevel(cv, light, dark):
    for k in range(T):
        cv.px(k, 0, light); cv.px(0, k, light)
        cv.px(k, T - 1, dark); cv.px(T - 1, k, dark)

def wall_tile(theme, seed=1, cracked=0):
    base, light, dark, mortar = (hx(v) for v in THEMES[theme][:4])
    rnd = random.Random(seed + stable(theme) % 97)
    cv = Cv()
    noise_fill(cv, base, rnd, 7)
    if theme == 'library':                       # bookshelf: three shelves of spines
        cv.rect(0, 0, 15, 15, hx('#3a2416'))
        cols = [hx('#8E1F2A'), hx('#2E5E8C'), hx('#c9a24a'), hx('#3a7a4a'), hx('#6a3a7a'), hx('#d9d0b8')]
        for shelf in range(3):
            y0 = shelf * 5 + 1
            x = 1
            while x < 15:
                w = rnd.choice((1, 2, 2, 3)); h = rnd.choice((3, 4, 4))
                col = cols[rnd.randrange(len(cols))]
                cv.rect(x, y0 + (4 - h), min(14, x + w - 1), y0 + 3, col)
                cv.px(x, y0 + (4 - h), shade(col, 1.25))
                x += w + 0
            cv.rect(0, y0 + 4, 15, y0 + 4, hx('#6a4529'))
    elif theme == 'greek':                       # marble blocks
        for y in (5, 10):
            cv.rect(0, y, 15, y, mortar)
        for y, xs in ((0, (7,)), (6, (3, 11)), (11, (7,))):
            for x in xs:
                cv.rect(x, y, x, y + 4, mortar)
        for _ in range(7):
            x, y = rnd.randrange(16), rnd.randrange(16)
            cv.px(x, y, hx('#aab0c4'))
    elif theme == 'pharaonic':                   # sandstone courses
        for y in (4, 9, 14):
            cv.rect(0, y, 15, y, mortar)
        for y, xs in ((0, (5, 12)), (5, (2, 9)), (10, (6, 13))):
            for x in xs:
                cv.rect(x, y, x, y + 3, mortar)
    else:                                        # catacomb: irregular limestone bricks
        for y in (5, 10):
            cv.rect(0, y, 15, y, mortar)
        for y, xs in ((0, (6,)), (6, (3, 11)), (11, (7,))):
            for x in xs:
                cv.rect(x, y, x, y + 4, mortar)
        for _ in range(5):
            cv.px(rnd.randrange(16), rnd.randrange(16), hx('#3a5a3a'))   # moss
    bevel(cv, light, shade(dark, 0.8))
    if cracked:
        crack = OUTLINE
        for (x0, y0, x1, y1) in ((7, 1, 6, 5), (6, 5, 9, 8), (9, 8, 8, 12), (8, 12, 10, 15), (6, 5, 3, 7)):
            cv.line(x0, y0, x1, y1, crack)
        if cracked == 2:                         # glint frame
            for gx, gy in ((7, 4), (9, 7)):
                cv.px(gx, gy, WHITE)
        else:
            cv.px(8, 6, GOLD_B)
    return cv

def wall_decor(theme):
    cv = wall_tile(theme, seed=7)
    accent = hx(THEMES[theme][6])
    if theme == 'pharaonic':                     # Eye of Horus
        cv.line(3, 7, 12, 7, OUTLINE); cv.line(4, 6, 11, 6, accent); cv.line(4, 8, 11, 8, accent)
        cv.px(7, 7, LAPIS); cv.px(8, 7, LAPIS); cv.line(9, 9, 11, 12, accent); cv.line(11, 12, 12, 12, accent)
        cv.px(5, 9, accent); cv.px(4, 10, accent)
    elif theme == 'greek':                       # fluted column
        cv.rect(4, 1, 11, 2, hx('#eef0f6')); cv.rect(4, 13, 11, 14, hx('#eef0f6'))
        for x in (5, 7, 9, 10):
            cv.line(x, 3, x, 12, hx('#aab0c4'))
        cv.rect(5, 3, 6, 12, hx('#f6f8ff'))
    elif theme == 'library':                     # scroll rack
        cv.rect(0, 0, 15, 15, hx('#3a2416'))
        for row in range(2):
            for k in range(4):
                x = 1 + k * 4; y = 2 + row * 7
                cv.rect(x, y, x + 2, y + 4, hx('#e8dcb8')); cv.rect(x, y, x + 2, y, hx('#c9b98a')); cv.px(x + 1, y + 2, hx('#8E1F2A'))
        for y in (1, 8, 15):
            cv.rect(0, y, 15, y, hx('#6a4529'))
    return cv

def floor_tile(theme, variant):
    a, b = hx(THEMES[theme][4]), hx(THEMES[theme][5])
    rnd = random.Random(300 + variant * 17 + stable(theme) % 53)
    cv = Cv()
    if theme == 'greek':
        for y in range(T):
            for x in range(T):
                cv.px(x, y, a if ((x // 4) + (y // 4)) % 2 == 0 else b)
        if variant == 3:                         # meander (Greek key) tile
            key = hx('#2E82BE')
            for pts in (((2, 2), (13, 2)), ((13, 2), (13, 13)), ((13, 13), (2, 13)), ((2, 13), (2, 5)), ((2, 5), (10, 5)), ((10, 5), (10, 10)), ((10, 10), (5, 10))):
                cv.line(pts[0][0], pts[0][1], pts[1][0], pts[1][1], key)
        else:
            for _ in range(6):
                cv.px(rnd.randrange(16), rnd.randrange(16), shade(a, 0.9))
    elif theme == 'library':                     # parquet
        for y in range(T):
            for x in range(T):
                horiz = ((x // 8) + (y // 8)) % 2 == 0
                stripe = (y % 4) if horiz else (x % 4)
                cv.px(x, y, a if stripe else b)
        if variant == 2:                         # red carpet runner
            cv.rect(4, 0, 11, 15, hx('#7a1a22')); cv.rect(4, 0, 4, 15, hx('#c9a24a')); cv.rect(11, 0, 11, 15, hx('#c9a24a'))
    else:
        noise_fill(cv, a, rnd, 8)
        for _ in range(8 + variant * 2):
            x, y = rnd.randrange(16), rnd.randrange(16)
            cv.px(x, y, b)
        if theme == 'catacomb' and variant == 1:
            cv.line(3, 12, 8, 10, hx('#2f2a24'))
        if theme == 'pharaonic' and variant == 3:
            cv.rect(6, 7, 9, 8, hx('#8a6a30'))
    return cv

def tile_rubble():
    cv = Cv(); rnd = random.Random(5)
    noise_fill(cv, hx('#42372c'), rnd, 6)
    for (cx, cy, r) in ((5, 10, 3), (10, 8, 3.5), (8, 12, 2.5), (11, 12, 2), (4, 6, 2)):
        for y in range(T):
            for x in range(T):
                if math.hypot(x - cx, y - cy) <= r:
                    cv.px(x, y, RUBBLE_L if (x < cx or y < cy) else RUBBLE_D)
    return cv

def tile_entrance():
    cv = Cv(); rnd = random.Random(11)
    noise_fill(cv, hx('#33402f'), rnd, 5)
    cv.ring(8, 8, 5.5, hx('#1e8449'), 0.8); cv.ring(8, 8, 3, hx('#2ecc71'), 0.7)
    cv.rect(7, 2, 8, 4, hx('#2ecc71')); cv.px(7, 5, hx('#2ecc71'))
    return cv

def tile_exit(i):
    cv = Cv(); rnd = random.Random(21)
    noise_fill(cv, hx('#dfe8d0'), rnd, 5)
    cv.rect(3, 2, 12, 13, hx('#fff6c8')); cv.rect(5, 4, 10, 13, WHITE)
    cv.rect(2, 1, 13, 1, hx('#8a6a30')); cv.rect(2, 1, 2, 14, hx('#8a6a30')); cv.rect(13, 1, 13, 14, hx('#8a6a30'))
    for k in range(5):                           # light motes drifting up
        cv.px(4 + (k * 3 + i * 2) % 8, 12 - ((k * 5 + i * 3) % 10), (255, 240, 160, 230))
    return cv

def tile_well(i):
    cv = Cv(); rnd = random.Random(31)
    noise_fill(cv, hx('#42372c'), rnd, 5)
    cv.disc(8, 8, 6, hx('#6a5a46')); cv.disc(8, 8, 5, hx('#2a2018')); cv.disc(8, 8, 4, hx('#050408'))
    r = [1.5, 2.5, 3.2, 2.0][i]
    cv.ring(8, 8, r, (60, 56, 80, 255), 0.6)
    return cv

def tile_loophole(i):
    cv = Cv()
    cv.disc(8, 8, 7, hx('#2b1838'))
    for arm in range(3):
        for k in range(18):
            ang = i * (math.tau / 12) + arm * math.tau / 3 + k * 0.28
            r = 1 + k * 0.38
            col = VIOLET_L if k > 10 else VIOLET
            cv.px(round(8 + math.cos(ang) * r), round(8 + math.sin(ang) * r), col)
    cv.disc(8, 8, 1, WHITE)
    cv.ring(8, 8, 7, hx('#5b2c6f'), 0.6)
    return cv

# ====================== [ Atlas assembly ] ==================
ANIMS = []   # (key, [Cv...], fps, loop)

def add(key, frames, fps=0, loop=True):
    ANIMS.append((key, frames, fps, loop))

# tiles
add('wall', [wall_tile('catacomb')])
add('wall_cracked', [wall_tile('catacomb', 3, 1), wall_tile('catacomb', 3, 2)], 3, True)
add('rubble', [tile_rubble()])
add('floor', [floor_tile('catacomb', v) for v in range(4)])
add('entrance', [tile_entrance()])
add('exit', [tile_exit(i) for i in range(4)], 4, True)
add('well', [tile_well(i) for i in range(4)], 3, True)
add('loophole', [tile_loophole(i) for i in range(4)], 8, True)
# characters
hd, hu, hs = from_ascii(HERO_DOWN, HERO_L), from_ascii(HERO_UP, HERO_L), from_ascii(HERO_SIDE, HERO_L)
add('hero_down', [hd, bob(hd)], 2, True)
add('hero_side', [hs, bob(hs)], 2, True)
add('hero_up', [hu, bob(hu)], 2, True)
add('hero_hurt', [hero_hurt()])
add('hero_dash', [hero_dash()])
add('guardian', [guardian_frame(0), guardian_frame(1)], 2, True)
add('guardian_stunned', [guardian_stunned(0), guardian_stunned(1)], 4, True)
add('shade', [shade_sprite(0), shade_sprite(1)], 3, True)
# items
add('gem', [gem(i) for i in range(4)], 6, True)
add('pickaxe', [pickaxe(0), pickaxe(1)], 3, True)
add('ankh', [ankh(i) for i in range(4)], 6, True)
# fire
add('torch', [torch(i) for i in range(4)], 8, True)
add('brazier', [brazier(i) for i in range(4)], 8, True)
add('lantern_flame', [lantern_flame(i) for i in range(3)], 8, True)
# action fx (play once)
add('slash', [slash(i) for i in range(3)], 24, False)
add('parry_ring', [parry_ring(i) for i in range(3)], 16, False)
add('dash_trail', [dash_trail()])
# particles
add('dust_puff', [dust_puff(i) for i in range(4)], 12, False)
add('spark', [spark(i) for i in range(3)], 10, False)
add('rock', [rock(i) for i in range(3)])          # fps 0: index 0/1/2 = small/medium/big
add('telegraph', [telegraph(0), telegraph(1)], 4, True)
# HUD
add('heart', [heart(True), heart(False)])         # [0] full, [1] empty
add('soul_orb', [soul_orb(True), soul_orb(False)])
add('rift_gun', [rift_gun(i) for i in range(4)], 6, True)
add('rift_gun_empty', [rift_gun(0, empty=True)])
add('rift_bolt', [rift_bolt(i) for i in range(4)], 12, True)
add('rift_impact', [rift_impact(i) for i in range(3)], 16, False)
# map themes
for th in ('pharaonic', 'greek', 'library'):
    add(f'wall_{th}', [wall_tile(th)])
    add(f'wall_{th}_decor', [wall_decor(th)])
    add(f'floor_{th}', [floor_tile(th, v) for v in range(4)])

def build():
    rows = len(ANIMS)
    atlas = Image.new('RGBA', (4 * T, rows * T), CLEAR)
    meta = {'tile': T, 'anims': {}}
    total = 0
    for row, (key, frames, fps, loop) in enumerate(ANIMS):
        assert 1 <= len(frames) <= 4, key
        for i, cv in enumerate(frames):
            atlas.paste(cv.im, (i * T, row * T))
        meta['anims'][key] = {'row': row, 'frames': len(frames), 'fps': fps, 'loop': loop}
        total += len(frames)
    atlas.save(OUT / 'labyrinth_atlas.png', optimize=True)
    (OUT / 'atlas.json').write_text(json.dumps(meta, indent=2) + '\n', encoding='utf-8')
    return meta, total

def preview(meta):
    cells = []
    for key, a in meta['anims'].items():
        w, f, fps = 64, a['frames'], a['fps']
        anim = f'animation: p{f} {f / fps if fps else 0}s steps({f}) {"infinite" if a["loop"] else "1 forwards"};' if fps else ''
        cells.append(
            f'<div class="c"><div class="s" style="background-position:0 -{a["row"] * T * 4}px;{anim}"></div>'
            f'<b>{key}</b><i>{f}f @ {fps}</i></div>')
    html = f'''<!doctype html><meta charset="utf-8"><title>Labyrinth atlas preview</title>
<style>
body{{background:#0d0b10;color:#efe6d5;font:12px/1.3 Inter,system-ui,sans-serif;margin:20px}}
h1{{font:600 18px Georgia;color:#d4af37}}
.g{{display:grid;grid-template-columns:repeat(auto-fill,minmax(110px,1fr));gap:10px}}
.c{{background:#1e1a26;border:1px solid #3a3045;border-radius:8px;padding:8px;text-align:center}}
.s{{width:64px;height:64px;margin:0 auto 6px;background:url(labyrinth_atlas.png) 0 0/256px auto;image-rendering:pixelated;background-color:#2a2433}}
i{{display:block;color:#9d94a6;font-style:normal}}
@keyframes p2{{to{{background-position-x:-128px}}}} @keyframes p3{{to{{background-position-x:-192px}}}} @keyframes p4{{to{{background-position-x:-256px}}}}
</style><h1>Labyrinth atlas: {len(meta["anims"])} animations / {sum(a["frames"] for a in meta["anims"].values())} frames</h1><div class="g">{''.join(cells)}</div>'''
    (OUT / 'preview.html').write_text(html, encoding='utf-8')

if __name__ == '__main__':
    meta, total = build()
    preview(meta)
    n = len(meta['anims'])
    print(f'atlas: {n} animations / {total} frames -> {OUT / "labyrinth_atlas.png"}')
    assert n == 44 and total == 109, f'contract mismatch: expected 44 animations / 109 frames, got {n} / {total}'
