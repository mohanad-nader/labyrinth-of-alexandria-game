import { AfterViewInit, Component, ElementRef, Input, NgZone, OnDestroy, ViewChild } from '@angular/core';
import { GameState } from '../../models/game-state.model';
import { CameraService, TILE } from '../../services/camera.service';
import { QualityService } from '../../services/quality.service';
import { MazeRenderService } from '../../services/maze-render.service';
import { ThemeService } from '../../services/theme.service';

export interface TorchSpot { x: number; y: number; }

/**
 * Light is the main character: one canvas over the board. Darkness is cut by the lamp circle, remembered cells keep a faint
 * glimmer, torches add additive glow, and the radius EASES (~300 ms) to the SERVER value. The client never decides the radius.
 */
@Component({
  selector: 'app-lighting-layer',
  standalone: true,
  template: `<canvas #c [attr.width]="width * res" [attr.height]="height * res" aria-hidden="true"></canvas>`,
  styles: [`:host { position: absolute; inset: 0; pointer-events: none; display: block; } canvas { width: 100%; height: 100%; display: block; }`]
})
export class LightingLayerComponent implements AfterViewInit, OnDestroy {
  @Input({ required: true }) state!: GameState;
  @Input() theme = 'CATACOMB';
  @Input() torches: TorchSpot[] = [];
  @Input() width = 960;
  @Input() height = 704;
  @ViewChild('c', { static: true }) canvasRef!: ElementRef<HTMLCanvasElement>;

  /** Darkness is soft gradients, so it is drawn at half resolution and stretched by CSS: 4x fewer pixels per frame. */
  get res(): number { return this.quality.lightRes; }
  // remembered-cell glimmer is painted ONCE into this world-sized canvas and blitted with the camera offset (was ~300 fillRects per frame)
  private memCanvas: HTMLCanvasElement | null = null;
  private memSig = '';
  radius = -1;                       // eased radius in tiles; -1 = not initialised
  private raf = 0;
  private last = 0;

  constructor(private camera: CameraService, private mazeRender: MazeRenderService, private themes: ThemeService, private zone: NgZone, private quality: QualityService) {}

  ngAfterViewInit(): void {
    this.zone.runOutsideAngular(() => { this.raf = requestAnimationFrame(t => this.frame(t)); });
  }

  ngOnDestroy(): void {
    cancelAnimationFrame(this.raf);
  }

  /** Radius easing, exposed for tests: ~300 ms to reach the server value. */
  static ease(current: number, target: number, dtMs: number): number {
    return current + (target - current) * Math.min(1, dtMs / 300);
  }

  private frame(now: number): void {
    const elapsed = now - (this.last || now);
    const minGap = this.quality.lightInterval;
    if (minGap ? elapsed >= minGap : (elapsed >= 32 || this.camera.isMoving)) {
      const dt = Math.min(64, elapsed);
      this.last = now;
      this.draw(now, dt);
    }
    this.raf = requestAnimationFrame(t => this.frame(t));
  }

  /** World-sized canvas of the explored cells; rebuilt only when the explored set grows or the game/maze changes. */
  private memory(state: GameState): HTMLCanvasElement | null {
    const sig = `${state.gameId}:${state.maze.width}x${state.maze.height}:${this.mazeRender.exploredCount(state.gameId)}`;
    if (sig === this.memSig && this.memCanvas) return this.memCanvas;
    const c = this.memCanvas ?? document.createElement('canvas');
    c.width = Math.ceil(state.maze.width * TILE * this.res);
    c.height = Math.ceil(state.maze.height * TILE * this.res);
    const m = c.getContext('2d');
    if (!m) return null;
    m.setTransform(this.res, 0, 0, this.res, 0, 0);
    m.clearRect(0, 0, c.width, c.height);
    m.fillStyle = 'rgba(0,0,0,0.32)';
    for (let y = 0; y < state.maze.height; y++) {
      for (let x = 0; x < state.maze.width; x++) {
        if (this.mazeRender.isExplored(state.gameId, x, y)) m.fillRect(x * TILE, y * TILE, TILE, TILE);
      }
    }
    this.memCanvas = c; this.memSig = sig;
    return c;
  }

  private draw(now: number, dt: number): void {
    const state = this.state;
    const canvas = this.canvasRef.nativeElement;
    const ctx = canvas.getContext('2d');
    if (!ctx || !state) return;
    const w = this.width, h = this.height;
    ctx.setTransform(this.res, 0, 0, this.res, 0, 0);
    ctx.globalCompositeOperation = 'source-over';
    ctx.clearRect(0, 0, w, h);
    if (this.mazeRender.flareMap || state.status !== 'IN_PROGRESS') return;     // flare map and finished games are fully lit

    const target = this.mazeRender.radius(state);                                // SERVER value; the client only eases it
    this.radius = this.radius < 0 ? target : LightingLayerComponent.ease(this.radius, target, dt);
    const tint = this.themes.tint(this.theme);

    const hero = this.camera.toView(this.camera.heroX / TILE, this.camera.heroY / TILE);
    const hx = hero.x + TILE / 2, hy = hero.y + TILE / 2;
    const flicker = 1 + (Math.sin(now / 90) + Math.sin(now / 37)) * 0.04;      // lamp flicker

    ctx.fillStyle = 'rgba(13,11,16,0.94)';                                      // darkness
    ctx.fillRect(0, 0, w, h);

    ctx.globalCompositeOperation = 'destination-out';
    // remembered cells keep a faint glimmer so the explored map never disappears completely
    const mem = this.memory(state);
    if (mem) {
      const o = this.camera.toView(0, 0);
      ctx.drawImage(mem, o.x, o.y, mem.width / this.res, mem.height / this.res);
    }
    // the lamp circle
    const rad = Math.max(0.6, (this.radius + 0.5)) * TILE * flicker;
    const g = ctx.createRadialGradient(hx, hy, 0, hx, hy, rad);
    g.addColorStop(0, 'rgba(0,0,0,1)');
    g.addColorStop(0.7, 'rgba(0,0,0,0.85)');
    g.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = g;
    ctx.fillRect(hx - rad, hy - rad, rad * 2, rad * 2);                        // outside the radius the gradient is transparent

    // Mohanad passive: reveal all enemies through fog of war before the next turn
    if ((state.hero.effects ?? []).some(e => e.id === 'REVEAL_ENEMIES')) {
      const eRad = 1.6 * TILE;
      for (const e of state.enemies) {
        const ep = this.camera.toView(e.position.x, e.position.y);
        const ex = ep.x + TILE / 2, ey = ep.y + TILE / 2;
        const eg = ctx.createRadialGradient(ex, ey, 0, ex, ey, eRad);
        eg.addColorStop(0, 'rgba(0,0,0,1)');
        eg.addColorStop(0.65, 'rgba(0,0,0,0.85)');
        eg.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.fillStyle = eg;
        ctx.fillRect(ex - eRad, ey - eRad, eRad * 2, eRad * 2);
      }
    }

    // torch glow: gentle additive bloom, smooth deterministic flicker, never washes out tiles
    if (this.quality.bloom) {
    ctx.globalCompositeOperation = 'lighter';
    const reach = this.radius + 1.5;
    for (const t of this.torches) {
      if (Math.abs(t.x - state.hero.position.x) + Math.abs(t.y - state.hero.position.y) > reach) continue;
      const p = this.camera.toView(t.x, t.y);
      const pulse = 1 + Math.sin(now / 150 + t.x * 1.7 + t.y * 2.3) * 0.06;
      const r = 1.65 * TILE * pulse;
      const tg = ctx.createRadialGradient(p.x + TILE / 2, p.y + TILE / 2, 0, p.x + TILE / 2, p.y + TILE / 2, r);
      tg.addColorStop(0, tint.replace(/[\d.]+\)$/, '0.16)'));
      tg.addColorStop(1, 'rgba(0,0,0,0)');
      ctx.fillStyle = tg;
      ctx.fillRect(p.x - r, p.y - r, r * 2 + TILE, r * 2 + TILE);
    }
    // subtle warm lamp bloom around the hero
    const lg = ctx.createRadialGradient(hx, hy, 0, hx, hy, rad * 0.85);
    lg.addColorStop(0, 'rgba(255,190,100,0.08)');
    lg.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = lg;
    ctx.fillRect(hx - rad, hy - rad, rad * 2, rad * 2);
    }

    ctx.globalCompositeOperation = 'source-over';
    if (this.radius < 2) {                                                      // tunnel vision: peripheral vignette tightens
      const v = ctx.createRadialGradient(w / 2, h / 2, Math.min(w, h) * 0.3, w / 2, h / 2, Math.max(w, h) * 0.75);
      v.addColorStop(0, 'rgba(0,0,0,0)'); v.addColorStop(1, 'rgba(0,0,0,0.45)');
      ctx.fillStyle = v; ctx.fillRect(0, 0, w, h);
    }
    if (state.hero.lives === 1) {                                               // low-lives heartbeat on the vignette
      const beat = Math.pow(Math.max(0, Math.sin(now / 420)), 6);
      const v = ctx.createRadialGradient(w / 2, h / 2, Math.min(w, h) * 0.35, w / 2, h / 2, Math.max(w, h) * 0.7);
      v.addColorStop(0, 'rgba(0,0,0,0)'); v.addColorStop(1, `rgba(150,10,20,${0.12 + 0.28 * beat})`);
      ctx.fillStyle = v; ctx.fillRect(0, 0, w, h);
    }
  }
}
