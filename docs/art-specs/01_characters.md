# 01 — Characters (one sheet per character, each its own folder)

Each character lives in `client/src/assets/characters/<id>/` (`character.json` + `frames/`) and is listed in
`characters/characters.json`, so the player can pick between them. Import a sheet with:

    python tools/make_character.py <id> "<Display Name>" my_sheet.png          # default cell 184x208

## Sheet format
- **Cell size: 184 × 208 px** (width × height) — one frame per cell, no gaps, no margins
- **Columns: 4** (frame 0..3, left → right)  ·  **Rows: 10**  ·  **Sheet: 736 × 2080 px**
- Feet touch the **bottom-centre** of the cell (anchor = bottom-center); leave ~6 px below the feet for dust/shadow
- Body height ≈ 168 px (≈ 80 % of the cell); effects (glow, ankh, dust) may use the free space
- Same scale, same lantern/colour palette in all 40 frames; character faces the stated direction
- (Your current smasher sheet is 1058 × 2946 with uneven row spacing; the importer also accepts that — it just divides
  the image into 4 × 10 equal cells, so keep rows evenly spaced and frames centred in their cell)

## Rows (top → bottom), 4 frames each
======= ROW 1 — `walk_down` (fps 11, loop)
Facing the camera, 4-frame walk cycle: contact, passing, contact (other leg), passing. Lantern in the hero's left hand.
======= ROW 2 — `walk_left` (fps 11, loop)
Side view facing left, same 4-frame cycle.
======= ROW 3 — `walk_right` (fps 11, loop)
Side view facing right (mirror-quality, lantern on the far side is fine).
======= ROW 4 — `walk_up` (fps 11, loop)
Back view, same cycle. Lantern visible on one side.
======= ROW 5 — `parry` (fps 14, once)
Ready stance → shield raised → golden flash on shield (peak) → shield lowered.
======= ROW 6 — `strike` (fps 17, once)
Pickaxe: held low → wind-up overhead → impact with sparks/rubble (peak) → recover.
======= ROW 7 — `dash` (fps 11, once)
Lean-in → full sprint with speed lines → sprint + dust → skid/stop. Dust stays inside the cell.
======= ROW 8 — `focus` (fps 11, loop)
Calm eyes-closed pose → gold swirl rings grow → full glow (peak) → settle with sparkles.
======= ROW 9 — `hurt` (fps 11, once)
Hit flinch with impact spark → knocked back → on one knee → recovering crouch.
======= ROW 10 — `blessing` (fps 11, once)
Raises the lantern → rings of light → big golden burst with ankh above the head (peak) → fade to glow.

## Derived by the importer (no art needed)
`idle_down/left/right/up` reuse frame 0 of the matching walk row.
