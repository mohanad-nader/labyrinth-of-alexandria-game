import { Component, ElementRef, HostListener, NgZone, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Subscription, forkJoin } from 'rxjs';
import { THEME_LABELS } from '../../data/theme-profile';
import { CAMPAIGN_STAGES, getClearedStages, stageOf } from '../../data/campaign';
import { Theme } from '../../models/enums';
import { LevelSummary, MazeSummary } from '../../models/maze.model';
import { CharacterService } from '../../services/character.service';
import { GameApiService } from '../../services/game-api.service';
import { GameStateService } from '../../services/game-state.service';
import { SoundService } from '../../services/sound.service';
import { CharacterSelectComponent } from '../character-select/character-select.component';

/** The scene is authored on a 1672x941 canvas (the size of the background art). */
const W = 1672;
const H = 941;
const ASSETS = 'assets/game-menu/';
const FALLBACK_HERO = ASSETS + 'characters/explorer-idle-front.png';

/** Presentation only: which pack art belongs to which server maze / difficulty. Unknown ids fall back to a text card. */
const STAGE_ART: Record<string, string> = {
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
  selectedLevel = 'EASY';
  seedInput = '';
  depthsMode = true;                 // default on in the UI; sends ruleSet
  loading = true;
  starting = false;
  errorMsg = '';
  clearedStages = getClearedStages();

  heroSrc = FALLBACK_HERO;
  muted = false;
  popover: 'help' | 'info' | null = null;
  worldTransform = '';
  uiTransform = '';

  private sub = new Subscription();

  constructor(
    private api: GameApiService,
    private gameStateService: GameStateService,
    private router: Router,
    private characters: CharacterService,
    private sound: SoundService,
    private host: ElementRef<HTMLElement>,
    private zone: NgZone
  ) {
    this.muted = this.sound.muted;
    this.layout();
  }

  ngOnInit(): void {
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
        if (levels.length > 0) this.selectedLevel = levels[0].id;
        this.loading = false;
      },
      error: () => {
        this.errorMsg = 'Cannot reach the catacomb server on port 8080. Check that Spring Boot is running.';
        this.loading = false;
      }
    });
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

  private async showHero(id: string): Promise<void> {
    try {
      const m = await this.characters.load(id);
      const frames = this.characters.resolve(m, 'idle_down').frames;
      this.heroSrc = frames[0] ?? FALLBACK_HERO;
    } catch {
      this.heroSrc = FALLBACK_HERO;
    }
  }

  heroFallback(): void {
    if (this.heroSrc !== FALLBACK_HERO) this.heroSrc = FALLBACK_HERO;
  }

  // ---- utility icons ----

  toggleMute(): void {
    this.muted = this.sound.toggleMute();
  }

  togglePopover(which: 'help' | 'info'): void {
    this.popover = this.popover === which ? null : which;
  }

  @HostListener('document:keydown.escape')
  closePopover(): void {
    this.popover = null;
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
    this.seedInput = String(Math.floor(Math.random() * 1_000_000));
  }

  replayStory(): void {
    // replay never touches the "seen" flag
    void this.router.navigate(['/story/intro'], { queryParams: { replay: 1 } });
  }

  startGame(): void {
    if (!this.selectedMazeId || this.starting) return;
    this.starting = true;
    this.errorMsg = '';

    const parsedSeed = String(this.seedInput ?? '').trim() === '' ? undefined : Number(String(this.seedInput).trim());
    this.gameStateService.startGame({
      playerName: this.playerName.trim() || 'Explorer',
      mazeId: this.selectedMazeId,
      level: this.selectedLevel,
      seed: Number.isFinite(parsedSeed) ? parsedSeed : undefined,
      ruleSet: this.depthsMode ? 'DEPTHS' : 'CLASSIC'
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
