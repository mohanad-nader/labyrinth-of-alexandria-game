import { Component, ElementRef, HostListener, NgZone, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { Subscription, forkJoin } from 'rxjs';
import { THEME_LABELS } from '../../data/theme-profile';
import { CAMPAIGN_STAGES, getClearedStages, stageOf } from '../../data/campaign';
import { SpriteService } from '../../services/sprite.service';
import { CharacterManifest } from '../../models/character.model';
import { Theme } from '../../models/enums';
import { LevelSummary, MazeSummary } from '../../models/maze.model';
import { CharacterService } from '../../services/character.service';
import { GameApiService } from '../../services/game-api.service';
import { GameStateService } from '../../services/game-state.service';
import { SoundService } from '../../services/sound.service';
import { QualityService } from '../../services/quality.service';
import { MazeRenderService } from '../../services/maze-render.service';
import {
  KEYBIND_LABELS,
  KEYBIND_ORDER,
  KeybindAction,
  KeyboardService
} from '../../services/keyboard.service';
import { CharacterSelectComponent } from '../character-select/character-select.component';
import { parseSeed } from '../../util/seed';

/** The scene is authored on a 1672x941 canvas (the size of the background art). */
const W = 1672;
const H = 941;
const ASSETS = 'assets/game-menu/';
const FALLBACK_HERO = ASSETS + 'characters/explorer-idle-front.png';

/** Presentation only: which pack art belongs to which server maze / difficulty. Unknown ids fall back to a text card. */
const STAGE_ART: Record<string, string> = {
  'tutorial': 'tutorial-card.jpg',
  'catacombs-1': 'upper-gallery-card.png',
  'catacombs-2': 'hall-of-caracalla-card.png',
  'catacombs-3': 'great-library-card.png',
  'maze-legacy': 'old-passage-card.png'
};
const LEVEL_ART: Record<string, string> = {
  EASY: 'easy-wandering-shades.png',
  MEDIUM: 'medium-bronze-hounds.png',
  HARD: 'hard-anubis-praetorians.png'
};
/** These two pieces of art were painted in their "selected" colours; the unselected look is a CSS filter (.lit). */
const LIT_STAGE_ART = new Set(['upper-gallery-card.png']);

@Component({
  selector: 'app-main-menu',
  standalone: true,
  imports: [CommonModule, FormsModule, CharacterSelectComponent],
  templateUrl: './main-menu.component.html',
  styleUrl: './main-menu.component.scss'
})
export class MainMenuComponent implements OnInit, OnDestroy {
  readonly A = ASSETS;
  mazes: MazeSummary[] = [];
  levels: LevelSummary[] = [];
  playerName = '';
  selectedMazeId = '';
  selectedLevel = 'MEDIUM';
  seedInput = '';
  depthsMode = true;                 // default on in the UI; sends ruleSet
  apiDone = false;
  assetsReady = false;
  frameReady = false;
  heroReady = false;
  private heroToken = 0;
  get loading(): boolean { return !this.apiDone || !this.assetsReady; }
  starting = false;
  errorMsg = '';
  clearedStages = getClearedStages();

  /** 1 = title, 2 = explorer + hero, 3 = stage / difficulty / seed */
  step: 1 | 2 | 3 = 1;
  readonly credits = ['Mohanad Nader', 'Ziad Younis', 'Omar Khedr', 'Adham Hamdy', 'Badr Ashraf'];
  heroSrc = '';
  heroName = '';
  heroRole = '';
  heroAbility = '';
  heroTint = '';
  muted = false;
  popover: 'options' | 'help' | 'info' | null = null;
  keybindsOpen = false;
  listeningAction: KeybindAction | null = null;
  conflictAction: KeybindAction | null = null;
  conflictMessage = '';
  readonly keybindOrder = KEYBIND_ORDER;
  readonly keybindLabels = KEYBIND_LABELS;
  worldTransform = '';
  uiTransform = '';

  private sub = new Subscription();

  constructor(
    private api: GameApiService,
    private gameStateService: GameStateService,
    private router: Router,
    private route: ActivatedRoute,
    private spriteSheets: SpriteService,
    private characters: CharacterService,
    private sound: SoundService,
    public quality: QualityService,
    public mazeRender: MazeRenderService,
    public keyboard: KeyboardService,
    private host: ElementRef<HTMLElement>,
    private zone: NgZone
  ) {
    this.muted = this.sound.muted;
    this.layout();
  }

  ngOnInit(): void {
    // the pause screen deep-links to hero select (?step=2) and stage select (?step=3)
    const q = Number(this.route.snapshot.queryParamMap.get('step'));
    if (q === 2 || q === 3) this.step = q;
    this.sub.add(this.characters.selected$.subscribe(id => void this.showHero(id)));
    forkJoin({ mazes: this.api.getMazes(), levels: this.api.getLevels() }).subscribe({
      next: ({ mazes, levels }) => {
        const order = new Map(CAMPAIGN_STAGES.map((s, idx) => [s.mazeId, idx]));
        this.mazes = [...mazes].sort((a, b) => (order.get(a.id) ?? 99) - (order.get(b.id) ?? 99));
        this.levels = levels;
        this.clearedStages = getClearedStages();
        const nextOpen = this.mazes.find(m => !this.clearedStages.has(m.id));
        if (nextOpen) this.selectedMazeId = nextOpen.id;
        else if (this.mazes.length > 0) this.selectedMazeId = this.mazes[0].id;
        if (levels.length > 0) this.selectedLevel = levels.find(l => l.id === 'MEDIUM')?.id ?? levels[0].id;
        this.apiDone = true;
      },
      error: () => {
        this.errorMsg = 'Cannot reach the catacomb server on port 8080. Check that Spring Boot is running.';
        this.apiDone = true;
      }
    });
    void this.preloadArt();
  }

  ngOnDestroy(): void {
    this.sub.unsubscribe();
  }

  // ---- scene scaling + parallax (presentation only) ----

  @HostListener('window:resize')
  layout(): void {
    const vw = typeof window === 'undefined' ? W : window.innerWidth;
    const vh = typeof window === 'undefined' ? H : window.innerHeight;
    const cover = Math.max(vw / W, vh / H);
    const contain = Math.min(vw / W, vh / H);
    this.worldTransform = `translate(-50%, -50%) scale(${cover})`;
    this.uiTransform = `translate(-50%, -50%) scale(${contain})`;
  }

  /** Written straight to CSS variables outside Angular's zone: no change detection per mouse move. */
  onPointer(e: PointerEvent): void {
    const el = this.host.nativeElement;
    this.zone.runOutsideAngular(() => {
      el.style.setProperty('--px', ((e.clientX / window.innerWidth) * 2 - 1).toFixed(3));
      el.style.setProperty('--py', ((e.clientY / window.innerHeight) * 2 - 1).toFixed(3));
    });
  }

  /** Hero image, name, description and tint all change in ONE assignment, and only after the image has decoded. */
  private async showHero(id: string): Promise<void> {
    const token = ++this.heroToken;
    let src = FALLBACK_HERO, name = '', role = '', ability = '', tint = '';
    try {
      const m: CharacterManifest = await this.characters.load(id);
      src = this.characters.resolve(m, m.portrait ?? 'idle_down').frames[0] ?? FALLBACK_HERO;
      name = m.name; role = m.role ?? ''; ability = m.ability ?? ''; tint = m.tint ?? '';
    } catch { /* fall back to the stock explorer */ }
    await this.decode(src);
    if (token !== this.heroToken) return;               // a newer pick won the race
    this.heroSrc = src; this.heroName = name; this.heroRole = role; this.heroAbility = ability; this.heroTint = tint;
    this.heroReady = true;
  }

  private decode(src: string): Promise<void> {
    return new Promise(resolve => {
      const img = new Image();
      const done = () => resolve();
      img.onload = done; img.onerror = done;
      img.src = src;
      if (img.decode) img.decode().then(done, done);
      setTimeout(done, 4000);                           // never block the menu on a slow asset
    });
  }

  /** Warm the cache while the player is still on the title page, so pages 2 and 3 appear complete instead of popping in. */
  private async preloadArt(): Promise<void> {
    const a = ASSETS;
    const frame = [a + 'frames/ornate-empty-panel-frame.png'];
    await Promise.all(frame.map(u => this.decode(u)));
    this.frameReady = true;
    const urls = [
      a + 'props/winged-scarab-crest.png', a + 'controls/back-button-plate.png', a + 'controls/primary-descend-cta.png',
      a + 'controls/story-replay-cta.png', a + 'controls/clapperboard.png', a + 'controls/toggle-pill.png', a + 'controls/dice-large.png', a + 'controls/dice-button.png',
      a + 'props/ankh-emblem.png',
      ...Object.values(STAGE_ART).map(f => a + 'stages/' + f),
      ...Object.values(LEVEL_ART).map(f => a + 'difficulty/' + f)
    ];
    try {
      const roster = await this.characters.roster();
      for (const m of roster) {
        urls.push(...this.characters.resolve(m, m.portrait ?? 'idle_down').frames.slice(0, 1));
        urls.push(...this.characters.resolve(m, 'walk_down').frames);   // hover animation: no first-frame flicker
      }
    } catch { /* the roster component shows its own message */ }
    await Promise.all(urls.map(u => this.decode(u)));
    this.assetsReady = true;
    void this.spriteSheets.load();          // game sprite sheets: warm now so the first game frame doesn't wait for them
  }

  get heroFilter(): string {
    return (this.heroTint ? this.heroTint + ' ' : '') + 'drop-shadow(0 4px 6px rgba(0,0,0,.6))';
  }

  // ---- page flow ----

  play(): void { this.sound.playMenuClick(); this.step = 2; }
  next(): void { this.sound.playMenuClick(); this.step = 3; }
  back(): void { this.sound.playMenuClick(); this.step = this.step === 3 ? 2 : 1; }

  /** Enter inside the form: advance on page 2, start on page 3. */
  onSubmit(): void {
    if (this.step === 2) this.next(); else if (this.step === 3) this.startGame();
  }

  heroFallback(): void {
    if (this.heroSrc && this.heroSrc !== FALLBACK_HERO) this.heroSrc = FALLBACK_HERO;
  }

  // ---- utility icons ----

  toggleMute(): void {
    this.muted = this.sound.toggleMute();
    if (!this.muted) this.sound.playMenuClick();
  }

  toggleFog(): void {
    this.mazeRender.toggleFlare();
    this.sound.playMenuClick();
  }

  cycleQuality(): void {
    this.quality.cycle();
    this.sound.playMenuClick();
  }

  togglePopover(which: 'options' | 'help' | 'info'): void {
    this.sound.playMenuClick();
    this.popover = this.popover === which ? null : which;
  }

  openKeybinds(): void {
    this.sound.playMenuClick();
    this.popover = null;
    this.keybindsOpen = true;
    this.listeningAction = null;
    this.conflictAction = null;
    this.conflictMessage = '';
  }

  closeKeybinds(): void {
    this.sound.playMenuClick();
    this.keybindsOpen = false;
    this.listeningAction = null;
    this.conflictAction = null;
    this.conflictMessage = '';
  }

  startListeningKey(action: KeybindAction): void {
    this.sound.playMenuClick();
    this.listeningAction = action;
    this.conflictAction = null;
    this.conflictMessage = '';
  }

  resetKeybinds(): void {
    this.keyboard.resetDefaults();
    this.listeningAction = null;
    this.conflictAction = null;
    this.conflictMessage = '';
    this.sound.playMenuClick();
  }

  @HostListener('document:keydown', ['$event'])
  onKeyDown(event: KeyboardEvent): void {
    if (this.keybindsOpen && this.listeningAction) {
      event.preventDefault();
      event.stopPropagation();
      if (event.key === 'Escape') {
        this.keyboard.clearBinding(this.listeningAction);
        this.listeningAction = null;
        this.conflictAction = null;
        this.conflictMessage = '';
        this.sound.playMenuClick();
        return;
      }
      if (['Shift', 'Control', 'Alt', 'Meta'].includes(event.key)) {
        return;
      }
      const res = this.keyboard.setBinding(this.listeningAction, event.key);
      if (!res.ok && res.conflictWith) {
        this.conflictAction = this.listeningAction;
        this.conflictMessage = `'${this.keyboard.formatKey(event.key)}' is already bound to ${KEYBIND_LABELS[res.conflictWith]}!`;
        this.sound.playBump();
        setTimeout(() => {
          if (this.conflictAction === this.listeningAction) {
            this.conflictAction = null;
          }
        }, 450);
        return;
      }
      this.listeningAction = null;
      this.conflictAction = null;
      this.conflictMessage = '';
      this.sound.playMenuClick();
      return;
    }

    if (event.key === 'Escape') {
      if (this.keybindsOpen) {
        this.closeKeybinds();
      } else {
        this.popover = null;
      }
    }
  }

  // ---- art lookups ----

  stageArt(mazeId: string): string | null {
    return STAGE_ART[mazeId] ?? null;
  }

  isLitArt(mazeId: string): boolean {
    const art = STAGE_ART[mazeId];
    return !!art && LIT_STAGE_ART.has(art);
  }

  levelArt(levelId: string): string | null {
    return LEVEL_ART[levelId] ?? null;
  }

  themeLabel(t: Theme | undefined): { name: string; icon: string } {
    return THEME_LABELS[t ?? 'CATACOMB'] ?? THEME_LABELS.CATACOMB;
  }

  stageLabel(mazeId: string, index: number): string {
    return stageOf(mazeId)?.label ?? `Stage ${index + 1}`;
  }

  isCleared(mazeId: string): boolean {
    return this.clearedStages.has(mazeId);
  }

  // ---- actions (unchanged behaviour) ----

  rollSeed(): void {
    this.sound.playMenuClick();
    this.seedInput = String(Math.floor(Math.random() * 1_000_000));
  }

  replayStory(): void {
    this.sound.playMenuClick();
    // replay never touches the "seen" flag
    void this.router.navigate(['/story/intro'], { queryParams: { replay: 1 } });
  }

  startGame(): void {
    if (!this.selectedMazeId || this.starting) return;
    this.errorMsg = '';

    const seed = parseSeed(this.seedInput);
    if (seed.kind === 'invalid') {
      this.errorMsg = 'The seed must be a whole number.';
      return;
    }

    this.starting = true;
    this.gameStateService.startGame({
      playerName: this.playerName.trim() || 'Explorer',
      mazeId: this.selectedMazeId,
      level: this.selectedLevel,
      seed: seed.kind === 'seed' ? seed.value : undefined,
      ruleSet: this.depthsMode ? 'DEPTHS' : 'CLASSIC',
      characterId: this.characters.selected$.value
    }).subscribe({
      next: state => {
        this.starting = false;
        void this.router.navigate(['/game', state.gameId]);
      },
      error: err => {
        this.starting = false;
        this.errorMsg = err.error?.message || 'Failed to start game';
      }
    });
  }
}
