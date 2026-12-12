# 03 — Enemies, items, props, fx, HUD  (`client/src/assets/sprites/labyrinth_atlas.png` + `atlas.json`)

This is the **only art that is still low-res** (16 px cells, procedural placeholders). Rows 0-12 (tiles, hero) and
35-43 (themed walls/floors) of the old atlas are replaced by `tiles_hd/` and `characters/`, so they are **not needed**.

## Sheet format (HD version)
- **Cell: 64 × 64 px** · **Columns: 4** (frames 0..3; unused cells empty) · **Rows: 22** → **Sheet 256 × 1408 px**
- Row order below is final. After generating set `atlas.json` to: `"tile": 64, "sheetWidth": 256, "sheetHeight": 1408`
  and renumber rows 13..34 → 0..21 (the client already reads `tile` and `sheetWidth` from atlas.json, so no code change is needed)
- Transparent background, content centred, entity feet at bottom-centre of the cell. Big fx (slash, rift_impact) may fill the whole cell.
- "frames" = how many of the 4 columns are used; fps/loop are what the game plays.

## Enemies
======= ROW 1 — `guardian` · 2 frames · 2 fps · loop — stone/bronze guardian patrol, idle sway
======= ROW 2 — `guardian_stunned` · 2 frames · 4 fps · loop — same guardian, dizzy stars, slumped
======= ROW 3 — `shade` · 2 frames · 3 fps · loop — translucent wandering shade, hovering
## Items
======= ROW 4 — `gem` · 4 frames · 6 fps · loop — gem with sparkle cycle
======= ROW 5 — `pickaxe` · 2 frames · 3 fps · loop — pickup, gentle glint
======= ROW 6 — `ankh` · 4 frames · 6 fps · loop — golden ankh pickup, pulsing glow
## Props / light
======= ROW 7 — `torch` · 4 frames · 8 fps · loop — wall torch flame flicker
======= ROW 8 — `brazier` · 4 frames · 8 fps · loop — standing brazier flame
======= ROW 9 — `lantern_flame` · 3 frames · 8 fps · loop — small flame/halo drawn on the hero's lantern
## Combat fx
======= ROW 10 — `slash` · 3 frames · 24 fps · once — pickaxe arc: start, full, fade
======= ROW 11 — `parry_ring` · 3 frames · 16 fps · once — gold ring expanding
======= ROW 12 — `dash_trail` · 1 frame · once — speed streak, faces right (code rotates it)
======= ROW 13 — `dust_puff` · 4 frames · 12 fps · once — dust cloud growing then fading
======= ROW 14 — `rock` · 3 frames · static (3 random variants) — falling rock debris chunks
======= ROW 15 — `telegraph` · 2 frames · 4 fps · loop — red warning marker on the tile an enemy will hit
======= ROW 16 — `spark` · 3 frames · 10 fps · once — impact spark
======= ROW 17 — `soul_orb` · 2 frames · static — collectible soul orb (frame 0 normal, 1 bright)
## HUD
======= ROW 18 — `heart` · 2 frames · static — frame 0 full heart, frame 1 empty heart
## Rift gun
======= ROW 19 — `rift_gun` · 4 frames · 6 fps · loop — pickup/inventory weapon, charged glow
======= ROW 20 — `rift_gun_empty` · 1 frame · static — same gun, dark/discharged
======= ROW 21 — `rift_bolt` · 4 frames · 12 fps · loop — projectile, faces right (code rotates it)
======= ROW 22 — `rift_impact` · 3 frames · 16 fps · once — bolt hit burst
