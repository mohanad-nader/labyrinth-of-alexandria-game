# Art specs — index

Generate in this order of priority. Every spec lists: **file name · pixel size per cell · columns × rows · row order**.
Rows inside a sheet are separated by `=======`. All sheets: **PNG, RGBA, transparent background** (an opaque flat-colour
background is also accepted by the importers, which key it out — but a transparent one is safer).

| # | File | What | Status |
|---|------|------|--------|
| 01 | `01_characters.md` | Playable characters (one sheet each, each its own folder) | smasher imported from your sheet; add more |
| 02 | `02_tiles_hd.md` | Themed 64×64 tiles (4 themes + shared) | **real PNGs needed** — only a 662×344 preview was uploaded |
| 03 | `03_atlas_entities_fx.md` | Enemies, items, props, fx, HUD icons | **still 16 px placeholders — needs HD** |

Workflow: generate sheet → `python tools/make_character.py ...` / `python tools/slice_sheet.py ...` →
`python tools/validate_assets.py` (must print `0 failed`) → `cd client && npm start`.
Keep the **same art direction** as your hero sheet: chunky dark outline, warm lantern light, 3/4 top-down view, light from upper-left.
