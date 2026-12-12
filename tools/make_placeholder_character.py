#!/usr/bin/env python3
"""
make_placeholder_character.py - draws the stand-in explorer "smasher" so the character system works out of the box.

  python3 tools/make_placeholder_character.py [--out client/src/assets/characters]

This is a PLACEHOLDER. Real characters come from the teammates' sprite sheets via tools/slice_character_sheets.py
(art lane, WP-5). Replace the folder contents, keep the manifest shape, and the game does not care.

Per character: <out>/<id>/character.json + <out>/<id>/frames/<animation>_<n>.png (transparent, 64x96, anchor bottom-centre).
Writes <out>/characters.json (the roster read by the select screen) and <out>/_TEMPLATE/README.md.
Side-view animations (strike, dash, parry, ...) are drawn facing RIGHT; the client mirrors them when the hero faces LEFT.
"""
import argparse
import json
import math
from pathlib import Path

from PIL import Image, ImageDraw

W, H, SS = 64, 96, 4            # frame size and supersampling factor
SKIN, SKIN_D = (230, 186, 140), (196, 150, 108)
HAT, HAT_D, BAND = (142, 92, 44), (104, 66, 30), (212, 175, 55)
TUNIC, TUNIC_D = (46, 130, 190), (31, 95, 140)
PANTS, BOOT, OUT = (74, 58, 42), (42, 31, 24), (18, 14, 20)
FLAME = [(255, 243, 176), (255, 184, 48), (255, 106, 31)]
METAL, WOOD = (184, 188, 200), (122, 82, 48)


def canvas():
    return Image.new('RGBA', (W * SS, H * SS), (0, 0, 0, 0))


def P(v):
    return [c * SS for c in v] if isinstance(v, (list, tuple)) else v * SS


def ell(d, cx, cy, rx, ry, fill, outline=OUT, w=1.2):
    d.ellipse(P([cx - rx, cy - ry, cx + rx, cy + ry]), fill=fill + (255,), outline=outline + (255,), width=int(w * SS))


def poly(d, pts, fill, outline=OUT, w=1.2):
    d.polygon([(x * SS, y * SS) for x, y in pts], fill=fill + (255,), outline=outline + (255,), width=int(w * SS))


def limb(d, x0, y0, x1, y1, w, fill):
    d.line([(x0 * SS, y0 * SS), (x1 * SS, y1 * SS)], fill=OUT + (255,), width=int((w + 2) * SS))
    d.line([(x0 * SS, y0 * SS), (x1 * SS, y1 * SS)], fill=fill + (255,), width=int(w * SS))


def lantern(d, x, y, glows):
    glows.append((x, y + 1, 11, 70))                    # translucent glow, composited after the figure is drawn
    limb(d, x, y - 7, x, y - 3, 1, METAL)
    poly(d, [(x - 3, y - 3), (x + 3, y - 3), (x + 3, y + 4), (x - 3, y + 4)], (120, 90, 40))
    poly(d, [(x - 2, y - 2), (x + 2, y - 2), (x + 2, y + 3), (x - 2, y + 3)], FLAME[1], outline=FLAME[2], w=0.6)
    poly(d, [(x - 1, y - 1), (x + 1, y - 1), (x + 1, y + 2), (x - 1, y + 2)], FLAME[0], outline=FLAME[0], w=0.2)


def radial(im, cx, cy, r, color, alpha):
    """Soft translucent radial glow, composited onto im (returns a new image)."""
    layer = Image.new('RGBA', im.size, (0, 0, 0, 0))
    ld = ImageDraw.Draw(layer)
    steps = 10
    for i in range(steps, 0, -1):
        rr = r * i / steps
        a = int(alpha * (1 - i / (steps + 1)) ** 1.4)
        ld.ellipse([(cx - rr) * SS, (cy - rr) * SS, (cx + rr) * SS, (cy + rr) * SS], fill=color + (max(1, a),))
    return Image.alpha_composite(im, layer)


def pickaxe(d, x, y, ang, length=22):
    ex, ey = x + math.cos(ang) * length, y + math.sin(ang) * length
    limb(d, x, y, ex, ey, 2, WOOD)
    nx, ny = -math.sin(ang), math.cos(ang)
    hx, hy = x + math.cos(ang) * (length - 2), y + math.sin(ang) * (length - 2)
    poly(d, [(hx + nx * 9, hy + ny * 9), (hx + math.cos(ang) * 4, hy + math.sin(ang) * 4), (hx - nx * 9, hy - ny * 9), (hx, hy)], METAL)


def head(d, view, cx, cy, tilt=0):
    if view == 'up':
        ell(d, cx, cy, 10, 10, HAT)
        ell(d, cx, cy - 2, 14, 5, HAT_D)
        return
    ell(d, cx, cy, 9.5, 10, SKIN)
    if view == 'down':
        for ex in (-3.5, 3.5):
            ell(d, cx + ex, cy + 1, 1.3, 1.8, OUT, outline=OUT, w=0)
        d.arc(P([cx - 3, cy + 3, cx + 3, cy + 7]), 20, 160, fill=OUT + (255,), width=int(SS * 0.9))
    else:                                                   # side, facing right
        ell(d, cx + 4, cy + 1, 1.3, 1.8, OUT, outline=OUT, w=0)
        ell(d, cx + 9, cy + 3, 1.8, 1.5, SKIN_D)
    ell(d, cx, cy - 5, 15, 5.5, HAT)
    poly(d, [(cx - 8, cy - 6), (cx - 6, cy - 16), (cx + 6, cy - 16), (cx + 8, cy - 6)], HAT)
    d.rectangle(P([cx - 8, cy - 9, cx + 8, cy - 7]), fill=BAND + (255,))


def figure(view='down', frame=0, mode='walk', t=0.0):
    """Draw one frame. mode controls the pose; frame is 0..3 inside the animation."""
    cx, base = 32, 90
    swing = [(-1, 1), (0, 0), (1, -1), (0, 0)][frame % 4] if mode == 'walk' else (0, 0)
    bob = [0, -1.5, 0, -1.5][frame % 4] if mode == 'walk' else 0
    lean = 0.0
    arm_l, arm_r = (cx - 11, 54), (cx + 11, 54)
    aura, tint, weapon, hold_lantern = None, None, None, True

    if mode == 'parry':                              # ready, shield up, golden flash, recover
        arm_r = (cx + 8, [46, 36, 32, 42][frame])
        aura = [0.0, 0.45, 1.0, 0.35][frame]
    elif mode == 'strike':                           # wind-up, overhead swing, impact, recover
        weapon = (cx + 10, 52, [-2.4, -1.2, 0.5, -0.2][frame])
        hold_lantern = False
        lean = [-3, 0, 4, 1][frame]
        aura = 0.5 if frame == 2 else None
    elif mode == 'dash':                             # anticipation, smear, smear, landing
        lean = [-4, 7, 9, -2][frame]
    elif mode == 'focus':                            # gather, swirl, burst, settle
        arm_l, arm_r = (cx - 12, 46 - frame), (cx + 12, 46 - frame)
        aura = [0.3, 0.6, 1.0, 0.4][frame]
    elif mode == 'hurt':                             # hit, knockback, kneel, get up
        lean = [-5, -9, -6, -2][frame]
        tint = [0.55, 0.35, 0.2, 0.1][frame]
    elif mode == 'blessing':                         # raise lantern, aura, burst, hold
        arm_r = (cx + 8, [46, 38, 30, 32][frame])
        aura = [0.4, 0.7, 1.0, 0.8][frame]

    im = canvas()
    if aura:                                         # golden aura sits BEHIND the figure
        im = radial(im, cx + lean, 58, 24 * aura + 6, (255, 214, 90), 120)
    d = ImageDraw.Draw(im)
    glows = []

    # legs
    ly = 70 + bob
    if view == 'side':
        limb(d, cx - 2 + swing[0] * 6, ly, cx - 3 + swing[0] * 7, base - 4, 5, PANTS)
        limb(d, cx + 2 + swing[1] * 6, ly, cx + 3 + swing[1] * 7, base - 4, 5, PANTS)
        ell(d, cx - 1 + swing[0] * 7, base - 1, 5, 3, BOOT); ell(d, cx + 5 + swing[1] * 7, base - 1, 5, 3, BOOT)
    else:
        limb(d, cx - 5, ly, cx - 5 + swing[0] * 2, base - 4 + (swing[0] * -2), 6, PANTS)
        limb(d, cx + 5, ly, cx + 5 + swing[1] * 2, base - 4 + (swing[1] * -2), 6, PANTS)
        ell(d, cx - 5 + swing[0] * 2, base - 1 + (swing[0] * -2), 5, 3, BOOT); ell(d, cx + 5 + swing[1] * 2, base - 1 + (swing[1] * -2), 5, 3, BOOT)

    ox = lean
    ty = 40 + bob
    poly(d, [(cx - 11 + ox, ty), (cx + 11 + ox, ty), (cx + 9 + ox * 0.6, 72), (cx - 9 + ox * 0.6, 72)], TUNIC if view != 'up' else TUNIC_D)
    d.rectangle(P([cx - 9 + ox * 0.7, 63, cx + 9 + ox * 0.7, 66]), fill=BAND + (255,), outline=OUT + (255,), width=SS)
    if view == 'side':
        limb(d, cx + ox, 46 + bob, cx + 8 + ox + (swing[0] * 4), 62 + bob, 5, TUNIC_D)
        ell(d, cx + 8 + ox + swing[0] * 4, 63 + bob, 3, 3, SKIN)
    else:
        limb(d, cx - 10 + ox, 46 + bob, arm_l[0] + ox * 0.5, arm_l[1] + 6 + bob, 5, TUNIC_D)
        ell(d, arm_l[0] + ox * 0.5, arm_l[1] + 7 + bob, 3, 3, SKIN)
    head(d, view, cx + ox, 26 + bob)
    if weapon:
        pickaxe(d, weapon[0] + ox, weapon[1], weapon[2])
        limb(d, cx + 10 + ox, 46, weapon[0] + ox, weapon[1], 5, TUNIC)
        ell(d, weapon[0] + ox, weapon[1], 3, 3, SKIN)
    else:
        rx, ry = arm_r
        limb(d, cx + 10 + ox, 46 + bob, rx + ox, ry + bob, 5, TUNIC)
        ell(d, rx + ox, ry + 1 + bob, 3, 3, SKIN)
        if hold_lantern and view != 'up':
            lantern(d, rx + ox + 2, ry + 10 + bob, glows)

    for gx, gy, gr, ga in glows:
        im = radial(im, gx, gy, gr, (255, 190, 80), ga)
    if mode == 'dash':                               # speed lines behind the hero
        sm = ImageDraw.Draw(im)
        for k, yy in enumerate((44, 52, 60, 68)):
            sm.line([((2 + k * 2) * SS, yy * SS), ((18 + ox) * SS, yy * SS)], fill=(255, 255, 255, 150 - k * 25), width=int(1.6 * SS))
    if tint:
        px = im.load()
        for y in range(im.height):
            for x in range(im.width):
                pr = px[x, y]
                if pr[3]:
                    px[x, y] = (int(pr[0] + (255 - pr[0]) * tint), int(pr[1] + (255 - pr[1]) * tint * 0.6), int(pr[2] + (255 - pr[2]) * tint * 0.6), pr[3])
    return im.resize((W, H), Image.LANCZOS)


def mirror(im):
    return im.transpose(Image.FLIP_LEFT_RIGHT)


def build(out):
    out = Path(out)
    cid = 'smasher'
    folder = out / cid
    frames_dir = folder / 'frames'
    frames_dir.mkdir(parents=True, exist_ok=True)
    anims = {}

    def save(name, imgs, fps, loop):
        names = []
        for i, im in enumerate(imgs):
            fn = f'{name}_{i}.png'
            im.save(frames_dir / fn, optimize=True)
            names.append(f'frames/{fn}')
        anims[name] = {'frames': names, 'fps': fps, 'loop': loop}

    walk = {v: [figure(v, f, 'walk') for f in range(4)] for v in ('down', 'up', 'side')}
    save('walk_down', walk['down'], 11, True)
    save('walk_up', walk['up'], 11, True)
    save('walk_right', walk['side'], 11, True)
    save('walk_left', [mirror(i) for i in walk['side']], 11, True)
    for d in ('down', 'up', 'left', 'right'):
        first = anims[f'walk_{d}']['frames'][0]
        anims[f'idle_{d}'] = {'frames': [first], 'fps': 0, 'loop': True}
    save('parry', [figure('side', f, 'parry') for f in range(4)], 14, False)
    save('strike', [figure('side', f, 'strike') for f in range(4)], 17, False)
    save('dash', [figure('side', f, 'dash') for f in range(4)], 25, False)
    save('focus', [figure('down', f, 'focus') for f in range(4)], 6, False)
    save('hurt', [figure('side', f, 'hurt') for f in range(4)], 10, False)
    save('blessing', [figure('down', f, 'blessing') for f in range(4)], 8, False)

    manifest = {
        'id': cid, 'name': 'Smasher (placeholder)', 'author': 'WP-4 placeholder art',
        'frameSize': [W, H], 'anchor': 'bottom-center', 'displayHeightTiles': 1.45,
        'animations': anims,
        # a missing animation falls back along this chain; "fire" is deliberately absent to prove the fallback works
        'fallbacks': {'fire': 'strike', 'death': 'hurt', 'idle_left': 'walk_left', 'idle_right': 'walk_right',
                      'idle_up': 'walk_up', 'idle_down': 'walk_down'},
    }
    (folder / 'character.json').write_text(json.dumps(manifest, indent=2) + '\n', encoding='utf-8')
    (out / 'characters.json').write_text(json.dumps({'roster': [{'id': cid, 'path': cid}]}, indent=2) + '\n', encoding='utf-8')

    tpl = out / '_TEMPLATE'
    tpl.mkdir(exist_ok=True)
    (tpl / 'README.md').write_text(TEMPLATE_README, encoding='utf-8')
    return len(anims)


TEMPLATE_README = """# Adding a character (no code change)

1. Copy this folder to `assets/characters/<your-id>/` (the id is lowercase, no spaces).
2. Put one transparent PNG per frame in `frames/`, named `<animation>_<n>.png` (n starts at 0).
3. Write `character.json` next to `frames/` (copy `../smasher/character.json` and edit it).
4. Add ONE line to `assets/characters/characters.json`:  `{ "id": "<your-id>", "path": "<your-id>" }`
5. Reload. The character-select screen shows it.

Required animations: `walk_down`, `walk_left`, `walk_right`, `walk_up` (4 frames each),
`parry`, `strike`, `dash`, `focus`, `hurt`, `blessing` (4 frames each).
Optional: `fire` (Rift Gun), `death`, `idle_<dir>`.

A missing animation falls back along `fallbacks` (for example `fire` -> `strike`), and a missing
`walk_left` is mirrored from `walk_right` (and the other way round), so a half-finished character is playable.

Side-view animations (`strike`, `dash`, `parry`, `hurt`) are drawn facing RIGHT; the client mirrors them when the hero faces LEFT.
Rendering is smooth-scaled (NOT pixelated). Frame size is free; keep every frame of one character the same size.
Anchor is bottom-centre: the feet of the character sit on the bottom edge of the tile.
Optional manifest field `lantern: [fx, fy]` (fractions of the frame) draws the animated `lantern_flame` sprite there.
"""

if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    root = Path(__file__).resolve().parent.parent
    ap.add_argument('--out', default=str(root / 'client' / 'src' / 'assets' / 'characters'))
    a = ap.parse_args()
    n = build(a.out)
    print(f'characters: smasher with {n} animations -> {a.out}')
