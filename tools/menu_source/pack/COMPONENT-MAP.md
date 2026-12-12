# Main Menu Component Map

| Menu component | Asset | Implementation
|---|---|---
| Full-screen catacomb scene | `backgrounds/main-menu-catacomb-background.png` | CSS background layer, `cover`, centered.
| Game logo | `branding/labyrinth-title-logo.png` | Image above the configuration panel.
| Main configuration panel | `frames/ornate-empty-panel-frame.png` | Decorative frame behind live Angular form fields.
| Explorer preview | `characters/explorer-idle-front.png` | Independent absolute-positioned sprite; add CSS idle bob and radial lantern glow.
| Hero roster reference | `characters/explorer-original-full-sprite-sheet.webp` | Source animation sheet; current first frame is isolated separately.
| Stage choice | `stages/*-card.png` | Four clickable cards; selected state via CSS outline/glow.
| Difficulty choice | `difficulty/*.png` | Three clickable plaques; all cards can be made keyboard accessible.
| Primary descent action | `controls/primary-descend-cta.png` | Image skin or CSS background; use a real `<button>` for its click behavior.
| Story replay action | `controls/story-replay-cta.png` | Image skin plus real button.
| Demo Mode | `controls/demo-toggle-widget-skin.png` | Visual reference only; wire a real checkbox/switch.
| Seed entry | `controls/seed-input-widget-skin.png` | Visual reference only; use a real input.
| Back / Start buttons | `controls/back-button-plate.png`, `controls/start-game-button-plate.png` | Image skins with real click handlers.
| Catacomb decoration | `props/*` | Optional foreground overlays; keep them separate from the background.
| Utility menu icons | `icons/settings-help-info-exit-icons.png` | Slice or use as decorative icon strip; add button labels/ARIA in Angular.

## Suggested DOM structure

```html
<main class="menu-screen">
  <div class="menu-screen__background" aria-hidden="true"></div>
  <header class="menu-brand">
    <img src="assets/game-menu/branding/labyrinth-title-logo.png" alt="The Labyrinth of Alexandria" />
  </header>
  <section class="menu-panel">
    <!-- live Angular form: name, hero, stage, difficulty, demo, seed -->
  </section>
  <img class="menu-explorer" src="assets/game-menu/characters/explorer-idle-front.png" alt="" />
  <button class="menu-start">Descend into the Catacombs</button>
</main>
```

Move this pack into `client/src/assets/game-menu/` and adjust relative paths as needed. Keep all menu state, selection, API requests and click handlers in the existing Angular component/service; the PNGs are presentation assets only.
