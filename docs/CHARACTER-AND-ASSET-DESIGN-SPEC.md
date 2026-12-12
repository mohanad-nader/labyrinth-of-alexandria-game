# General Character, Guardian & UI Art Specification

Use this spec whenever generating or slicing new characters, guardians, tiles, or menu screens so every asset drops straight into the engine without code rewrites.

---

## 1. Canvas & Tile Proportions
| Asset Type | Authoring Size | In-Game Display | Notes |
|---|---|---|---|
| **Board Tile** | `64 × 64` px (or `128 × 128` HD) | `64 × 64` px | Placed in `tiles_hd/<theme>/` |
| **Playable Hero Frame** | `184 × 208` px or `256 × 256` px | `1.8 ×` tile height (`~115 px`), `bottom-center` anchor | Transparent PNG, feet near bottom (`~6–10 px` margin) |
| **Guardian Frame** | `256 × 256` px | `~88 × 88` px, `bottom-center` anchor | Transparent PNG, faces **right** by default (auto-mirrored for left) |
| **VFX Frame** | `64 × 64` px (or `128 × 128` px) | `1 ×` to `1.5 ×` tile | Transparent PNG, centered |
| **Main Menu Scene** | `1672 × 941` px (16:9) | `.world` `cover`, `.ui` `contain` | All interactive UI must stay inside `1672 × 941` |

---

## 2. Standard Hero Animation Contract (`character.json`)
Every playable character folder (`client/src/assets/characters/<id>/`) must follow this exact animation set:

| Key | Frames | FPS | Loop | Purpose |
|---|---|---|---|---|
| `idle_down`, `idle_up`, `idle_right`, `idle_left` | **4–6** | `5–6` | `true` | Breathing, lantern sway, cape motion |
| `walk_down`, `walk_up`, `walk_right`, `walk_left` | **4–6** | `10–12` | `true` | Full stride cycle (left/right foot alternating) |
| `strike` | **6** | `16` | `false` | Forehand slash / pickaxe swing |
| `strike_alt` *(optional)* | **6** | `16` | `false` | Backhand / overhead cleave variety |
| `parry` | **4–6** | `14` | `false` | Lantern/shield raise + flash |
| `dash` | **4** | `16` | `false` | Low forward lunge |
| `focus` | **6** | `10` | `false` | Kneel / channel Soul |
| `hurt` | **4** | `12` | `false` | Knockback recoil |
| `blessing` | **6** | `10` | `false` | Ankh sun-blessing burst |

> **Direction rule:** Side-view action frames (`strike`, `parry`, `dash`) should face **RIGHT** in the source PNG; the engine automatically mirrors them (`scaleX(-1)`) when `facing === 'LEFT'`.

---

## 3. Standard Guardian Animation Contract (`anubis.json` / `<enemy>.json`)
Every guardian sheet (`256 × 256` px per frame, facing **RIGHT**) uses:

| Key | Frames | FPS | Loop | Trigger in Engine |
|---|---|---|---|---|
| `idle` | **6** | `6` | `true` | Standing on tile |
| `walk` | **6** | `10` | `true` | Moving between tiles (`150 ms` CSS tween) |
| `attack` | **6** | `12` | `false` | Adjacent (`dist === 1`) threatening hero |
| `hurt` | **6** | `8` | `false` | Staggered / Parried (`staggered > 0`) |
| `die` | **6** | `10` | `false` | Slain (`EnemySlainEvent`) |

---

## 4. Main Menu & HUD Design Rules
1. **No Webpage Chrome:** Keep the game inside a `100vh` dark-stone frame (`#07050A` / `#17141D`) with `Cinzel` headers, `Inter` labels, `JetBrains Mono` numbers, and **zero OS emojis** (use inline SVGs or pixel-art PNG icons).
2. **Safe Bounds on `1672 × 941` Menu Canvas:** Keep all buttons (including `Replay Story Intro`) at `top + height <= 930px` so nothing clips on ultrawide or laptop aspect ratios.
3. **Combat Readability:**
   - Always show **HP** & **Parry Window** directly on the board viewport.
   - Highlight the **facing target tile** (`[J]` reticle) so players see what Strike will hit before pressing `J`.
   - Allow **passing through stunned (`staggered > 0`) guardians** and **slaying stunned guardians** with a follow-up `STRIKE`.
