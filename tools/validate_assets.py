#!/usr/bin/env python3
"""Validate generated art against docs/art-specs BEFORE using it.  python tools/validate_assets.py"""
import json, os, sys
from PIL import Image
R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'client', 'src', 'assets')
ok = fail = 0
def check(cond, msg):
    global ok, fail
    if cond: ok += 1
    else: fail += 1; print('FAIL', msg)
def png(p, size=None, alpha=True):
    if not os.path.exists(p): check(False, f'missing {os.path.relpath(p, R)}'); return None
    im = Image.open(p); check(im.size == tuple(size) if size else True, f'{os.path.relpath(p, R)} is {im.size}, expected {size}')
    if alpha: check('A' in im.mode, f'{os.path.relpath(p, R)} has no alpha channel ({im.mode})')
    return im
# ---- tiles
FILES = ['wall', 'wall_cracked', 'wall_decor', 'floor_0', 'floor_1', 'floor_2', 'floor_3', 'rubble', 'entrance', 'well']
DEBRIS = {'debris_l': 52, 'debris_m': 34, 'debris_s': 20}
for t in ['catacomb', 'pharaonic', 'greek', 'library']:
    for f in FILES: png(f'{R}/tiles_hd/{t}/{f}.png', (64, 64), alpha=False)
    for f, n in DEBRIS.items(): png(f'{R}/tiles_hd/{t}/{f}.png', (n, n))
for f in ['exit', 'loophole_0', 'loophole_1', 'loophole_2', 'loophole_3']: png(f'{R}/tiles_hd/shared/{f}.png', (64, 64))
# ---- characters
ro = json.load(open(f'{R}/characters/characters.json')); check(ro['default'] in [e['id'] for e in ro['roster']], 'roster default is not in roster')
for e in ro['roster']:
    d = f"{R}/characters/{e['path'].replace('/character.json', '')}"; m = json.load(open(d + '/character.json'))
    for an, spec in m['animations'].items():
        for f in spec['frames']:
            im = png(f'{d}/{f}', m['frameSize'])
            if im is not None and 'A' in im.mode:
                bb = im.getchannel('A').getbbox(); check(bb is not None, f'{e["id"]}/{f} is fully transparent')
    check(len({f for s in m['animations'].values() for f in s['frames']}) >= 40, f'{e["id"]}: expected >= 40 distinct frames')
# ---- atlas (props / enemies / fx / ui)
at = json.load(open(f'{R}/sprites/atlas.json')); im = png(f'{R}/sprites/labyrinth_atlas.png', (at['sheetWidth'], at['sheetHeight']))
check(at['sheetWidth'] % at['tile'] == 0 and at['sheetHeight'] % at['tile'] == 0, 'sheet size is not a multiple of tile')
for n, s in at['anims'].items():
    check(s['frames'] <= at['sheetWidth'] // at['tile'], f'{n}: frames exceed sheet columns'); check((s['row'] + 1) * at['tile'] <= at['sheetHeight'], f'{n}: row outside sheet')
print(f'\n{ok} checks passed, {fail} failed'); sys.exit(1 if fail else 0)
