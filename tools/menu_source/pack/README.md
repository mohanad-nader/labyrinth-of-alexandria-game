# Labyrinth of Alexandria — Main Menu Asset Pack

This pack separates the menu artwork into background, brand, reusable frames, selection cards, control skins, character sprites, and decorative props.

## Main menu layers

1. `backgrounds/main-menu-catacomb-background.png` — full-viewport environment layer; contains no menu UI or explorer. Use `background-size: cover`.
2. `branding/labyrinth-title-logo.png` — title logo and subtitle.
3. `frames/ornate-empty-panel-frame.png` and `frames/gold-ankh-divider.png` — empty frame and divider ornaments.
4. `characters/explorer-idle-front.png` — isolated menu idle pose; place over the background and animate with a subtle CSS bob/glow. The original sheet is preserved at `characters/explorer-original-full-sprite-sheet.webp`.
5. `stages/*-card.png` — complete stage selection cards. Their stage names are baked into the artwork.
6. `difficulty/*.png` — complete difficulty plaques with guardian portrait and short label baked in.
7. `controls/` — primary descent, replay intro, back, start, demo and seed visual skins. Some contain static text; use them as decorative image skins or layer real Angular controls over/alongside them.
8. `props/` and `icons/` — optional Anubis statue, portal, banners, columns, urn, brazier, skull, bust, and utility icons.

## Angular integration guidance

- Keep every interactive element as a real Angular control: explorer name `<input>`, stage/difficulty `<button>` elements, a real checkbox/switch for Demo Mode, a seed input, and real start/replay buttons.
- PNGs are visual skins and illustrations, not interactive controls. Put accessible text and handlers in Angular; do not rely on baked-in image text for accessibility.
- Use `object-fit: contain` for logos, cards, character and props; use `cover` for the background.
- Add a gold outline/glow to the currently selected card with CSS, rather than baking selection state into the app logic.
- The generated source atlases are retained under `atlases/` for future re-slicing.
- The original explorer sprite sheet supplied with the project is copied unchanged.
