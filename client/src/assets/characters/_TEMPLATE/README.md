# Adding a character (no code change)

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
