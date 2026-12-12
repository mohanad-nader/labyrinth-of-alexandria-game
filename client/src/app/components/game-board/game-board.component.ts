import { AfterViewInit, ChangeDetectorRef, Component, ElementRef, HostListener, NgZone, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { Observable, Subscription } from 'rxjs';
import { ThemeProfile } from '../../data/theme-profile';
import { stageOf } from '../../data/campaign';
import { CellType, Direction } from '../../models/enums';
import { GameState } from '../../models/game-state.model';
import { CameraService, TILE } from '../../services/camera.service';
import { FxTimelineService } from '../../services/fx-timeline.service';
import { GameStateService } from '../../services/game-state.service';
import { HudService } from '../../services/hud.service';
import { KeyboardService } from '../../services/keyboard.service';
import { CellVisibility, MazeRenderService } from '../../services/maze-render.service';
import { SpriteService } from '../../services/sprite.service';
import { ThemeService } from '../../services/theme.service';
import { torchPhase } from '../../util/hash';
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
interface AimVm { x: number; y: number; kind: 'enemy' | 'rubble' | 'open' | 'wall'; label: string; }

const FOG_HIDDEN: CellVisibility = 'hidden';

@Component({
  selector: 'app-game-board',
  standalone: true,
  imports: [CommonModule, HudComponent, GameOverComponent, CharacterSpriteComponent, EnemySpriteComponent, LightingLayerComponent],
  templateUrl: './game-board.component.html',
  styleUrl: './game-board.component.scss'
})
export class GameBoardComponent implements OnInit, AfterViewInit, OnDestroy {
  @ViewChild('frame') frameRef?: ElementRef<HTMLElement>;
  @ViewChild('world') worldRef?: ElementRef<HTMLElement>;
  @ViewChild('worldTop') worldTopRef?: ElementRef<HTMLElement>;
  @ViewChild('stage') stageRef?: ElementRef<HTMLElement>;

  gameState$: Observable<GameState | null>;
  loadError$: Observable<string | null>;
  flashEffect$: Observable<'none' | 'damage' | 'portal' | 'gem'>;

  state: GameState | null = null;
  profile: ThemeProfile = this.themes.profile('CATACOMB');
  tiles: TileVm[] = [];
  torches: TorchSpot[] = [];
  gems: EntityVm[] = [];
  pickups: EntityVm[] = [];
  enemies: EntityVm[] = [];
  echoes: EntityVm[] = [];
  telegraphs: EntityVm[] = [];
  facing: Direction = 'DOWN';
  braced = false;
  parryWindow = false;
  aimTile: AimVm | null = null;
  scale = 1;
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
    private zone: NgZone
  ) {
    this.gameState$ = this.gameStateService.gameState;
    this.loadError$ = this.gameStateService.loadError;
    this.flashEffect$ = this.hudService.flashEffect;
  }

  ngOnInit(): void {
    void this.sprite.load();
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
    window.removeEventListener('resize', this.fit);
    this.keyboardSub?.unsubscribe();
    this.subs.forEach(s => s.unsubscribe());
    this.camera.viewportEl = null;
  }

  /** Any key dismisses the area title card. */
  @HostListener('document:keydown')
  onAnyKey(): void {
    if (this.titleVisible) { this.titleVisible = false; this.cd.markForCheck(); }
  }

  backToMenu(): void {
    void this.router.navigate(['/']);
  }

  // ------------------------------------------------------------------ state -> view models
  private onState(s: GameState | null): void {
    this.state = s;
    if (!s) return;
    const key = s.gameId + ':' + s.maze.id;
    const fresh = key !== this.mazeKey;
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
      this.camera.configure(s.maze.width, s.maze.height);
      this.buildTiles(s);
      this.camera.snapTo(s.hero.position.x, s.hero.position.y, this.facing);
      this.seenEnemies.clear();
      this.lastEnemyPos.clear();
      this.showTitle();
      setTimeout(() => this.fit(), 0);
    } else {
      this.camera.setHero(s.hero.position.x, s.hero.position.y, this.facing);
      this.refreshTerrain(s);
    }
    this.refreshVisibility(s);
    this.buildEntities(s);
    this.cd.markForCheck();
  }

  private buildTiles(s: GameState): void {
    const out: TileVm[] = [];
    const torches: TorchSpot[] = [];
    s.maze.cells.forEach((row, y) => row.forEach((cell, x) => out.push(this.tileVm(s, cell, x, y, y * s.maze.width + x, torches))));
    this.tiles = out;
    this.torches = torches;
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
    const w = s.maze.width;
    for (const t of this.tiles) {
      const now = s.maze.cells[t.y][t.x];
      if (now !== t.cell) {
        const nv = this.tileVm(s, now, t.x, t.y, t.i);
        t.cell = nv.cell; t.bg = nv.bg; t.torch = nv.torch; t.brazier = nv.brazier; t.label = nv.label;
      }
    }
    void w;
  }

  private refreshVisibility(s: GameState): void {
    for (const t of this.tiles) t.vis = this.mazeRender.getVisibility(t.x, t.y, s);
  }

  private pos(x: number, y: number): Record<string, string> {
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
    this.telegraphs = (s.hazards ?? []).map(h => ({
      key: `h${h.position.x},${h.position.y}`, x: h.position.x, y: h.position.y, cls: '', title: `Cave-in in ${h.turnsLeft} turn(s)!`,
      style: { ...this.sprite.style('telegraph', { scale: 4 }), '--turns': `'${h.turnsLeft}'` }
    }));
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
        } else if (dist === 1) {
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
      } else if (this.mazeRender.isEnemySoundEcho(x, y, s)) {
        echoes.push({ key: 'echo' + e.id, x, y, cls: '', title: 'Footsteps in the dark', style: {} });
      }
      this.lastEnemyPos.set(e.id, { x, y });
    }
    this.enemies = enemies;
    this.echoes = echoes;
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
    const hasEnemy = s.enemies.some(e => e.position.x === x && e.position.y === y);
    if (hasEnemy) return { x, y, kind: 'enemy', label: 'J' };
    const cell = s.maze.cells[y][x];
    if (cell === 'RUBBLE' || cell === 'CRACKED_WALL') return { x, y, kind: 'rubble', label: 'J' };
    if (cell === 'WALL') return { x, y, kind: 'wall', label: '' };
    return { x, y, kind: 'open', label: '' };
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
  private fit = (): void => {
    const frame = this.frameRef?.nativeElement;
    if (!frame) return;
    const host = frame.parentElement as HTMLElement;
    const availW = Math.max(240, host.clientWidth - 8);
    const availH = Math.max(240, window.innerHeight - 165);
    const k = Math.min(1.2, availW / this.camera.viewWidthPx, availH / this.camera.viewHeightPx);
    this.scale = Math.max(0.3, k);
    this.camera.scale = this.scale;
    this.camera.viewportEl = this.stageRef?.nativeElement ?? null;
    this.cd.markForCheck();
  };

  private frame(now: number): void {
    const dt = now - (this.last || now);
    this.last = now;
    this.camera.update(dt);
    const tx = -this.camera.x + this.camera.shakeX, ty = -this.camera.y + this.camera.shakeY;
    const t = `translate(${tx}px, ${ty}px)`;
    if (this.worldRef) this.worldRef.nativeElement.style.transform = t;
    if (this.worldTopRef) this.worldTopRef.nativeElement.style.transform = t;
    if (!this.camera.viewportEl && this.stageRef) this.camera.viewportEl = this.stageRef.nativeElement;
    this.raf = requestAnimationFrame(n => this.frame(n));
  }

  trackTile = (_: number, t: TileVm) => t.i;
  trackEnt = (_: number, e: EntityVm) => e.key;
  tileCls(t: TileVm): string { return `tile t-${t.cell.toLowerCase().replace('_', '-')} vis-${t.vis}`; }
  entStyle(e: EntityVm): Record<string, string> { return this.pos(e.x, e.y); }
  isFlashing(id: string): boolean { return this.flashing.has(id); }
  heartsLeft(): number { return this.state?.hero.lives ?? 0; }
  stageLabel(mazeId: string): string { return stageOf(mazeId)?.label ?? 'Stage'; }
}
