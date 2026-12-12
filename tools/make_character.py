#!/usr/bin/env python3
"""Import a generated character sheet as its own selectable character.

  python tools/make_character.py <id> "<Display Name>" sheet.png [--cell 184x208] [--cols 4]

Sheet: 4 columns x 10 rows, rows in this order (see docs/art-specs/01_characters.md):
  walk_down, walk_left, walk_right, walk_up, parry, strike, dash, focus, hurt, blessing
Result: client/src/assets/characters/<id>/{character.json,frames/*.png} and a roster entry.
"""
import argparse, json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from sheetlib import key_background, cells, fit
from PIL import Image

ROWS = ['walk_down', 'walk_left', 'walk_right', 'walk_up', 'parry', 'strike', 'dash', 'focus', 'hurt', 'blessing']
ap = argparse.ArgumentParser(); ap.add_argument('id'); ap.add_argument('name'); ap.add_argument('sheet')
ap.add_argument('--cell', default='184x208'); ap.add_argument('--cols', type=int, default=4)
ap.add_argument('--display-height', type=float, default=1.8, help='sprite height in tiles (full frame incl. padding)')
ap.add_argument('--tol', type=int, default=30); ap.add_argument('--nearest', action='store_true')
a = ap.parse_args()
cw, ch = map(int, a.cell.lower().split('x'))
root = os.path.join(os.path.dirname(__file__), '..', 'client', 'src', 'assets', 'characters')
dst = os.path.join(root, a.id); os.makedirs(os.path.join(dst, 'frames'), exist_ok=True)
img = key_background(Image.open(a.sheet), a.tol)
for r, c, cell in cells(img, a.cols, len(ROWS)):
    fit(cell, (cw, ch), a.nearest).save(os.path.join(dst, 'frames', f'{ROWS[r]}_{c}.png'))
m = json.load(open(os.path.join(os.path.dirname(__file__), 'character_template.json')))
m.update(id=a.id, name=a.name, author='user', frameSize=[cw, ch], displayHeightTiles=a.display_height)
json.dump(m, open(os.path.join(dst, 'character.json'), 'w'), indent=2)
rp = os.path.join(root, 'characters.json'); ro = json.load(open(rp))
if not any(e['id'] == a.id for e in ro['roster']): ro['roster'].append({'id': a.id, 'path': f'{a.id}/character.json'})
json.dump(ro, open(rp, 'w'), indent=2)
print(f'ok: {len(ROWS) * a.cols} frames -> {dst}; roster = {[e["id"] for e in ro["roster"]]}')
