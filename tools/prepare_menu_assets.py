#!/usr/bin/env python3
"""
prepare_menu_assets.py - turns the raw main-menu art pack into the game-ready folder client/src/assets/game-menu/.

What it does (no pixel is redrawn, only alpha is repaired and sprites are enlarged):
  1. cuts the opaque dark rectangles out of props / plaques / cards / button plates (edge flood-fill, hard alpha),
  2. recolours the baked orange selection ring of the Upper Gallery card / Medium plaque to bronze, so selection is pure CSS,
  3. re-cuts the explorer from the original sprite sheet (the pack cut-out had holes in the legs),
  4. slices composite skins (seed, demo toggle, icons) into single widgets,
  5. enlarges every sprite 4x with nearest-neighbour; the browser then scales it DOWN, which keeps pixel art crisp at any size,
  6. slices the Anubis praetorian sheet into 256x256 frames + manifest.

Usage:  python3 tools/prepare_menu_assets.py --pack tools/menu_source/pack [--anubis tools/menu_source/anubis-sheet.png]
"""
import argparse, json, shutil
from pathlib import Path
import numpy as np
from PIL import Image
from scipy import ndimage

ROOT = Path(__file__).resolve().parents[1]
UP = 4


def load(p): return Image.open(p).convert('RGBA')


def cut_background(im, tol=34, max_lum=95, fringe=1):
    a = np.array(im); rgb = a[:, :, :3].astype(int); alpha = a[:, :, 3]
    border = np.concatenate([rgb[0], rgb[-1], rgb[:, 0], rgb[:, -1]])
    bgc = np.median(border, axis=0)
    dist = np.abs(rgb - bgc).sum(axis=2); lum = rgb.mean(axis=2)
    cand = ((dist <= tol) & (lum <= max_lum)) | (alpha == 0)
    lab, _ = ndimage.label(cand)
    edge = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    bg = np.isin(lab, list(edge))
    a[bg, 3] = 0
    if fringe:
        ring = ndimage.binary_dilation(bg, iterations=fringe) & ~bg & (dist <= tol * 2) & (lum <= max_lum + 15)
        a[ring, 3] = 0
    return Image.fromarray(a)


def bronze_ring(im, solid=8, fade=5):
    """Recolours the baked orange selection ring/glow (outer ~8 px) to the bronze of the other frames, so the
    selected look can be applied to every card with CSS instead of being baked into two of them."""
    a = np.array(im).astype(float); opaque = a[:, :, 3] > 0
    d = ndimage.distance_transform_edt(np.pad(opaque, 1))[1:-1, 1:-1]   # pad: the image border counts as an edge too
    w = np.clip(1 - (d - solid) / fade, 0, 1)[:, :, None] * opaque[:, :, None]
    lum = (0.3 * a[:, :, 0] + 0.59 * a[:, :, 1] + 0.11 * a[:, :, 2])[:, :, None]
    bronze = lum * np.array([1.0, 0.74, 0.5]) * 0.62
    a[:, :, :3] = a[:, :, :3] * (1 - w) + bronze * w
    return Image.fromarray(a.clip(0, 255).astype(np.uint8))


def up(im, k=UP): return im.resize((im.width * k, im.height * k), Image.NEAREST)


def save(im, dst):
    dst.parent.mkdir(parents=True, exist_ok=True); im.save(dst, optimize=True)


def crop(im, box): return im.crop(box)


def complete_logo(im, gem_l=113, gem_r=2275, y0=50, y1=420, extra=64):
    """The pack's logo is cropped through its right ankh. The ankh is symmetric, so rebuild the missing half
    by mirroring the left half of the left ankh (no new pixels are drawn)."""
    canvas = Image.new('RGBA', (im.width + extra, im.height), (0, 0, 0, 0)); canvas.paste(im, (0, 0))
    half = im.crop((gem_l - 100, y0, gem_l, y1)).transpose(Image.FLIP_LEFT_RIGHT)
    canvas.paste(Image.new('RGBA', (extra + im.width - gem_r, y1 - y0), (0, 0, 0, 0)), (gem_r, y0))
    canvas.alpha_composite(half, (gem_r, y0))
    return canvas


def recut_explorer(sheet_path):
    sheet = Image.open(sheet_path).convert('RGB').crop((30, 0, 160, 215))
    a = np.array(sheet).astype(int); bgc = np.median(np.concatenate([a[0], a[-1], a[:, 0], a[:, -1]]), axis=0)
    cand = np.abs(a - bgc).sum(axis=2) <= 12
    lab, _ = ndimage.label(cand)
    edge = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    bg = np.isin(lab, list(edge))
    out = np.dstack([a.astype(np.uint8), np.where(bg, 0, 255).astype(np.uint8)])
    im = Image.fromarray(out); return im.crop(im.getbbox())


def slice_anubis(src, out, cell=256):
    sheet = load(src); a = np.array(sheet); a[a[:, :, 3] < 24] = 0; sheet = Image.fromarray(a)
    names = ['idle', 'walk', 'attack', 'hurt']; frames = {}
    for r, n in enumerate(names):
        frames[n] = []
        for c in range(6):
            f = sheet.crop((c * cell, r * cell, (c + 1) * cell, (r + 1) * cell)); f = f.crop((0, 0, cell, cell))
            fn = f'{n}_{c}.png'; save(f, out / 'frames' / fn); frames[n].append(f'frames/{fn}')
    fps = {'idle': 6, 'walk': 10, 'attack': 12, 'hurt': 8}
    manifest = {'id': 'anubis-praetorian', 'frameSize': [cell, cell], 'anchor': 'bottom-center', 'facing': 'right',
                'animations': {n: {'frames': frames[n], 'fps': fps[n], 'loop': n in ('idle', 'walk')} for n in names}}
    (out / 'anubis.json').write_text(json.dumps(manifest, indent=2))
    save(sheet, out / 'anubis-sheet.png')


def main():
    ap = argparse.ArgumentParser(); ap.add_argument('--pack', required=True); ap.add_argument('--anubis')
    ap.add_argument('--out', default=str(ROOT / 'client/src/assets/game-menu')); a = ap.parse_args()
    pack, out = Path(a.pack), Path(a.out)
    if out.exists(): shutil.rmtree(out)
    shutil.copy2(pack / 'backgrounds/main-menu-catacomb-background.png', out.parent / '__tmp_bg.png') if False else None
    save(load(pack / 'backgrounds/main-menu-catacomb-background.png'), out / 'backgrounds/main-menu-catacomb-background.png')

    for sub in ('props', 'difficulty', 'stages'):
        for f in sorted((pack / sub).glob('*.png')):
            im = cut_background(load(f))
            if f.stem in ('upper-gallery-card', 'medium-bronze-hounds'): im = bronze_ring(im)
            save(up(im), out / sub / f.name)
    for f in ('primary-descend-cta', 'story-replay-cta', 'back-button-plate', 'start-game-button-plate'):
        save(up(cut_background(load(pack / f'controls/{f}.png'))), out / f'controls/{f}.png')
    for sub, names in (('branding', ['labyrinth-title-logo']), ('frames', ['ornate-empty-panel-frame', 'gold-ankh-divider'])):
        for n in names:
            im = load(pack / f'{sub}/{n}.png')
            if n == 'labyrinth-title-logo': save(complete_logo(up(im)), out / f'{sub}/{n}.png'); continue
            save(up(im), out / f'{sub}/{n}.png')

    # composite skins -> single widgets
    seed = cut_background(load(pack / 'controls/seed-input-widget-skin.png'))
    save(up(crop(seed, (3, 1, 46, 47))), out / 'controls/dice-large.png')
    save(up(crop(seed, (308, 44, 343, 84))), out / 'controls/dice-button.png')
    demo = load(pack / 'controls/demo-toggle-widget-skin.png')
    save(up(crop(demo, (1, 2, 56, 59))), out / 'controls/clapperboard.png')
    save(up(crop(demo, (223, 15, 295, 56))), out / 'controls/toggle-pill.png')
    icons = load(pack / 'icons/settings-help-info-exit-icons.png')
    for n, box in zip(('settings', 'help', 'info', 'exit'), ((1, 1, 58, 59), (65, 1, 121, 57), (130, 1, 184, 57), (192, 1, 241, 57))):
        save(up(crop(icons, box)), out / f'icons/{n}.png')
    crest = load(pack / 'props/winged-gold-crest.png'); crest = cut_background(crest)
    save(up(crop(crest, (2, 26, 99, 85))), out / 'props/winged-scarab-crest.png')

    # explorer: re-cut from the original sheet (pack cut-out lost the dark trousers)
    sheet = pack / 'characters/explorer-original-full-sprite-sheet.webp'
    save(up(recut_explorer(sheet), 2), out / 'characters/explorer-idle-front.png')
    if a.anubis: slice_anubis(a.anubis, out / 'anubis')
    print('game-menu assets ->', out)


if __name__ == '__main__':
    main()
