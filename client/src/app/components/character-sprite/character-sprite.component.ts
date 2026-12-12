import { AfterViewInit, Component, ElementRef, Input, NgZone, OnDestroy, ViewChild } from '@angular/core';
import { Subscription } from 'rxjs';
import { CharacterManifest, ResolvedAnimation } from '../../models/character.model';
import { Direction } from '../../models/enums';
import { CameraService, TILE } from '../../services/camera.service';
import { CharacterService } from '../../services/character.service';
import { FxTimelineService, HeroAnimRequest } from '../../services/fx-timeline.service';
import { SpriteService } from '../../services/sprite.service';

const DIR_NAME: Record<Direction, string> = { UP: 'up', DOWN: 'down', LEFT: 'left', RIGHT: 'right' };

/**
 * The hero. Frames are individual HD PNGs from the selected character, smooth-scaled (NOT pixelated), anchored bottom-centre on
 * the hero's tile. The frame index advances in requestAnimationFrame at the manifest fps and freezes during hit-stop.
 * Movement animation is driven by the camera (the authoritative state renders at once; this just performs it).
 */
@Component({
  selector: 'app-character-sprite',
  standalone: true,
  template: `
    <div class="holder" #holder>
      <img class="ghost" #g3 alt="" /><img class="ghost" #g2 alt="" /><img class="ghost" #g1 alt="" />
      <img class="body" #body alt="Explorer" />
      @if (manifest?.lantern) {
        <div class="flame spr" [style]="flameStyle"></div>
      }
    </div>`,
  styles: [`
    :host { position: absolute; left: 0; top: 0; width: 64px; height: 64px; pointer-events: none; display: block; will-change: transform; }
    .holder { position: absolute; left: 50%; bottom: 0; transform: translateX(-50%); }
    img { position: absolute; left: 0; bottom: 0; image-rendering: auto; user-select: none; -webkit-user-drag: none; }
    .ghost { display: none; }
    .flame { position: absolute; }
  `]
})
export class CharacterSpriteComponent implements AfterViewInit, OnDestroy {
  @Input() facing: Direction = 'DOWN';
  @ViewChild('holder', { static: true }) holder!: ElementRef<HTMLElement>;
  @ViewChild('body', { static: true }) body!: ElementRef<HTMLImageElement>;
  @ViewChild('g1', { static: true }) g1!: ElementRef<HTMLImageElement>;
  @ViewChild('g2', { static: true }) g2!: ElementRef<HTMLImageElement>;
  @ViewChild('g3', { static: true }) g3!: ElementRef<HTMLImageElement>;

  manifest: CharacterManifest | null = null;
  flameStyle: Record<string, string> = {};
  private raf = 0;
  private subs: Subscription[] = [];
  private override: { req: HeroAnimRequest; anim: ResolvedAnimation; start: number } | null = null;
  private cache = new Map<string, ResolvedAnimation>();
  private shownSrc = '';
  private lastFrame = 0;
  private clock = 0;
  private lastNow = 0;
  private imgCache = new Map<string, HTMLImageElement>();

  constructor(private characters: CharacterService, private fx: FxTimelineService, private camera: CameraService, private sprite: SpriteService, private zone: NgZone) {}

  ngAfterViewInit(): void {
    this.subs.push(
      this.characters.selected$.subscribe(id => void this.useCharacter(id)),
      this.fx.heroAnim$.subscribe(req => this.play(req))
    );
    this.zone.runOutsideAngular(() => { this.raf = requestAnimationFrame(t => this.frame(t)); });
  }

  ngOnDestroy(): void {
    cancelAnimationFrame(this.raf);
    this.subs.forEach(s => s.unsubscribe());
  }

  private async useCharacter(id: string): Promise<void> {
    try {
      const m = await this.characters.load(id);
      this.manifest = m;
      this.cache.clear();
      this.sizeTo(m);
      this.preload(m);
      if (m.lantern) {
        const s = this.sprite.style('lantern_flame', { scale: 3 });
        this.flameStyle = { ...s, left: `${m.lantern[0] * 100}%`, top: `${m.lantern[1] * 100}%` };
      }
    } catch {
      // roster missing: the hero simply stays invisible instead of crashing the board
    }
  }

  private sizeTo(m: CharacterManifest): void {
    const h = m.displayHeightTiles * TILE;
    const w = h * (m.frameSize[0] / m.frameSize[1]);
    this.holder.nativeElement.style.width = `${w}px`;
    this.holder.nativeElement.style.height = `${h}px`;
    for (const r of [this.body, this.g1, this.g2, this.g3]) {
      r.nativeElement.style.width = `${w}px`;
      r.nativeElement.style.height = `${h}px`;
    }
    this.holder.nativeElement.style.bottom = '-4px';
  }

  private preload(m: CharacterManifest): void {
    for (const a of Object.values(m.animations)) {
      for (const f of a.frames) {
        const url = `assets/characters/${m.id}/${f}`;
        if (!this.imgCache.has(url)) { const i = new Image(); i.src = url; this.imgCache.set(url, i); }
      }
    }
  }

  private resolve(name: string): ResolvedAnimation | null {
    if (!this.manifest) return null;
    let r = this.cache.get(name);
    if (!r) { r = this.characters.resolve(this.manifest, name); this.cache.set(name, r); }
    return r.frames.length ? r : null;
  }

  private play(req: HeroAnimRequest): void {
    if (req.name === 'walk') return;                       // walking is driven by camera.isMoving, not by the event
    const anim = this.resolve(req.name);
    if (!anim) return;
    this.override = { req, anim, start: performance.now() };
  }

  /** Name of the loop animation for the current facing. */
  private baseName(): string {
    return `${this.camera.isMoving ? 'walk' : 'idle'}_${DIR_NAME[this.facing]}`;
  }

  private frame(now: number): void {
    const dt = Math.min(64, now - (this.lastNow || now));
    this.lastNow = now;
    if (!this.fx.frozen) this.clock += dt;                 // hit-stop freezes every sprite clock

    let anim: ResolvedAnimation | null;
    let idx = 0;
    let flip = false;
    let isOverride = false;
    if (this.override && now - this.override.start < this.override.req.ms) {
      isOverride = true;
      anim = this.override.anim;
      const t = (now - this.override.start) / this.override.req.ms;
      idx = Math.min(anim.frames.length - 1, Math.floor(t * anim.frames.length));
      flip = anim.mirror !== (this.facing === 'LEFT');     // side-view art faces RIGHT; mirror for LEFT
      this.ghosts(this.override.req.name === 'dash');
    } else {
      this.override = null;
      this.ghosts(false);
      anim = this.resolve(this.baseName());
      if (anim) {
        idx = anim.fps && anim.frames.length > 1 ? Math.floor((this.clock / 1000) * anim.fps) % anim.frames.length : 0;
        flip = anim.mirror;
      }
    }
    if (!anim) { this.raf = requestAnimationFrame(t => this.frame(t)); return; }
    if (this.fx.frozen && isOverride) idx = this.lastFrame;   // hold the impact frame
    this.lastFrame = idx;

    const src = anim.frames[Math.min(idx, anim.frames.length - 1)];
    const img = this.body.nativeElement;
    if (src !== this.shownSrc) { img.src = src; this.shownSrc = src; }
    const bob = !isOverride && !this.camera.isMoving ? Math.sin(now / 520) * 1 : 0;      // idle breathing
    img.style.transform = `translateY(${bob}px) scaleX(${flip ? -1 : 1})`;

    // hero draw position is the camera's eased position (the lighting layer reads the same numbers)
    const host = this.holder.nativeElement.parentElement as HTMLElement;
    host.style.transform = `translate(${this.camera.heroX}px, ${this.camera.heroY}px)`;
    this.raf = requestAnimationFrame(t => this.frame(t));
  }

  /** Dash afterimages (alpha .5 / .3 / .15), trailing opposite to the facing direction. */
  private ghosts(on: boolean): void {
    const list = [this.g1, this.g2, this.g3];
    const dx = this.facing === 'LEFT' ? 1 : this.facing === 'RIGHT' ? -1 : 0;
    const dy = this.facing === 'UP' ? 1 : this.facing === 'DOWN' ? -1 : 0;
    list.forEach((r, i) => {
      const el = r.nativeElement;
      el.style.display = on ? 'block' : 'none';
      if (!on) return;
      el.src = this.body.nativeElement.src;
      el.style.opacity = String([0.5, 0.3, 0.15][i]);
      el.style.transform = `translate(${dx * (i + 1) * 14}px, ${dy * (i + 1) * 14}px) ${this.body.nativeElement.style.transform.includes('-1') ? 'scaleX(-1)' : ''}`;
    });
  }
}
