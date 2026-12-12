# Assets & Textures Needed Now

This checklist lists what is **already wired** in `client/src/assets/` versus what is **missing or has too few frames**, along with ready-to-use image-generation prompts.

---

## 1. Playable Hero (`client/src/assets/characters/smasher/`)
Currently `smasher` has 4-frame `walk_*`, `strike`, `parry`, `dash`, `focus`, `hurt`, `blessing` — **but `idle_*` only reuses 1 static frame (`walk_*_0.png`)** and there is only 1 `strike` animation.

### Missing Hero Frames
1. **`idle_down_0..3.png`, `idle_up_0..3.png`, `idle_right_0..3.png`, `idle_left_0..3.png`** (4 frames each @ 4–5 FPS): subtle lantern sway, cape/tunic breathing, slight weight shift.
2. **`strike_alt_0..5.png`** (6 frames @ 16 FPS): second pickaxe/sword swing (backhand / overhead cleave) so alternating strikes feel dynamic.
3. **`pickaxe_swing_0..5.png`** (6 frames @ 14 FPS): dedicated two-handed pickaxe overhead smash for `CRACKED_WALL` / `RUBBLE`.
4. **`fire_0..3.png`** (4 frames @ 14 FPS): aiming & firing the Lapis Rift Gun.
5. **More playable heroes** (currently only `smasher` is in `characters.json`; menu shows 4 hero slots!).

### Hero Generation Prompt (for new characters or extra `smasher` sheets)
> **Prompt:**
> `2D top-down 3/4 view pixel-art sprite sheet on a solid transparent background, consistent 16-bit dark fantasy Alexandrian catacomb style, warm torchlight rim lighting. Character: [Explorer in white tunic with red sash, leather satchel, and glowing brass oil lantern]. Clean grid of 6 columns x 6 rows, 256x256 px per cell, zero text or labels. Row 1: Idle breathing (6 frames, subtle lantern bob). Row 2: Walk cycle (6 frames). Row 3: Strike swing 1 forehand (6 frames with golden arc). Row 4: Strike swing 2 overhead pickaxe cleave (6 frames). Row 5: Parry brace with raised glowing lantern shield (6 frames). Row 6: Hurt recoil & Dash lunge (6 frames).`

---

## 2. Guardians (`client/src/assets/game-menu/anubis/`)
`anubis/` now has 24 frames (`idle`, `walk`, `attack`, `hurt`, 6 frames each) and is **wired into `EnemySpriteComponent`**.

### Still Missing for Guardians
1. **`die_0..5.png`** (6 frames @ 10 FPS) for Anubis when slain (`EnemySlainEvent`).
2. **Difficulty-specific guardian sheets** (currently all 3 difficulties share `anubis/`):
   - **EASY — `wandering-shade/`** (slate-blue translucent Hellenistic/Roman ghost)
   - **MEDIUM — `bronze-hound/`** (jackal-headed bronze-armored hound/sentinel)
   - **HARD — `anubis-praetorian/`** (existing `anubis/` with crimson/gold armor)

### Guardian Generation Prompt (Easy / Medium / Die)
> **Prompt:**
> `2D pixel-art enemy sprite sheet on transparent background, dark fantasy Kom El-Shoqafa catacombs style, warm bronze and obsidian shading, 256x256 px per frame, 6 columns x 5 rows, no text. Subject: [Bronze-armored Jackal Hound Sentinel / Slate-blue Roman Shade]. Row 1: Idle (6 frames). Row 2: Walk (6 frames). Row 3: Spear/Claw Attack with golden slash (6 frames). Row 4: Hurt/Staggered recoil (6 frames). Row 5: Collapse/Shatter Death (6 frames).`

---

## 3. Main Menu & Splash Art (`client/src/assets/game-menu/`)
The main menu already uses `main-menu-catacomb-background.png`, `labyrinth-title-logo.png`, `stages/*.png`, `difficulty/*.png`, and `controls/*.png`.
- **Optional Polish:** If you want a **dedicated 16:9 Splash / Title Screen** before entering the setup panel (e.g. "Press Any Key to Enter"), generate:
  > `16:9 dark fantasy pixel-art key art of the Catacombs of Kom El-Shoqafa in Alexandria, towering carved sandstone pillars with Medusa and Anubis reliefs, glowing violet loophole portal, warm torchlight, a young explorer holding a brass lantern on the right, 1672x941 px, no text.`

---

## 4. Combat VFX & Environment Props (`client/src/assets/sprites/`)
`labyrinth_atlas.png` currently uses 16×16 pixel sprites for `slash`, `parry_ring`, `spark`, `dust_puff`, `rock`. Upgrading them to **64×64 HD sprite strips** (matching your reference sheet) will make hits & parries pop:
> **Prompt:**
> `2D pixel-art VFX sprite sheet on transparent background, 64x64 px per frame, 6 columns x 4 rows, no text. Row 1: Golden crescent sword/spear slash arc (6 frames). Row 2: Lapis blue hexagonal parry shield burst (6 frames). Row 3: Sandstone dust cloud & falling rubble chunks (6 frames). Row 4: Amethyst violet portal swirl & golden Ankh blessing burst (6 frames).`
