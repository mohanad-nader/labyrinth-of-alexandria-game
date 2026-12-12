#!/usr/bin/env python3
"""Slice a row-per-asset sheet into individual PNGs (tiles, props, ...).

  python tools/slice_sheet.py sheet.png --cols 13 --out client/src/assets/tiles_hd/greek \
      --rows wall,wall_decor,... (ONE row of names = one image row; use ';' between sheet rows)
Names are applied left->right, top->bottom. Use '_' to skip a cell. Cells are resized to --cell if given.
"""
import argparse, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from sheetlib import key_background, cells, fit
from PIL import Image
ap = argparse.ArgumentParser(); ap.add_argument('sheet'); ap.add_argument('--cols', type=int, required=True)
ap.add_argument('--names', required=True, help='comma list (row-major); ; also accepted as separator')
ap.add_argument('--out', required=True); ap.add_argument('--cell'); ap.add_argument('--nearest', action='store_true')
ap.add_argument('--key', action='store_true', help='remove flat opaque background')
a = ap.parse_args()
names = [n.strip() for n in a.names.replace(';', ',').split(',')]
img = Image.open(a.sheet).convert('RGBA')
if a.key: img = key_background(img)
rows = -(-len(names) // a.cols); os.makedirs(a.out, exist_ok=True)
size = tuple(map(int, a.cell.lower().split('x'))) if a.cell else None
for i, (r, c, cell) in enumerate(cells(img, a.cols, rows)):
    if i < len(names) and names[i] != '_':
        fit(cell, size, a.nearest).save(os.path.join(a.out, names[i] + '.png') if size else os.path.join(a.out, names[i] + '.png'))
print('ok', len([n for n in names if n != '_']), 'files ->', a.out)
