import { AfterViewInit, ChangeDetectorRef, Component, ElementRef, HostListener, NgZone, OnDestroy, ViewChild } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router } from '@angular/router';
import { StoryPanel, StoryScript } from '../../models/story.model';
import { CameraService } from '../../services/camera.service';
import { CharacterService } from '../../services/character.service';
import { FxTimelineService } from '../../services/fx-timeline.service';
import { INTRO_VERSION, StoryService } from '../../services/story.service';
import { prefersReducedMotion } from '../../util/reduced-motion';
import { LAYERS, LayerCtx } from './story-layers';

const W = 960, H = 540;
const TYPE_MS = 30;
const HOLD_ESC_MS = 600;

/**
 * The intro cutscene: six in-engine panels built from named layers, no video file. First run only (guard + flag in
 * StoryService); replayable from the menu with ?replay=1, which never touches the flag. Client only: the server never knows.
 */
@Component({
  selector: 'app-cutscene',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './cutscene.component.html',
  styleUrl: './cutscene.component.scss'
})
export class CutsceneComponent implements AfterViewInit, OnDestroy {
  @ViewChild('canvas', { static: true }) canvasRef!: ElementRef<HTMLCanvasElement>;

  script: StoryScript | null = null;
  index = 0;
  shown = '';                           // typewriter text
  fullText = '';
  fading = false;
  reduced = prefersReducedMotion();
  failed = false;

  private img: Record<string, HTMLImageElement | undefined> = {};
  private raf = 0;
  private panelStart = 0;
  private typeStart = 0;
  private escDown = 0;
  private replay = false;
  private next = '/';
  private shakeUntil = 0;
  private shakeAmp = 0;
  private done = false;

  constructor(
    private story: StoryService, private router: Router, route: ActivatedRoute, private zone: NgZone, private cd: ChangeDetectorRef,
    private fx: FxTimelineService, private camera: CameraService, private characters: CharacterService
  ) {
    const q = route.snapshot.queryParamMap;
    this.replay = q.get('replay') === '1';
    this.next = q.get('next') ?? '/';
    this.fx.shake$.subscribe(s => { this.shakeUntil = performance.now() + s.ms; this.shakeAmp = this.reduced ? 0 : s.amp; });
  }

  async ngAfterViewInit(): Promise<void> {
    this.camera.theme = 'CATACOMB';
    try {
      this.script = await this.story.loadScript('intro');
    } catch {
      this.failed = true;
      this.finish();                       // never trap the player behind a missing story file
      return;
    }
    this.load('tile_pharaonic', 'assets/tiles_hd/pharaonic/wall.png');
    this.load('tile_greek', 'assets/tiles_hd/greek/wall.png');
    this.load('tile_library', 'assets/tiles_hd/library/wall.png');
    void this.characters.load(this.characters.selected$.value).then(m => {
      const f = this.characters.frames(m, 'idle_down')[0];
      if (f) this.load('hero', f);
    }).catch(() => undefined);
    this.enter(0);
    this.zone.runOutsideAngular(() => { this.raf = requestAnimationFrame(t => this.frame(t)); });
  }

  ngOnDestroy(): void {
    cancelAnimationFrame(this.raf);
  }

  private load(key: string, src: string): void {
    const i = new Image();
    i.src = src;
    this.img[key] = i;
  }

  get panel(): StoryPanel | null {
    return this.script?.panels[this.index] ?? null;
  }

  get isLast(): boolean {
    return !!this.script && this.index >= this.script.panels.length - 1;
  }

  private enter(i: number): void {
    if (!this.script) return;
    this.index = i;
    const p = this.script.panels[i];
    this.panelStart = this.typeStart = performance.now();
    this.fullText = p.text.join('\n');
    this.shown = '';
    this.fading = true;
    setTimeout(() => { this.fading = false; this.cd.markForCheck(); }, this.reduced ? 400 : 250);
    for (const token of p.fx ?? []) {
      if (token.startsWith('shake:')) this.fx.shake$.next({ amp: Number(token.split(':')[1]) || 4, ms: 900 });
      else if (token === 'rocks' && !this.reduced) this.fx.overlay$.next('rocks');
    }
    this.cd.markForCheck();
  }

  /** Click / Space / Enter: finish the typewriter first, then go to the next panel. */
  advance(): void {
    if (this.done || !this.script) return;
    if (this.shown.length < this.fullText.length) { this.shown = this.fullText; this.cd.markForCheck(); return; }
    if (this.isLast) this.finish(); else this.enter(this.index + 1);
  }

  /** Skip button or held Esc: leave the whole cutscene. */
  skip(): void {
    this.finish();
  }

  @HostListener('document:keydown', ['$event'])
  onKeyDown(e: KeyboardEvent): void {
    if (e.key === ' ' || e.key === 'Enter') { e.preventDefault(); this.advance(); }
    else if (e.key === 'Escape' && !this.escDown) this.escDown = performance.now();
  }

  @HostListener('document:keyup', ['$event'])
  onKeyUp(e: KeyboardEvent): void {
    if (e.key === 'Escape') this.escDown = 0;
  }

  /** The "first run only" rule: the flag is saved on finish AND on skip, never on replay. */
  private finish(): void {
    if (this.done) return;
    this.done = true;
    cancelAnimationFrame(this.raf);
    if (!this.replay && !this.failed) this.story.markSeen('intro', INTRO_VERSION);
    void this.router.navigateByUrl(this.replay ? '/' : this.next);
  }

  private frame(now: number): void {
    if (this.done) return;
    const p = this.panel;
    if (p) {
      if (this.escDown && now - this.escDown > HOLD_ESC_MS) { this.zone.run(() => this.skip()); return; }
      const chars = Math.min(this.fullText.length, Math.floor((now - this.typeStart) / TYPE_MS));
      if (this.shown.length < this.fullText.length && chars > this.shown.length) {
        this.zone.run(() => { this.shown = this.fullText.slice(0, chars); });
      }
      const elapsed = now - this.panelStart;
      if (elapsed >= p.ms && this.shown.length >= this.fullText.length) { this.zone.run(() => this.advance()); }
      this.draw(p, elapsed, now);
    }
    this.raf = requestAnimationFrame(t => this.frame(t));
  }

  private draw(p: StoryPanel, elapsed: number, now: number): void {
    const ctx = this.canvasRef.nativeElement.getContext('2d');
    if (!ctx) return;
    const t = Math.min(1, elapsed / p.ms);
    ctx.save();
    ctx.fillStyle = '#05040a'; ctx.fillRect(0, 0, W, H);
    // camera: a linear pan/zoom over the panel's duration; reduced motion uses a still frame (cross-fade only)
    if (p.camera && !this.reduced) {
      const lerp = (a: number, b: number) => a + (b - a) * t;
      const z = lerp(p.camera.from[2], p.camera.to[2]);
      ctx.translate(W / 2 + lerp(p.camera.from[0], p.camera.to[0]), H / 2 + lerp(p.camera.from[1], p.camera.to[1]));
      ctx.scale(z, z); ctx.translate(-W / 2, -H / 2);
    }
    if (now < this.shakeUntil && this.shakeAmp) ctx.translate((Math.random() - 0.5) * this.shakeAmp * 2, (Math.random() - 0.5) * this.shakeAmp * 2);
    const lc: LayerCtx = { ctx, w: W, h: H, t, time: elapsed, img: this.img, reduced: this.reduced };
    for (const name of p.layers) LAYERS[name]?.(lc);
    ctx.restore();
  }
}
