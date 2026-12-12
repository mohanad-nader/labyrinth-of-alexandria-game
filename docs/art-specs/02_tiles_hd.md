# 02 — HD tiles (`client/src/assets/tiles_hd/<theme>/…`)

Only a 662 × 344 *preview* of your tiles was uploaded, which cannot be sliced back to 64 px art — please send the real
PNGs (or a sheet in the layout below). Current files are the Part D placeholders, 64 × 64.

## Per-theme sheet (one sheet per theme, slice with tools/slice_sheet.py)
- **Cell 64 × 64 px · 13 columns × 1 row · Sheet: 832 × 64 px**
- Columns left → right: `wall, wall_decor, wall_cracked, floor_0, floor_1, floor_2, floor_3, rubble, entrance, well, _, _, _`
  (the last three cells are unused — leave empty)
- Opaque, seamless on all 4 edges (walls/floors tile against each other). Light from upper-left.
- Debris is NOT in the sheet; generate 3 loose files per theme (transparent): `debris_l.png` **52×52**, `debris_m.png` **34×34**, `debris_s.png` **20×20**

    python tools/slice_sheet.py greek_sheet.png --cols 13 --cell 64x64 --out client/src/assets/tiles_hd/greek \
      --names wall,wall_decor,wall_cracked,floor_0,floor_1,floor_2,floor_3,rubble,entrance,well,_,_,_

## Themes (4) — each needs the sheet above
======= `catacomb` — cold grey-blue stone, moss, skull niche as `wall_decor`
======= `pharaonic` — sandstone blocks, eye-of-Horus/ankh frieze as `wall_decor`, golden-rimmed well
======= `greek` — white marble, column as `wall_decor`, blue-bordered floor tiles, meander-pattern floor_3
======= `library` — bookshelves (`wall`, `wall_decor` with globe), dark wood floor, red carpet strip as floor_3

## Shared (theme-independent) — loose transparent files in `tiles_hd/shared/`
======= `exit.png` — 64×64, stairs/sunlit doorway, 1 frame
======= `loophole_0.png … loophole_3.png` — 64×64 each, 4-frame purple swirl (animated 8 fps). Sheet form: 4 cols × 1 row = 256 × 64

## Tile notes
- `wall_cracked`: same wall with a visible crack (breakable by the pickaxe) · `rubble`: floor + broken-wall pile (after smashing)
- `entrance`: ladder/stairs-up on a floor tile · `well`: round well on floor (healing/ankh well)
