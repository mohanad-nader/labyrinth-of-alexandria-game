import { AfterViewInit, ChangeDetectorRef, Component, ElementRef, HostListener, NgZone, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { Observable, Subscription } from 'rxjs';
import { ThemeProfile } from '../../data/theme-profile';
import { stageOf } from '../../data/campaign';
import { CellType, Direction } from '../../models/enums';
import { CompassComponent } from '../compass/compass.component';
import { GameState } from '../../models/game-state.model';
import { CameraService, TILE } from '../../services/camera.service';
import { FxTimelineService } from '../../services/fx-timeline.service';
import { GameStateService } from '../../services/game-state.service';
import { HudService } from '../../services/hud.service';
import { KeyboardService } from '../../services/keyboard.service';
import { CellVisibility, MazeRenderService } from '../../services/maze-render.service';
import { QualityService } from '../../services/quality.service';
import { SoundService } from '../../services/sound.service';
import { SpriteService } from '../../services/sprite.service';
import { ThemeService } from '../../services/theme.service';
import { torchPhase } from '../../util/hash';
import { rockShadowScale } from '../../util/rock-shadow';
import { GameOverComponent } from '../game-over/game-over.component';
import { HudComponent } from '../hud/hud.component';
import { CharacterSpriteComponent } from '../character-sprite/character-sprite.component';
import { EnemySpriteComponent } from '../enemy-sprite/enemy-sprite.component';
import { LightingLayerComponent, TorchSpot } from '../lighting-layer/lighting-layer.component';

interface TileVm {
  i: number; x: number; y: number; cell: CellType; bg: string; vis: CellVisibility;
  torch: Record<string, string> | null; brazier: Record<string, string> | null; label: string;
}
interface EntityVm {
  key: string; x: number; y: number; style: Record<string, string>; cls: string; title: string;
  badge?: string; badgeCls?: string; staggered?: boolean; adjacent?: boolean; faceLeft?: boolean;
}
interface RockShadowVm { key: string; x: number; y: number; scale: number; title: string; }
interface AimVm { x: number; y: number; kind: 'enemy' | 'rubble' | 'open' | 'wall'; label: string; }

const FOG_HIDDEN: CellVisibility = 'hidden';

@Component({
  selector: 'app-game-board',
  standalone: true,
  imports: [CommonModule, HudComponent, CompassComponent, GameOverComponent, CharacterSpriteComponent, EnemySpriteComponent, LightingLayerComponent],
  templateUrl: './game-board.component.html',
  styleUrl: './game-board.component.scss'
})
export class GameBoardComponent implements OnInit, AfterViewInit, OnDestroy {
  @ViewChild('frame') frameRef?: ElementRef<HTMLElement>;
  @ViewChild('world') worldRef?: ElementRef<HTMLElement>;
  @ViewChild('worldTop') worldTopRef?: ElementRef<HTMLElement>;
  @ViewChild('stage') stageRef?: ElementRef<HTMLElement>;
  @ViewChild('gun') set gunRef(el: ElementRef<HTMLElement> | undefined) { this.fx.registerAnchor('hudGun', el?.nativeElement ?? null); }

  gameState$: Observable<GameState | null>;
  loadError$: Observable<string | null>;
  flashEffect$: Observable<'none' | 'damage' | 'portal' | 'gem'>;
  statusBanner$: Observable<string>;

  state: GameState | null = null;
  profile: ThemeProfile = this.themes.profile('CATACOMB');
  tiles: TileVm[] = [];
  /** The only tiles in the DOM: explored + inside the camera window (+2 tile margin). The full maze can be 1,600+ nodes. */
  visibleTiles: TileVm[] = [];
  private winC = -999;
  private winR = -999;
  torches: TorchSpot[] = [];
  gems: EntityVm[] = [];
  pickups: EntityVm[] = [];
  enemies: EntityVm[] = [];
  echoes: EntityVm[] = [];
  revealedEnemies: { key: string; x: number; y: number }[] = [];
  enemyArrows: { key: string; x: number; y: number; deg: number; dist: number }[] = [];
  obstacles: { key: string; x: number; y: number; turnsLeft: number }[] = [];
  decoy: { x: number; y: number; turnsLeft: number } | null = null;
  rockShadows: RockShadowVm[] = [];
  facing: Direction = 'DOWN';
  braced = false;
  parryWindow = false;
  aimTile: AimVm | null = null;
  scale = 1;
  offsetX = 0;
  offsetY = 0;
  drawerOpen = false;
  paused = false;
  gunPulse = false;
  elapsedLabel = '00:00';
  hitstop = false;
  desat = false;
  titleVisible = false;
  flashing = new Set<string>();

  private mazeKey = '';
  private lastEnemyPos = new Map<string, { x: number; y: number }>();
  private seenEnemies = new Set<string>();
  private subs: Subscription[] = [];
  private keyboardSub?: Subscription;
  private raf = 0;
  private last = 0;
  private titleTimer: ReturnType<typeof setTimeout> | null = null;
  private tutNextTimer: ReturnType<typeof setTimeout> | null = null;
  private tutCompassTimer: ReturnType<typeof setTimeout> | null = null;
  private tutCompassTimeDone = false;
  private tutCompassMoved = false;
  get tutCompassIntroDone(): boolean { return this.tutCompassTimeDone && this.tutCompassMoved; }
  private clockStart = 0;
  private pausedAt = 0;
  private clockTimer: ReturnType<typeof setInterval> | null = null;
  private propAnimTimer: ReturnType<typeof setInterval> | null = null;
  propFrame = 0;
  private lastTurn = 0;
  private lastTutorialStep = 0;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private gameStateService: GameStateService,
    private hudService: HudService,
    private keyboardService: KeyboardService,
    public mazeRender: MazeRenderService,
    public camera: CameraService,
    private fx: FxTimelineService,
    private sprite: SpriteService,
    private themes: ThemeService,
    private cd: ChangeDetectorRef,
    private zone: NgZone,
    public sound: SoundService,
    public quality: QualityService
  ) {
    this.gameState$ = this.gameStateService.gameState;
    this.loadError$ = this.gameStateService.loadError;
    this.flashEffect$ = this.hudService.flashEffect;
    this.statusBanner$ = this.hudService.statusBanner;
  }

    ngOnInit(): void {
      void this.sprite.load();
      this.propAnimTimer = setInterval(() => {
        this.propFrame = (this.propFrame + 1) % 24;
        if (this.obstacles.length || this.decoy || (this.state?.tutorialStep ?? 0) > 0 || (this.state && this.hasRevealEnemies(this.state))) {
          this.cd.markForCheck();
        }
      }, 155);
    const id = this.route.snapshot.paramMap.get('id');
    if (id) this.gameStateService.loadGame(id);
    this.keyboardSub = this.keyboardService.startListening();
    this.subs.push(
      this.gameStateService.gameState.subscribe(s => this.onState(s)),
      this.sprite.ready.subscribe(ready => {
        if (ready && this.state) {
          this.buildTiles(this.state);
          this.refreshVisibility(this.state);
          this.buildEntities(this.state);
          this.cd.markForCheck();
        }
      }),
      this.fx.gunPulse$.subscribe(() => { this.gunPulse = true; this.cd.markForCheck(); setTimeout(() => { this.gunPulse = false; this.cd.markForCheck(); }, 450); }),
      this.fx.shake$.subscribe(s => this.camera.addShake(s.amp, s.ms)),
      this.fx.hitStop$.subscribe(ms => { this.hitstop = true; this.cd.markForCheck(); setTimeout(() => { this.hitstop = false; this.cd.markForCheck(); }, ms); }),
      this.fx.overlay$.subscribe(c => { if (c === 'desat') { this.desat = true; setTimeout(() => { this.desat = false; this.cd.markForCheck(); }, 120); } }),
      this.fx.enemyFlash$.subscribe(id => { this.flashing.add(id); setTimeout(() => { this.flashing.delete(id); this.cd.markForCheck(); }, 160); })
    );
  }

  ngAfterViewInit(): void {
    window.addEventListener('resize', this.fit);
    this.zone.runOutsideAngular(() => { this.raf = requestAnimationFrame(t => this.frame(t)); });
  }

  ngOnDestroy(): void {
    cancelAnimationFrame(this.raf);
    if (this.tutNextTimer) clearTimeout(this.tutNextTimer);
    if (this.tutCompassTimer) clearTimeout(this.tutCompassTimer);
    if (this.propAnimTimer) clearInterval(this.propAnimTimer);
    this.stopClock();
    this.keyboardService.paused = false;
    this.camera.viewportEl = null;
    this.fx.registerAnchor('hudGun', null);
    window.removeEventListener('resize', this.fit);
    this.keyboardSub?.unsubscribe();
    this.subs.forEach(s => s.unsubscribe());
    this.camera.viewportEl = null;
  }

  /** Any key dismisses the area title card. */
  @HostListener('document:keydown', ['$event'])
  onAnyKey(e?: KeyboardEvent): void {
    if (e?.key === 'Escape') {
      if (this.drawerOpen) { this.drawerOpen = false; this.cd.markForCheck(); }
      else this.togglePause();
    }
    if (this.titleVisible) { this.titleVisible = false; this.cd.markForCheck(); }
  }

  // ------------------------------------------------------------------ pause screen
  togglePause(): void {
    if (!this.state || this.state.status !== 'IN_PROGRESS') return;
    this.paused ? this.resume() : this.pause();
  }

  pause(): void {
    if (this.paused || !this.state || this.state.status !== 'IN_PROGRESS') return;
    this.paused = true;
    this.drawerOpen = false;
    this.keyboardService.paused = true;
    this.pausedAt = Date.now();
    this.stopClock();
    this.cd.markForCheck();
  }

  resume(): void {
    if (!this.paused) return;
    this.paused = false;
    this.keyboardService.paused = false;
    this.clockStart += Date.now() - this.pausedAt;      // the paused time does not count
    if (this.state?.status === 'IN_PROGRESS') this.updateClock(this.state, false);
    this.cd.markForCheck();
  }

  restartFromPause(): void { this.resume(); this.gameStateService.restart(); }
  toggleSound(): void { this.sound.toggleMute(); }
  cycleQuality(): void { this.quality.cycle(); this.cd.markForCheck(); }
  toggleFog(): void { this.mazeRender.toggleFlare(); if (this.state) { this.refreshVisibility(this.state); this.buildEntities(this.state); } }
  goToSetup(step: 2 | 3): void { this.keyboardService.paused = false; void this.router.navigate(['/'], { queryParams: { step } }); }

  backToMenu(): void {
    void this.router.navigate(['/']);
  }

  // ------------------------------------------------------------------ state -> view models
  private onState(s: GameState | null): void {
    this.state = s;
    if (!s) return;
    const key = s.gameId + ':' + s.maze.id;
    const fresh = key !== this.mazeKey;
    this.updateClock(s, fresh);
    let parryThisTurn = false;
    for (const ev of s.events ?? []) {
      if (ev.type === 'HeroMoved' && ev.data['direction']) this.facing = ev.data['direction'] as Direction;
      if (ev.type === 'ParryStance') parryThisTurn = true;
    }
    if (s.hero.facing) this.facing = s.hero.facing;
    if (parryThisTurn) {
      this.braced = true;
    } else if ((s.events ?? []).some(e => e.type === 'TurnCompleted' || e.type === 'GameStarted')) {
      this.braced = false;
    }
    this.profile = this.themes.profile(s.maze.theme);
    this.camera.theme = this.profile.id;
    if (fresh) {
      this.mazeKey = key;
      this.lastTutorialStep = s.tutorialStep ?? 0;
      if (this.lastTutorialStep === 1) {
        this.startTutorialCompassIntro();
      }
      this.camera.configure(s.maze.width, s.maze.height);
      this.buildTiles(s);
      this.camera.snapTo(s.hero.position.x, s.hero.position.y, this.facing);
      this.seenEnemies.clear();
      this.lastEnemyPos.clear();
      this.showTitle();
      setTimeout(() => this.fit(), 0);
    } else {
      const tutStep = s.tutorialStep ?? 0;
      if (tutStep > 0 && tutStep !== this.lastTutorialStep) {
        this.lastTutorialStep = tutStep;
        this.mazeRender.resetMemory(s.gameId);
        this.mazeRender.recordVisibleCells(s);
        this.seenEnemies.clear();
        this.lastEnemyPos.clear();
        this.camera.snapTo(s.hero.position.x, s.hero.position.y, this.facing);
      } else {
        this.camera.setHero(s.hero.position.x, s.hero.position.y, this.facing);
      }
      if (tutStep === 1 && (s.turnNumber > 0 || (s.events ?? []).some(e => e.type === 'HeroMoved'))) {
        this.tutCompassMoved = true;
      }
      this.refreshTerrain(s);
    }
    this.refreshVisibility(s);
    this.buildEntities(s);
    if (s.tutorialStep === 3 && (s.events ?? []).some(e => e.type === 'Struck' && e.data?.['result'] === 'ENEMY')) {
      if (this.tutNextTimer) clearTimeout(this.tutNextTimer);
      this.tutNextTimer = setTimeout(() => {
        this.tutNextTimer = null;
        this.gameStateService.act({ type: 'TUTORIAL_NEXT' });
      }, 1000);
    }
    if (s.status === 'WON') {
      this.fx.heroAnim$.next({ name: 'victory', ms: 1300 });
    } else if (s.status === 'LOST') {
      this.fx.heroAnim$.next({ name: 'death', ms: 1300 });
    }
    this.cd.markForCheck();
  }

  private buildTiles(s: GameState): void {
    const out: TileVm[] = [];
    const torches: TorchSpot[] = [];
    s.maze.cells.forEach((row, y) => row.forEach((cell, x) => out.push(this.tileVm(s, cell, x, y, y * s.maze.width + x, torches))));
    this.tiles = out;
    this.torches = torches;
    this.winC = -999;
  }

  private tileVm(s: GameState, cell: CellType, x: number, y: number, i: number, torches?: TorchSpot[]): TileVm {
    const hasTorch = this.themes.torchHere(s.maze.cells, x, y);
    if (hasTorch && torches) torches.push({ x, y });
    return {
      i, x, y, cell, vis: FOG_HIDDEN,
      bg: cell === 'LOOPHOLE' ? '' : `url(${this.themes.spriteFor(s.maze.theme, cell, x, y)})`,
      torch: hasTorch ? this.sprite.style('torch', { scale: 4, phase: torchPhase(x, y) }) : null,
      brazier: cell === 'ENTRANCE' || cell === 'EXIT' ? { ...this.sprite.style('brazier', { scale: 2, phase: torchPhase(x, y) }), left: '2px', top: '2px', position: 'absolute' } : null,
      label: `Cell ${x},${y} ${cell}`
    };
  }

  /** Strike breaks CRACKED_WALL -> FLOOR and cave-ins make RUBBLE: the server sent new cells, so refresh only what changed. */
  private refreshTerrain(s: GameState): void {
    for (const t of this.tiles) {
      const now = s.maze.cells[t.y][t.x];
      if (now !== t.cell) {
        const nv = this.tileVm(s, now, t.x, t.y, t.i);
        t.cell = nv.cell; t.bg = nv.bg; t.torch = nv.torch; t.brazier = nv.brazier; t.label = nv.label;
      }
    }
  }

  private refreshVisibility(s: GameState): void {
    for (const t of this.tiles) t.vis = this.mazeRender.getVisibility(t.x, t.y, s);
    this.recomputeVisibleTiles();
  }

  private recomputeVisibleTiles(): void {
    const m = 2;
    const c0 = Math.floor(this.camera.x / TILE) - m, r0 = Math.floor(this.camera.y / TILE) - m;
    const c1 = c0 + this.camera.viewCols + 2 * m + 1, r1 = r0 + this.camera.viewRows + 2 * m + 1;
    this.winC = Math.floor(this.camera.x / TILE); this.winR = Math.floor(this.camera.y / TILE);
    this.visibleTiles = this.tiles.filter(t => t.vis !== FOG_HIDDEN && t.x >= c0 && t.x <= c1 && t.y >= r0 && t.y <= r1);
    if (this.state) this.updateEnemyArrows(this.state);
  }

  private updateEnemyArrows(s: GameState): void {
    const revealAll = (s.hero.effects ?? []).some(e => e.id === 'REVEAL_ENEMIES');
    if (!revealAll || s.status !== 'IN_PROGRESS') {
      this.enemyArrows = [];
      return;
    }
    const vw = this.camera.viewWidthPx;
    const vh = this.camera.viewHeightPx;
    const cx = vw / 2, cy = vh / 2;
    const pad = 26;
    const arrows: { key: string; x: number; y: number; deg: number; dist: number }[] = [];
    for (const e of s.enemies) {
      const vx = e.position.x * TILE + TILE / 2 - this.camera.x;
      const vy = e.position.y * TILE + TILE / 2 - this.camera.y;
      if (vx >= 16 && vx <= vw - 16 && vy >= 16 && vy <= vh - 16) {
        continue;
      }
      const dx = vx - cx;
      const dy = vy - cy;
      const deg = (Math.atan2(dy, dx) * 180) / Math.PI;
      const scaleX = Math.abs(dx) > 0.001 ? (cx - pad) / Math.abs(dx) : Infinity;
      const scaleY = Math.abs(dy) > 0.001 ? (cy - pad) / Math.abs(dy) : Infinity;
      const t = Math.min(scaleX, scaleY);
      const dist = Math.abs(e.position.x - s.hero.position.x) + Math.abs(e.position.y - s.hero.position.y);
      arrows.push({ key: 'arr-' + e.id, x: cx + dx * t, y: cy + dy * t, deg, dist });
    }
    this.enemyArrows = arrows;
  }

  pos(x: number, y: number): Record<string, string> {
    return { transform: `translate(${x * TILE}px, ${y * TILE}px)` };
  }

  private buildEntities(s: GameState): void {
    const lit = (x: number, y: number) => this.mazeRender.getVisibility(x, y, s) === 'lit';
    this.gems = s.gems.filter(g => lit(g.position.x, g.position.y)).map((g, i) => ({
      key: `g${g.position.x},${g.position.y}`, x: g.position.x, y: g.position.y, cls: '', title: 'Lapis Gem (+1 life, charges the Rift Gun)',
      style: this.sprite.style('gem', { scale: 3, phase: (i % 4) / 6 })
    }));
    this.pickups = (s.pickups ?? []).filter(p => lit(p.position.x, p.position.y)).map(p => ({
      key: `p${p.kind}${p.position.x},${p.position.y}`, x: p.position.x, y: p.position.y, cls: '',
      title: p.kind === 'ANKH' ? 'Ankh (Sun-Blessing)' : 'Pickaxe (breaks cracked walls)',
      style: this.sprite.style(p.kind === 'ANKH' ? 'ankh' : 'pickaxe', { scale: 3 })
    }));
    this.rockShadows = (s.hazards ?? []).map(h => ({
      key: `h${h.position.x},${h.position.y}`, x: h.position.x, y: h.position.y,
      scale: rockShadowScale(h.turnsLeft, h.warningTurns), title: `A rock falls here in ${h.turnsLeft} turn(s)!`
    }));
    this.obstacles = (s.obstacles ?? []).map(o => ({
      key: `obs${o.position.x},${o.position.y}`, x: o.position.x, y: o.position.y, turnsLeft: o.turnsLeft
    }));
    this.decoy = s.decoy ? { x: s.decoy.position.x, y: s.decoy.position.y, turnsLeft: s.decoy.turnsLeft } : null;
    const revealAll = (s.hero.effects ?? []).some(e => e.id === 'REVEAL_ENEMIES');
    const revealedEnemies: { key: string; x: number; y: number }[] = [];
    const enemies: EntityVm[] = [];
    const echoes: EntityVm[] = [];
    let hasAdjacentThreat = false;
    for (const e of s.enemies) {
      const { x, y } = e.position;
      const dist = Math.abs(x - s.hero.position.x) + Math.abs(y - s.hero.position.y);
      const staggered = e.staggered ?? 0;
      if (dist === 1 && staggered === 0) hasAdjacentThreat = true;
      if (lit(x, y)) {
        const prev = this.lastEnemyPos.get(e.id);
        const jumped = !!prev && Math.hypot(prev.x - x, prev.y - y) > 2.5;      // banished / respawned: no sliding across the map
        const appear = !this.seenEnemies.has(e.id) || jumped;
        let badge: string | undefined;
        let badgeCls: string | undefined;
        if (staggered > 0) {
          badge = `STUN ${staggered}t`;
          badgeCls = 'stun';
        } else if (dist === 1 && s.tutorialStep !== 3) {
          badge = 'PARRY [K]';
          badgeCls = 'parry';
        } else if (dist === 2) {
          badge = 'NEAR';
          badgeCls = 'near';
        }
        enemies.push({
          key: e.id, x, y, title: staggered > 0 ? `Sentinel (Stunned ${staggered}t)` : dist === 1 ? 'Sentinel adjacent — press K to Parry or J to Strike!' : 'Sentinel',
          cls: [appear ? 'appear' : '', jumped ? 'jump' : '', dist === 1 && staggered === 0 ? 'threatening' : ''].join(' ').trim(),
          style: this.sprite.style(staggered > 0 ? 'guardian_stunned' : 'guardian', { scale: 4 }),
          badge,
          badgeCls,
          staggered: staggered > 0,
          adjacent: dist === 1 && staggered === 0,
          faceLeft: prev ? (x < prev.x ? true : x > prev.x ? false : s.hero.position.x < x) : s.hero.position.x < x
        });
        this.seenEnemies.add(e.id);
      } else {
        if (revealAll) {
          revealedEnemies.push({ key: 'rev' + e.id, x, y });
        }
        if (this.mazeRender.isEnemySoundEcho(x, y, s)) {
          echoes.push({ key: 'echo' + e.id, x, y, cls: '', title: 'Footsteps in the dark', style: {} });
        }
      }
      this.lastEnemyPos.set(e.id, { x, y });
    }
    this.enemies = enemies;
    this.echoes = echoes;
    this.revealedEnemies = revealedEnemies;
    this.updateEnemyArrows(s);
    this.parryWindow = hasAdjacentThreat;
    this.aimTile = this.computeAim(s);
  }

  private computeAim(s: GameState): AimVm | null {
    if (s.ruleSet !== 'DEPTHS' || s.status !== 'IN_PROGRESS') return null;
    const dx = this.facing === 'LEFT' ? -1 : this.facing === 'RIGHT' ? 1 : 0;
    const dy = this.facing === 'UP' ? -1 : this.facing === 'DOWN' ? 1 : 0;
    const x = s.hero.position.x + dx;
    const y = s.hero.position.y + dy;
    if (x < 0 || y < 0 || x >= s.maze.width || y >= s.maze.height) return null;
    const targetEnemy = s.enemies.find(e => e.position.x === x && e.position.y === y);
    if (targetEnemy) {
      const hideStrikeKey = s.tutorialStep === 4 && (targetEnemy.staggered ?? 0) === 0;
      return { x, y, kind: 'enemy', label: hideStrikeKey ? '' : 'J' };
    }
    const cell = s.maze.cells[y][x];
    if (cell === 'RUBBLE' || cell === 'CRACKED_WALL') return { x, y, kind: 'rubble', label: 'J' };
    if (cell === 'WALL') return { x, y, kind: 'wall', label: '' };
    return { x, y, kind: 'open', label: '' };
  }

  // ------------------------------------------------------------------ on-screen HUD helpers
  pips(n: number, max: number): boolean[] { return Array.from({ length: Math.max(0, max) }, (_, i) => i < n); }
  icon(key: string, full: boolean): Record<string, string> { return this.sprite.style(key, { scale: 2, frame: full ? 0 : 1 }); }
  gunStyle(charges: number): Record<string, string> { return this.sprite.style(charges > 0 ? 'rift_gun' : 'rift_gun_empty', { scale: 2.5 }); }
  effectLabel(id: string): string {
    if (id === 'SUN_BLESSED') return 'Sun-Blessed';
    if (id === 'LAMP_GUTTER') return 'Lamp Gutter';
    if (id === 'REVEAL_ENEMIES') return 'Enemies Revealed';
    return id;
  }

  hasStunnedEnemy(s: GameState): boolean {
    return s.enemies.some(e => (e.staggered ?? 0) > 0);
  }

  hasRevealEnemies(s: GameState): boolean {
    return (s.hero.effects ?? []).some(e => e.id === 'REVEAL_ENEMIES');
  }

  anubisFrameSrc(): string {
    const frames = ['idle_0.png', 'idle_1.png', 'idle_2.png', 'idle_3.png', 'attack_0.png', 'idle_4.png', 'idle_5.png'];
    return `assets/game-menu/anubis/frames/${frames[this.propFrame % frames.length]}`;
  }

  specialTitle(s: GameState): string {
    switch (s.hero.characterId) {
      case 'badr': return 'Badr [H]: Jump 2 squares over falling rocks or holes';
      case 'ziad': return 'Ziad [H]: Place an obstacle behind you (4 turns)';
      case 'smasher': return 'Mohanad [H]: Spend 1 Rift charge to teleport to a random portal';
      case 'adham': return 'Adham [H]: Place a decoy that enemies prioritize (6 turns)';
      case 'omar': return 'Omar [H]: Break any wall with a pickaxe (cracked walls are free)';
      default: return 'Special Ability [H]';
    }
  }

  private startTutorialCompassIntro(): void {
    this.tutCompassTimeDone = false;
    this.tutCompassMoved = false;
    if (this.tutCompassTimer) clearTimeout(this.tutCompassTimer);
    this.tutCompassTimer = setTimeout(() => {
      this.tutCompassTimeDone = true;
      this.tutCompassTimer = null;
      this.cd.markForCheck();
    }, 2000);
  }

  tutorialGuide(s: GameState): { speech: string; task: string } | null {
    const step = s.tutorialStep;
    switch (step) {
      case 1: {
        if (!this.tutCompassIntroDone) {
          return {
            speech: 'Look at the glowing Compass in the top-right — it always points toward the EXIT (the ending of the level)!',
            task: 'Follow the Compass arrow to find the EXIT.'
          };
        }
        const hasRubble = s.maze.cells[6]?.[7] === 'RUBBLE';
        const hasCracked = s.maze.cells[6]?.[8] === 'CRACKED_WALL';
        const hasRockWarning = (s.hazards?.length ?? 0) > 0;
        const hasPickaxe = (s.hero.pickaxeCharges ?? 0) > 0;
        if (!hasPickaxe && hasCracked) {
          return {
            speech: 'Avoid the holes (Wells) along the path and grab the Pickaxe — you will need it for blocked walls ahead!',
            task: 'Avoid the hole and pick up the Pickaxe.'
          };
        }
        if (hasRockWarning) {
          return {
            speech: 'A falling rock is about to land ahead! Never step under a big shadow circle.',
            task: 'Stop and wait for the falling rock to hit the ground.'
          };
        }
        if (hasRubble) {
          return {
            speech: 'The falling rock left Rubble blocking your path! You can break rubble with a Strike.',
            task: 'Face the rubble and press J (Strike) to clear it.'
          };
        }
        if (hasCracked && this.mazeRender.getVisibility(8, 6, s) === 'lit') {
          return {
            speech: 'See the wall with cracks in it? Breakable walls always have cracks — smash it with your Pickaxe!',
            task: 'Face the cracked wall, press J to break it with your Pickaxe, then reach the EXIT.'
          };
        }
        if (!hasCracked) {
          return {
            speech: 'The way is open!',
            task: 'Step onto the EXIT to continue.'
          };
        }
        return {
          speech: 'Follow the direction of the Compass till we find the EXIT or a use for the Pickaxe we found!',
          task: 'Follow the Compass direction and keep moving ahead.'
        };
      }
      case 2: return {
        speech: 'You are surrounded by Sentinels! Step into the glowing Portal in front of you to teleport near the EXIT.',
        task: 'Move RIGHT into the Portal, then step onto the EXIT to escape!'
      };
      case 3: return {
        speech: 'A Sentinel blocks your path! Strike enemies directly in front of you to stagger and knock them back.',
        task: 'Face the Sentinel and press J (Strike) to knock it back.'
      };
      case 4: return {
        speech: 'When a Sentinel is adjacent, raise your guard to parry its blow — then finish it while it is stunned!',
        task: 'Press K (Parry) to stun the Sentinel, then press J (Strike) to slay it.'
      };
      case 5: return {
        speech: 'This Sentinel is 2 tiles away. Swing your pickaxe in place to pass a turn so it steps next to you!',
        task: 'Press J (Strike) on the empty tile to wait 1 turn, then press K (Parry) and J (Strike) to slay it.'
      };
      case 6: return {
        speech: 'Lapis Diamonds charge your Rift Gun. When surrounded, one shot fires bolts in all four directions!',
        task: 'Pick up the diamond in front of you, then press L to fire the Rift Gun.'
      };
      case 7: return {
        speech: 'See those glowing red eyes (••) in the darkness? A Sentinel is lurking just 1–2 tiles beyond your lamplight!',
        task: 'Move toward the red eyes until the Sentinel enters your light, then Parry [K] and Strike [J] to defeat it.'
      };
      case 8: return {
        speech: 'The Ankh grants temporary Sun-Blessing — letting you slay Sentinels on contact!',
        task: 'Pick up the Ankh and walk into the Sentinel to slay it.'
      };
      case 9: return {
        speech: 'Each hero has their own Special Ability (available after 5 turns). Press H to activate it!',
        task: 'Press H to activate Mohanad\'s Special Ability and complete the Tutorial.'
      };
      default: return null;
    }
  }

  /** The server only reports elapsed time at game end, so the live clock runs here and snaps to the server value on a win/loss. */
  private updateClock(s: GameState, fresh: boolean): void {
    const restarted = s.turnNumber === 0 && this.lastTurn > 0;
    this.lastTurn = s.turnNumber;
    if (fresh || restarted || !this.clockStart) { this.clockStart = Date.now(); }
    if (s.status !== 'IN_PROGRESS') {
      this.stopClock();
      this.elapsedLabel = this.fmt(s.score?.elapsedTimeMs ?? Date.now() - this.clockStart);
      return;
    }
    this.elapsedLabel = this.fmt(Date.now() - this.clockStart);
    if (!this.clockTimer) {
      this.clockTimer = setInterval(() => { this.elapsedLabel = this.fmt(Date.now() - this.clockStart); this.cd.markForCheck(); }, 1000);
    }
  }

  private stopClock(): void {
    if (this.clockTimer) { clearInterval(this.clockTimer); this.clockTimer = null; }
  }

  private fmt(ms: number): string {
    const t = Math.max(0, Math.floor(ms / 1000));
    const h = Math.floor(t / 3600), m = Math.floor((t % 3600) / 60), sec = t % 60;
    const mm = String(m).padStart(2, '0'), ss = String(sec).padStart(2, '0');
    return h > 0 ? `${h}:${mm}:${ss}` : `${mm}:${ss}`;
  }

  lifeSlots(s: GameState): boolean[] {
    return Array.from({ length: s.hero.maxLives }, (_, i) => i < s.hero.lives);
  }

  private showTitle(): void {
    this.titleVisible = true;
    if (this.titleTimer) clearTimeout(this.titleTimer);
    this.titleTimer = setTimeout(() => { this.titleVisible = false; this.cd.markForCheck(); }, 1500);
  }

  // ------------------------------------------------------------------ sizing + frame loop
  /**
   * Fill the whole tab: keep ~11 tile rows readable, then show as many extra columns as the screen's width allows
   * (the camera view widens instead of letterboxing). Very narrow/tall screens flip it: ~9 columns, extra rows.
   */
  private fit = (): void => {
    const frame = this.frameRef?.nativeElement;
    if (!frame) return;
    const availW = Math.max(240, frame.clientWidth);
    const availH = Math.max(240, frame.clientHeight);
    const rows0 = 11, minCols = 9;
    let k = Math.min(1.6, Math.max(0.3, availH / (rows0 * TILE)));
    let cols = Math.ceil(availW / (TILE * k));
    let rows = rows0;
    if (cols < minCols) {
      k = Math.max(0.3, availW / (minCols * TILE));
      cols = minCols;
      rows = Math.ceil(availH / (TILE * k));
    }
    this.camera.setView(cols, rows);
    this.scale = k;
    this.camera.scale = k;
    const vw = this.camera.viewWidthPx * k, vh = this.camera.viewHeightPx * k;
    this.offsetX = Math.round((availW - vw) / 2);     // negative when the last column is cropped, positive on tiny mazes
    this.offsetY = Math.round((availH - vh) / 2);
    this.camera.viewportEl = this.stageRef?.nativeElement ?? null;
    if (this.tiles.length) this.recomputeVisibleTiles();
    this.cd.markForCheck();
  };

  private frame(now: number): void {
    const dt = now - (this.last || now);
    this.last = now;
    if (!this.paused) this.quality.sample(dt);
    this.camera.update(dt);
    const tx = -this.camera.x + this.camera.shakeX, ty = -this.camera.y + this.camera.shakeY;
    const t = `translate(${tx}px, ${ty}px)`;
    if (this.worldRef) this.worldRef.nativeElement.style.transform = t;
    if (this.worldTopRef) this.worldTopRef.nativeElement.style.transform = t;
    if (!this.camera.viewportEl && this.stageRef) this.camera.viewportEl = this.stageRef.nativeElement;
    if (this.tiles.length && (Math.floor(this.camera.x / TILE) !== this.winC || Math.floor(this.camera.y / TILE) !== this.winR)) {
      this.zone.run(() => { this.recomputeVisibleTiles(); this.cd.markForCheck(); });   // once per tile crossed, not per frame
    }
    this.raf = requestAnimationFrame(n => this.frame(n));
  }

  trackTile = (_: number, t: TileVm) => t.i;
  trackEnt = (_: number, e: EntityVm) => e.key;
  tileCls(t: TileVm): string { return `tile t-${t.cell.toLowerCase().replace('_', '-')} vis-${t.vis}`; }
  entStyle(e: { x: number; y: number }): Record<string, string> { return this.pos(e.x, e.y); }
  isFlashing(id: string): boolean { return this.flashing.has(id); }
  heartsLeft(): number { return this.state?.hero.lives ?? 0; }
  stageLabel(mazeId: string): string { return stageOf(mazeId)?.label ?? 'Stage'; }
}
