#!/usr/bin/env python3
"""
generate_tiles_hd.py - procedural 64x64 environment tiles for the four map themes (Part 17.1 file-name contract).

  python3 tools/generate_tiles_hd.py [--out client/src/assets/tiles_hd]

Writes   <out>/<theme>/{wall,wall_decor,wall_cracked,floor_0..3,rubble,well,entrance,debris_s,debris_m,debris_l}.png
         <out>/shared/{loophole_0..3,exit}.png
Themes:  catacomb, pharaonic, greek, library.

Art is replaceable BY FILE NAME: drop any better 64x64 PNG over a generated one and the game picks it up, no code change.
Lighting rule enforced by every tile: light comes from the TOP-LEFT (highlight on top/left edges, shade on bottom/right).
Output is deterministic (fixed seeds, no salted hashes).
"""
import argparse
import math
import random
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

S = 64


def rgb(h):
    h = h.lstrip('#')
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)


def stable(name):
    return sum((i + 1) * ord(c) for i, c in enumerate(name))


def value_noise(seed, scale, size=S):
    """Smooth tileable-ish value noise in 0..1."""
    rng = np.random.default_rng(seed)
    n = max(2, size // scale)
    grid = rng.random((n + 1, n + 1))
    im = Image.fromarray((grid * 255).astype(np.uint8)).resize((size, size), Image.BICUBIC)
    return np.asarray(im, dtype=np.float32) / 255.0


def fbm(seed, size=S):
    return 0.5 * value_noise(seed, 16) + 0.3 * value_noise(seed + 1, 8) + 0.2 * value_noise(seed + 2, 4)


def to_img(arr, alpha=None):
    a = np.clip(arr, 0, 255).astype(np.uint8)
    im = Image.fromarray(a, 'RGB').convert('RGBA')
    if alpha is not None:
        im.putalpha(Image.fromarray(alpha.astype(np.uint8), 'L'))
    return im


def light_gradient(strength=0.18):
    """Top-left light: brighter at top-left, darker at bottom-right."""
    y, x = np.mgrid[0:S, 0:S].astype(np.float32)
    g = 1.0 + strength * (1.0 - (x + y) / (S * 1.0)) - strength * 0.5
    return g[..., None]


def bevel(im, hi=0.35, lo=0.35, w=2):
    a = np.asarray(im.convert('RGB'), dtype=np.float32).copy()
    for k in range(w):
        f = 1 + hi * (1 - k / w)
        a[k, :, :] *= f; a[:, k, :] *= f
        g = 1 - lo * (1 - k / w)
        a[S - 1 - k, :, :] *= g; a[:, S - 1 - k, :] *= g
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGB').convert('RGBA')


def stone(base, light, dark, seed, course=(21, 43), jitter=3, mortar='#120e14'):
    """Brick/block wall with per-block shading. course = y positions of horizontal joints."""
    n = fbm(seed)
    rnd = random.Random(seed)
    col = np.zeros((S, S, 3), np.float32)
    base, light, dark = rgb(base), rgb(light), rgb(dark)
    rows = [0] + list(course) + [S]
    joints_x = []
    for r in range(len(rows) - 1):
        y0, y1 = rows[r], rows[r + 1]
        bw = rnd.choice((26, 30, 34))
        off = rnd.randrange(0, bw)
        x = -off
        while x < S:
            x1 = x + bw + rnd.randint(-jitter, jitter)
            tone = rnd.uniform(-0.07, 0.07)
            for yy in range(y0, y1):
                for xx in range(max(0, x), min(S, x1)):
                    t = np.clip(n[yy, xx] * 1.2 + tone, 0, 1)
                    col[yy, xx] = dark * (1 - t) + light * t if t < 0.5 else base * (1.6 - t) + light * (t - 0.6)
            joints_x.append((y0, y1, x1))
            x = x1
    m = rgb(mortar)
    img = to_img(col * light_gradient())
    d = ImageDraw.Draw(img)
    mc = tuple(int(v) for v in m) + (255,)
    for y in course:
        d.line([(0, y), (S, y)], fill=mc, width=2)
    for (y0, y1, x1) in joints_x:
        if 0 < x1 < S:
            d.line([(x1, y0), (x1, y1)], fill=mc, width=2)
    # highlight under each horizontal joint (top-left light)
    hl = tuple(int(v) for v in np.clip(light * 1.15, 0, 255)) + (110,)
    for y in course:
        d.line([(0, y + 2), (S, y + 2)], fill=hl, width=1)
    return bevel(img)


def speckle(img, seed, n, colors, size=(1, 2)):
    rnd = random.Random(seed)
    d = ImageDraw.Draw(img)
    for _ in range(n):
        x, y = rnd.randrange(S), rnd.randrange(S)
        s = rnd.randint(*size)
        d.rectangle([x, y, x + s, y + s], fill=rnd.choice(colors))
    return img


def cracks(img, seed, glint=False):
    rnd = random.Random(seed)
    d = ImageDraw.Draw(img)
    x, y = 30 + rnd.randint(-4, 4), 2
    pts = [(x, y)]
    for _ in range(9):
        x += rnd.randint(-7, 7); y += rnd.randint(5, 9)
        pts.append((min(S - 2, max(2, x)), min(S - 1, y)))
    d.line(pts, fill=(14, 11, 16, 255), width=3)
    d.line(pts, fill=(60, 52, 70, 255), width=1)
    bx, by = pts[4]
    d.line([(bx, by), (bx - 14, by + 6), (bx - 22, by + 4)], fill=(14, 11, 16, 255), width=2)
    if glint:
        for gx, gy in (pts[3], pts[6]):
            d.ellipse([gx - 2, gy - 2, gx + 2, gy + 2], fill=(255, 240, 180, 230))
    return img


THEME = {
    #            wall base  light     dark      floor a    floor b    mortar     accent
    'catacomb':  ('#37405a', '#566282', '#222839', '#4a4338', '#3b352c', '#0e0c14', '#2ea8e0'),
    'pharaonic': ('#a07c4a', '#d2a868', '#6a4e2c', '#b8955c', '#9b7a48', '#3a2a14', '#d4af37'),
    'greek':     ('#cfd3e0', '#f4f6fc', '#8f96ad', '#e4e7f0', '#c3c8d8', '#6f7790', '#2E82BE'),
    'library':   ('#5b3a22', '#85592f', '#2e1c12', '#6a4529', '#573820', '#150c07', '#D9383A'),
}


def make_wall(theme, variant=0):
    wb, wl, wd, fa, fb, mortar, accent = THEME[theme]
    seed = 100 + stable(theme) + variant
    if theme == 'library':
        return library_shelf(seed, decor=False)
    course = (21, 43) if theme != 'greek' else (32,)
    img = stone(wb, wl, wd, seed, course=course, mortar=mortar)
    if theme == 'catacomb':
        speckle(img, seed, 26, [(60, 90, 60, 200), (50, 76, 50, 180)])        # moss
        # damp streaks
        d = ImageDraw.Draw(img)
        for x in (12, 40):
            d.line([(x, 0), (x + 1, 20)], fill=(30, 40, 60, 90), width=2)
    elif theme == 'greek':
        n = value_noise(seed + 9, 6)
        a = np.asarray(img.convert('RGB'), dtype=np.float32)
        veins = (np.abs(np.sin((np.arange(S)[None, :] * 0.18) + n * 9)) < 0.07).astype(np.float32)[..., None]
        a = a * (1 - 0.25 * veins) + 20 * veins
        img = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGB').convert('RGBA')
        img = bevel(img, 0.2, 0.25)
    elif theme == 'pharaonic':
        speckle(img, seed, 40, [(235, 205, 150, 120), (110, 80, 40, 120)], size=(0, 1))
    return img


def library_shelf(seed, decor):
    rnd = random.Random(seed)
    img = Image.new('RGBA', (S, S), (46, 28, 18, 255))
    d = ImageDraw.Draw(img)
    spines = [(142, 31, 42), (46, 94, 140), (201, 162, 74), (58, 122, 74), (106, 58, 122), (217, 208, 184), (160, 80, 40)]
    for shelf in range(3):
        y0 = 3 + shelf * 20
        if not decor:
            x = 3
            while x < S - 3:
                w = rnd.choice((4, 5, 6, 7)); h = rnd.randint(11, 16)
                c = rnd.choice(spines)
                d.rectangle([x, y0 + 16 - h, x + w - 1, y0 + 15], fill=c + (255,))
                d.line([(x, y0 + 16 - h), (x, y0 + 15)], fill=tuple(min(255, int(v * 1.3)) for v in c) + (255,))
                d.line([(x + w - 1, y0 + 16 - h), (x + w - 1, y0 + 15)], fill=tuple(int(v * 0.6) for v in c) + (255,))
                d.line([(x + 1, y0 + 20 - h - 4), (x + w - 2, y0 + 20 - h - 4)], fill=(230, 200, 120, 200))
                x += w + 1
        else:                                   # scroll rack
            for k in range(5):
                x = 4 + k * 12
                d.rectangle([x, y0 + 3, x + 8, y0 + 15], fill=(232, 220, 184, 255))
                d.rectangle([x, y0 + 3, x + 8, y0 + 5], fill=(201, 185, 138, 255))
                d.ellipse([x + 1, y0 + 8, x + 7, y0 + 13], outline=(142, 31, 42, 255))
        d.rectangle([0, y0 + 16, S, y0 + 19], fill=(106, 69, 41, 255))
        d.line([(0, y0 + 16), (S, y0 + 16)], fill=(150, 100, 60, 255))
    d.rectangle([0, 0, S - 1, S - 1], outline=(21, 12, 7, 255), width=2)
    return bevel(img, 0.25, 0.35)


def make_wall_decor(theme):
    img = make_wall(theme, variant=7)
    d = ImageDraw.Draw(img)
    accent = tuple(int(v) for v in rgb(THEME[theme][6])) + (255,)
    if theme == 'pharaonic':                    # Eye of Horus, painted frieze
        d.rectangle([6, 22, 58, 42], fill=(150, 110, 60, 255), outline=(60, 40, 18, 255))
        d.polygon([(10, 32), (22, 26), (36, 26), (50, 32), (36, 38), (22, 38)], fill=(240, 232, 200, 255), outline=(20, 20, 40, 255))
        d.ellipse([27, 27, 39, 38], fill=(46, 100, 168, 255), outline=(10, 10, 30, 255)); d.ellipse([31, 30, 35, 34], fill=(10, 10, 20, 255))
        d.line([(10, 32), (4, 30)], fill=(20, 20, 40, 255), width=2)
        d.line([(34, 38), (38, 46), (46, 48)], fill=accent, width=3)
        d.ellipse([44, 46, 50, 52], fill=accent)
        d.line([(10, 44), (54, 44)], fill=(70, 50, 24, 255), width=2)
    elif theme == 'greek':                      # fluted column with capital and base
        d.rectangle([14, 6, 50, 14], fill=(244, 246, 252, 255), outline=(143, 150, 173, 255))
        d.rectangle([14, 52, 50, 60], fill=(244, 246, 252, 255), outline=(143, 150, 173, 255))
        for k in range(5):
            x = 18 + k * 7
            d.rectangle([x, 14, x + 5, 52], fill=(236, 239, 247, 255))
            d.line([(x, 14), (x, 52)], fill=(255, 255, 255, 255)); d.line([(x + 5, 14), (x + 5, 52)], fill=(160, 168, 190, 255))
    elif theme == 'library':
        img = library_shelf(900, decor=True)
    return img


def make_floor(theme, v):
    wb, wl, wd, fa, fb, mortar, accent = THEME[theme]
    seed = 500 + stable(theme) * 3 + v * 11
    rnd = random.Random(seed)
    A, B = rgb(fa), rgb(fb)
    n = fbm(seed)
    if theme == 'greek':
        y, x = np.mgrid[0:S, 0:S]
        chk = (((x // 16) + (y // 16)) % 2).astype(np.float32)[..., None]
        col = A * (1 - chk) + B * chk
        col = col * (0.94 + 0.1 * n[..., None]) * light_gradient(0.08)
        img = to_img(col)
        d = ImageDraw.Draw(img)
        for k in range(0, S, 16):
            d.line([(k, 0), (k, S)], fill=(150, 156, 176, 120)); d.line([(0, k), (S, k)], fill=(150, 156, 176, 120))
        if v == 3:                              # meander tile
            key = tuple(int(c) for c in rgb(accent)) + (255,)
            pts = [(8, 8), (56, 8), (56, 56), (8, 56), (8, 20), (44, 20), (44, 44), (20, 44), (20, 32)]
            d.line(pts, fill=key, width=3)
        return img
    if theme == 'library':                      # parquet
        y, x = np.mgrid[0:S, 0:S]
        horiz = (((x // 32) + (y // 32)) % 2 == 0)
        stripe = np.where(horiz, (y % 8) < 7, (x % 8) < 7)
        col = np.where(stripe[..., None], A, B * 0.78)
        col = col * (0.92 + 0.14 * n[..., None]) * light_gradient(0.1)
        img = to_img(col)
        d = ImageDraw.Draw(img)
        for k in range(0, S, 32):
            d.line([(k, 0), (k, S)], fill=(25, 14, 8, 150)); d.line([(0, k), (S, k)], fill=(25, 14, 8, 150))
        if v == 2:                              # carpet runner
            d.rectangle([14, 0, 49, S], fill=(122, 26, 34, 255)); d.rectangle([14, 0, 17, S], fill=(201, 162, 74, 255)); d.rectangle([46, 0, 49, S], fill=(201, 162, 74, 255))
            for yy in range(4, S, 14):
                d.polygon([(32, yy), (38, yy + 6), (32, yy + 12), (26, yy + 6)], outline=(201, 162, 74, 255))
        return img
    col = (A * (1 - n[..., None]) + B * n[..., None]) * light_gradient(0.1)
    img = to_img(col)
    d = ImageDraw.Draw(img)
    if theme == 'catacomb':
        d.line([(0, 31), (S, 33)], fill=(20, 18, 24, 130), width=1)
        d.line([(31, 0), (33, S)], fill=(20, 18, 24, 130), width=1)
        speckle(img, seed, 20 + v * 6, [(28, 24, 30, 160), (90, 84, 72, 120)])
        if v == 1:                              # puddle
            d.ellipse([14, 36, 44, 54], fill=(40, 70, 100, 90))
    else:
        for k in range(0, S, 32):
            d.line([(k, 0), (k, S)], fill=(80, 58, 30, 110)); d.line([(0, k), (S, k)], fill=(80, 58, 30, 110))
        speckle(img, seed, 30, [(230, 200, 140, 90), (90, 64, 32, 120)], size=(0, 1))
        if v == 3:                              # inlaid ankh
            d.ellipse([27, 12, 37, 24], outline=(212, 175, 55, 255), width=2); d.rectangle([30, 22, 34, 48], fill=(212, 175, 55, 255)); d.rectangle([22, 30, 42, 34], fill=(212, 175, 55, 255))
    return img


def make_rubble(theme):
    img = make_floor(theme, 0)
    d = ImageDraw.Draw(img)
    rnd = random.Random(70 + stable(theme))
    base = {'catacomb': (84, 90, 112), 'pharaonic': (150, 118, 72), 'greek': (200, 204, 218), 'library': (96, 62, 36)}[theme]
    for _ in range(11):
        cx, cy, r = rnd.randint(8, 56), rnd.randint(14, 58), rnd.randint(5, 11)
        pts = [(cx + math.cos(a) * r * rnd.uniform(.7, 1.1), cy + math.sin(a) * r * rnd.uniform(.6, 1.0)) for a in np.linspace(0, math.tau, 7, endpoint=False)]
        d.polygon(pts, fill=base + (255,), outline=(14, 11, 16, 255))
        d.polygon([(cx - r * .5, cy - r * .2), (cx, cy - r * .7), (cx + r * .3, cy - r * .3)], fill=tuple(min(255, v + 40) for v in base) + (255,))
    if theme == 'library':
        for _ in range(5):
            x, y = rnd.randint(4, 50), rnd.randint(4, 50)
            d.polygon([(x, y), (x + 12, y + 2), (x + 10, y + 12), (x - 1, y + 9)], fill=(232, 220, 184, 255), outline=(150, 130, 90, 255))
    return img


def make_well(theme):
    img = make_floor(theme, 0)
    d = ImageDraw.Draw(img)
    cx = cy = 32
    d.ellipse([cx - 27, cy - 27, cx + 27, cy + 27], fill=(52, 44, 36, 255), outline=(14, 11, 16, 255), width=2)
    for r, c in ((24, (28, 22, 20)), (20, (14, 11, 12)), (15, (6, 5, 8)), (9, (2, 2, 4))):
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=c + (255,))
    d.arc([cx - 27, cy - 27, cx + 27, cy + 27], 180, 270, fill=(150, 130, 100, 255), width=3)
    return img


def make_entrance(theme):
    img = make_floor(theme, 0)
    d = ImageDraw.Draw(img, 'RGBA')
    d.ellipse([8, 8, 56, 56], outline=(46, 204, 113, 255), width=3)
    d.ellipse([16, 16, 48, 48], outline=(30, 132, 73, 255), width=2)
    d.polygon([(32, 14), (40, 26), (35, 26), (35, 44), (29, 44), (29, 26), (24, 26)], fill=(46, 204, 113, 230))
    d.ellipse([2, 2, 62, 62], outline=(46, 204, 113, 70), width=2)
    return img


def make_debris(theme, size):
    px = {'s': 20, 'm': 34, 'l': 52}[size]
    img = Image.new('RGBA', (px, px), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    rnd = random.Random(stable(theme) * 7 + px)
    base = {'catacomb': (92, 98, 122), 'pharaonic': (170, 134, 82), 'greek': (222, 226, 238), 'library': (232, 220, 184)}[theme]
    if theme == 'library':                      # falling books and loose pages
        if size == 's':
            d.polygon([(2, 4), (px - 3, 2), (px - 2, px - 6), (3, px - 3)], fill=base + (255,), outline=(150, 130, 90, 255))
            d.line([(5, 8), (px - 6, 7)], fill=(120, 100, 70, 255))
        else:
            c = rnd.choice([(142, 31, 42), (46, 94, 140), (58, 122, 74)])
            d.rectangle([2, px // 4, px - 3, px - px // 4], fill=c + (255,), outline=(20, 12, 8, 255), width=2)
            d.rectangle([2, px // 4, 6, px - px // 4], fill=tuple(int(v * .7) for v in c) + (255,))
            d.rectangle([px - 8, px // 4 + 3, px - 4, px - px // 4 - 3], fill=(232, 220, 184, 255))
        return img
    r = px / 2 - 2
    pts = [(px / 2 + math.cos(a) * r * rnd.uniform(.75, 1.05), px / 2 + math.sin(a) * r * rnd.uniform(.7, 1.0)) for a in np.linspace(0, math.tau, 8, endpoint=False)]
    d.polygon(pts, fill=base + (255,), outline=(14, 11, 16, 255))
    d.polygon([pts[0], pts[1], pts[2], (px / 2, px / 2)], fill=tuple(min(255, v + 36) for v in base) + (255,))
    d.polygon([pts[4], pts[5], pts[6], (px / 2, px / 2)], fill=tuple(int(v * .72) for v in base) + (255,))
    return img


def make_loophole(i):
    img = Image.new('RGBA', (S, S), (22, 12, 32, 255))
    d = ImageDraw.Draw(img, 'RGBA')
    y, x = np.mgrid[0:S, 0:S]
    for r in range(30, 1, -1):
        t = r / 30
        d.ellipse([32 - r, 32 - r, 32 + r, 32 + r], fill=(int(40 + 70 * (1 - t)), int(14 + 30 * (1 - t)), int(60 + 110 * (1 - t)), 255))
    for arm in range(3):
        pts = []
        for k in range(60):
            ang = i * (math.tau / 12) + arm * math.tau / 3 + k * 0.11
            rr = 2 + k * 0.5
            pts.append((32 + math.cos(ang) * rr, 32 + math.sin(ang) * rr))
        d.line(pts, fill=(213, 155, 246, 235), width=3)
        d.line(pts, fill=(255, 255, 255, 160), width=1)
    d.ellipse([27, 27, 37, 37], fill=(255, 255, 255, 255))
    d.ellipse([1, 1, 62, 62], outline=(142, 68, 173, 255), width=2)
    # transparent corners so the floor shows through the rounded rim
    mask = Image.new('L', (S, S), 0); ImageDraw.Draw(mask).ellipse([0, 0, S - 1, S - 1], fill=255)
    out = Image.new('RGBA', (S, S), (0, 0, 0, 0)); out.paste(img, (0, 0), mask)
    return out


def make_exit():
    img = Image.new('RGBA', (S, S), (30, 30, 24, 255))
    d = ImageDraw.Draw(img, 'RGBA')
    d.rectangle([0, 0, S, S], fill=(60, 52, 40, 255))
    for r in range(34, 0, -1):                  # daylight bloom
        t = r / 34
        d.ellipse([32 - r, 40 - r, 32 + r, 40 + r], fill=(255, int(240 - 60 * t), int(190 - 100 * t), int(255 * (1 - t) ** 0.6)))
    d.rectangle([12, 6, 52, 62], fill=(255, 248, 214, 255), outline=(138, 106, 48, 255), width=3)
    d.rectangle([18, 12, 46, 62], fill=(255, 255, 255, 255))
    d.polygon([(12, 6), (32, 0), (52, 6)], fill=(138, 106, 48, 255))
    for k in range(7):
        x = 16 + (k * 9) % 32
        d.ellipse([x, 20 + (k * 11) % 36, x + 2, 22 + (k * 11) % 36], fill=(255, 220, 120, 230))
    return img


def build(out):
    out = Path(out)
    count = 0
    for theme in THEME:
        folder = out / theme
        folder.mkdir(parents=True, exist_ok=True)
        items = {'wall': make_wall(theme), 'wall_decor': make_wall_decor(theme), 'wall_cracked': cracks(make_wall(theme, 3), 5 + stable(theme), glint=True),
                 'rubble': make_rubble(theme), 'well': make_well(theme), 'entrance': make_entrance(theme)}
        for v in range(4):
            items[f'floor_{v}'] = make_floor(theme, v)
        for sz in 'sml':
            items[f'debris_{sz}'] = make_debris(theme, sz)
        for name, im in items.items():
            im.save(folder / f'{name}.png', optimize=True); count += 1
    shared = out / 'shared'
    shared.mkdir(parents=True, exist_ok=True)
    for i in range(4):
        make_loophole(i).save(shared / f'loophole_{i}.png', optimize=True); count += 1
    make_exit().save(shared / 'exit.png', optimize=True); count += 1
    return count


if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    root = Path(__file__).resolve().parent.parent
    ap.add_argument('--out', default=str(root / 'client' / 'src' / 'assets' / 'tiles_hd'))
    a = ap.parse_args()
    n = build(a.out)
    print(f'tiles_hd: wrote {n} PNGs -> {a.out}')
