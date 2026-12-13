import { AfterViewInit, Component, ElementRef, NgZone, OnDestroy, ViewChild } from '@angular/core';
import { Subscription } from 'rxjs';
import { profileOf } from '../../data/theme-profile';
import { CameraService, TILE } from '../../services/camera.service';
import { FxTimelineService, HUD_GUN, OverlayCommand, SpawnRequest } from '../../services/fx-timeline.service';
import { QualityService } from '../../services/quality.service';
import { SpriteService } from '../../services/sprite.service';
import { prefersReducedMotion } from '../../util/reduced-motion';

interface ActiveSprite extends SpawnRequest { start: number; life: number; }
interface Rock { x: number; y: number; vy: number; size: 0 | 1 | 2; groundY: number; delay: number; spin: number; rot: number; }
interface Mote { x: number; y: number; vx: number; vy: number; life: number; age: number; r: number; rot: number; }

const GRAVITY = 0.0016;   // px per ms^2

/**
 * One full-window canvas above everything (pointer-events: none): action sprites, falling rocks, dust, red flash,
 * vignette pulse and per-theme ambient particles. It performs what FxTimelineService asks for and decides nothing.
 */
@Component({
  selector: 'app-fx-overlay',
  standalone: true,
  template: `<canvas #amb class="amb" aria-hidden="true"></canvas><canvas #c aria-hidden="true"></canvas>`,
  styles: [`canvas { position: fixed; inset: 0; width: 100vw; height: 100vh; pointer-events: none; z-index: 40; } canvas.amb { z-index: 39; }`]
})
export class FxOverlayComponent implements AfterViewInit, OnDestroy {
  @ViewChild('c', { static: true }) canvasRef!: ElementRef<HTMLCanvasElement>;
  /** Dust motes live on their own HALF-resolution canvas: it is redrawn at 30 fps, and every redraw is a full-canvas commit to the compositor. */
  @ViewChild('amb', { static: true }) ambRef!: ElementRef<HTMLCanvasElement>;
  private actx!: CanvasRenderingContext2D;
  private readonly ambRes = 0.5;
  private ambDirty = false;
  private bigDirty = false;

  private ctx!: CanvasRenderingContext2D;
  private raf = 0;
  private last = 0;
  private subs: Subscription[] = [];
  private sprites: ActiveSprite[] = [];
  private rocks: Rock[] = [];
  private motes: Mote[] = [];
  private moteBudget = 0;
  private dustStart = -1;
  private flashStart = -1;
  private pulseStart = -1;
  private debrisImgs = new Map<string, HTMLImageElement>();
  private dpr = 1;
  private rect: DOMRect | null = null;
  private rectEl: HTMLElement | null = null;
  private rectScale = 0;
  private rectAt = 0;
  private ambAcc = 0;

  constructor(private fx: FxTimelineService, private camera: CameraService, private sprite: SpriteService, private zone: NgZone, private quality: QualityService) {}

  ngAfterViewInit(): void {
    const canvas = this.canvasRef.nativeElement;
    this.ctx = canvas.getContext('2d')!;
    this.actx = this.ambRef.nativeElement.getContext('2d')!;
    this.resize();
    window.addEventListener('resize', this.onResize);
    this.subs.push(
      this.fx.spawn$.subscribe(s => this.addSprite(s)),
      this.fx.overlay$.subscribe(c => this.command(c))
    );
    void this.sprite.load();
    this.zone.runOutsideAngular(() => { this.raf = requestAnimationFrame(t => this.loop(t)); });
  }

  ngOnDestroy(): void {
    cancelAnimationFrame(this.raf);
    window.removeEventListener('resize', this.onResize);
    this.subs.forEach(s => s.unsubscribe());
  }

  private onResize = () => this.resize();

  private resize(): void {
    const c = this.canvasRef.nativeElement;
    this.dpr = 1;
    c.width = window.innerWidth;
    c.height = window.innerHeight;
    const a = this.ambRef.nativeElement;
    a.width = Math.ceil(window.innerWidth * this.ambRes);
    a.height = Math.ceil(window.innerHeight * this.ambRes);
    this.ambDirty = false; this.bigDirty = false;
  }

  // ---------------------------------------------------------------- commands
  private addSprite(s: SpawnRequest): void {
    const a = this.sprite.anim(s.key);
    const natural = a && a.fps ? (a.frames / a.fps) * 1000 : 300;
    const life = s.ms ?? (a && !a.loop ? natural : 400);
    this.sprites.push({ ...s, start: performance.now(), life });
  }

  private command(c: OverlayCommand): void {
    const now = performance.now();
    const reduced = prefersReducedMotion();
    switch (c) {
      case 'dust': this.dustStart = now; break;
      case 'flashRed': if (!reduced) this.flashStart = now; break;       // reduced motion: no red flicker
      case 'vignettePulse': this.pulseStart = now; break;
      case 'rocks': if (!reduced) this.spawnRocks(); break;
      case 'desat': break;                                                // handled by the board (filter on the stage)
    }
  }

  private spawnRocks(): void {
    const w = window.innerWidth, h = window.innerHeight;
    for (let i = 0; i < 40; i++) {
      this.rocks.push({
        x: Math.random() * w, y: -TILE, vy: 0,
        size: Math.floor(Math.random() * 3) as 0 | 1 | 2,
        groundY: h * (0.35 + Math.random() * 0.62),
        delay: Math.random() * 400, spin: (Math.random() - 0.5) * 0.01, rot: Math.random() * 6
      });
    }
  }

  private debris(size: 0 | 1 | 2): HTMLImageElement {
    const d = profileOf(this.camera.theme).debris;
    const url = size === 0 ? d.small : size === 1 ? d.medium : d.large;
    let img = this.debrisImgs.get(url);
    if (!img) { img = new Image(); img.src = url; this.debrisImgs.set(url, img); }
    return img;
  }

  // ---------------------------------------------------------------- frame loop
  /** getBoundingClientRect forces layout; the board only moves on resize/fit, so refresh it a few times a second instead of per call. */
  private boardRect(now: number): DOMRect | null {
    const el = this.camera.viewportEl;
    if (!el) { this.rect = null; this.rectEl = null; return null; }
    if (!this.rect || el !== this.rectEl || this.camera.scale !== this.rectScale || now - this.rectAt > 250) {
      this.rect = el.getBoundingClientRect(); this.rectEl = el; this.rectScale = this.camera.scale; this.rectAt = now;
    }
    return this.rect;
  }

  private loop(now: number): void {
    const dt = Math.min(50, now - (this.last || now));
    this.last = now;
    this.ambAcc += dt;
    const active = this.sprites.length > 0 || this.rocks.length > 0 || this.dustStart >= 0 || this.flashStart >= 0 || this.pulseStart >= 0;

    // big canvas: only touched while an effect is playing (+ one final clear). An untouched canvas costs the compositor nothing.
    if (active || this.bigDirty) {
      const ctx = this.ctx;
      ctx.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
      ctx.clearRect(0, 0, window.innerWidth, window.innerHeight);
      if (active) {
        this.drawSprites(ctx, now);
        this.drawRocks(ctx, dt, now);
        this.drawScreenFx(ctx, now);
      }
      this.bigDirty = active;
    }

    // ambient dust: small canvas, 30 fps, only while a board is on screen
    if (this.camera.viewportEl && this.quality.ambient) {
      if (this.ambAcc >= 33) {
        const a = this.actx, r = this.ambRes;
        a.setTransform(r, 0, 0, r, 0, 0);
        a.clearRect(0, 0, window.innerWidth, window.innerHeight);
        this.drawAmbient(a, Math.min(100, this.ambAcc), now);
        this.ambAcc = 0; this.ambDirty = true;
      }
    } else if (this.ambDirty) {
      this.actx.setTransform(1, 0, 0, 1, 0, 0);
      this.actx.clearRect(0, 0, this.ambRef.nativeElement.width, this.ambRef.nativeElement.height);
      this.motes.length = 0; this.ambDirty = false; this.ambAcc = 0;
    }
    this.raf = requestAnimationFrame(t => this.loop(t));
  }

  /** Tile coordinates -> page pixels, or null when the board is not on screen. */
  private toPage(tx: number, ty: number): { x: number; y: number } | null {
    const r = this.boardRect(performance.now());
    if (!r) return null;
    const k = this.camera.scale;
    return { x: r.left + (tx * TILE - this.camera.x + this.camera.shakeX) * k, y: r.top + (ty * TILE - this.camera.y + this.camera.shakeY) * k };
  }

  private hudGun(): { x: number; y: number } | null {
    const el = this.fx.anchor('hudGun');
    if (!el) return null;
    const r = el.getBoundingClientRect();
    return { x: r.left + r.width / 2 - 32 * this.camera.scale, y: r.top + r.height / 2 - 32 * this.camera.scale };
  }

  private drawSprites(ctx: CanvasRenderingContext2D, now: number): void {
    const k = this.camera.scale;
    this.sprites = this.sprites.filter(s => now - s.start < s.life);
    for (const s of this.sprites) {
      const t = Math.min(1, (now - s.start) / s.life);
      const src = this.toPage(s.x, s.y);
      if (!src) continue;
      let pos = src;
      if (s.toX !== undefined && s.toY !== undefined) {
        const dst = s.toX === HUD_GUN.x && s.toY === HUD_GUN.y ? this.hudGun() : this.toPage(s.toX, s.toY);
        if (dst) {
          const e = 1 - Math.pow(1 - t, 2);
          pos = { x: src.x + (dst.x - src.x) * e, y: src.y + (dst.y - src.y) * e - Math.sin(t * Math.PI) * 14 * k };
        }
      }
      const frame = s.key === 'rock' ? Math.floor((s.start % 3)) : this.sprite.frameAt(s.key, now - s.start);
      const alpha = t > 0.7 ? 1 - (t - 0.7) / 0.3 : 1;
      this.sprite.draw(ctx, s.key, frame, pos.x, pos.y, 4 * k, s.rot ?? 0, alpha);
    }
  }

  private drawRocks(ctx: CanvasRenderingContext2D, dt: number, now: number): void {
    if (!this.rocks.length) return;
    const px = (n: number) => [24, 40, 60][n];
    for (const r of this.rocks) {
      if (r.delay > 0) { r.delay -= dt; continue; }
      r.vy += GRAVITY * dt;
      r.y += r.vy * dt;
      r.rot += r.spin * dt;
      const near = Math.max(0, Math.min(1, (r.y + TILE) / (r.groundY + TILE)));
      ctx.fillStyle = `rgba(0,0,0,${0.15 + 0.35 * near})`;                     // shadow ellipse grows as the rock nears the ground
      ctx.beginPath();
      ctx.ellipse(r.x, r.groundY + 8, px(r.size) * (0.2 + 0.5 * near), px(r.size) * 0.12 * (0.4 + near), 0, 0, Math.PI * 2);
      ctx.fill();
      const img = this.debris(r.size);
      if (img.complete && img.naturalWidth) {
        ctx.save();
        ctx.translate(r.x, r.y);
        ctx.rotate(r.rot);
        ctx.drawImage(img, -px(r.size) / 2, -px(r.size) / 2, px(r.size), px(r.size));
        ctx.restore();
      }
    }
    this.rocks = this.rocks.filter(r => r.y < r.groundY || r.delay > 0);
    void now;
  }

  private drawScreenFx(ctx: CanvasRenderingContext2D, now: number): void {
    const w = window.innerWidth, h = window.innerHeight;
    if (this.dustStart >= 0) {
      const t = (now - this.dustStart) / 420;
      if (t >= 1) this.dustStart = -1;
      else { ctx.fillStyle = `rgba(180,170,150,${0.16 * (1 - t)})`; ctx.fillRect(0, 0, w, h); }
    }
    if (this.flashStart >= 0) {
      const t = (now - this.flashStart) / 220;                            // the spec's red flash
      if (t >= 1) this.flashStart = -1;
      else { ctx.fillStyle = `rgba(217,56,58,${0.5 * (1 - t)})`; ctx.fillRect(0, 0, w, h); }
    }
    if (this.pulseStart >= 0) {
      const t = (now - this.pulseStart) / 300;
      if (t >= 1) this.pulseStart = -1;
      else {
        const a = Math.sin(t * Math.PI) * 0.55;
        const g = ctx.createRadialGradient(w / 2, h / 2, Math.min(w, h) * 0.25, w / 2, h / 2, Math.max(w, h) * 0.7);
        g.addColorStop(0, 'rgba(0,0,0,0)'); g.addColorStop(1, `rgba(20,0,0,${a})`);
        ctx.fillStyle = g; ctx.fillRect(0, 0, w, h);
      }
    }
  }

  // ---------------------------------------------------------------- ambient particles (presentation-only randomness)
  private drawAmbient(ctx: CanvasRenderingContext2D, dt: number, now: number): void {
    const el = this.camera.viewportEl;
    if (!el || prefersReducedMotion()) { this.motes.length = 0; return; }
    const r = this.boardRect(now)!;
    const p = profileOf(this.camera.theme).particles;
    this.moteBudget += (p.rate * dt) / 1000 * 3;
    while (this.moteBudget >= 1 && this.motes.length < 28) {
      this.moteBudget -= 1;
      const x = r.left + Math.random() * r.width;
      const base: Mote = { x, y: r.top + Math.random() * r.height, vx: 0, vy: 0, life: 3000 + Math.random() * 3000, age: 0, r: 1 + Math.random() * 1.5, rot: Math.random() * 6 };
      if (p.kind === 'drip') { base.y = r.top; base.vy = 0.12; base.life = 1800; }
      if (p.kind === 'sand') { base.x = r.left; base.vx = 0.05 + Math.random() * 0.08; base.vy = (Math.random() - 0.3) * 0.01; }
      if (p.kind === 'motes') { base.vy = -0.01 - Math.random() * 0.012; base.vx = (Math.random() - 0.5) * 0.01; }
      if (p.kind === 'pages') { base.y = r.top; base.vy = 0.02 + Math.random() * 0.02; base.vx = (Math.random() - 0.5) * 0.03; base.r = 3; }
      this.motes.push(base);
    }
    this.motes = this.motes.filter(m => (m.age += dt) < m.life);
    for (const m of this.motes) {
      m.x += m.vx * dt; m.y += m.vy * dt; m.rot += 0.002 * dt;
      const fade = Math.min(1, m.age / 400, (m.life - m.age) / 400);
      if (m.x < r.left || m.x > r.right || m.y < r.top || m.y > r.bottom) continue;
      if (p.kind === 'drip') { ctx.fillStyle = `rgba(150,200,255,${0.5 * fade})`; ctx.fillRect(m.x, m.y, 1.5, 6); }
      else if (p.kind === 'sand') { ctx.fillStyle = `rgba(230,200,140,${0.45 * fade})`; ctx.fillRect(m.x, m.y, m.r, m.r); }
      else if (p.kind === 'motes') { ctx.fillStyle = `rgba(255,248,220,${0.35 * fade})`; ctx.beginPath(); ctx.arc(m.x, m.y, m.r, 0, Math.PI * 2); ctx.fill(); }
      else { ctx.save(); ctx.translate(m.x, m.y); ctx.rotate(m.rot); ctx.fillStyle = `rgba(232,220,184,${0.6 * fade})`; ctx.fillRect(-m.r, -m.r * 1.3, m.r * 2, m.r * 2.6); ctx.restore(); }
    }
  }
}
