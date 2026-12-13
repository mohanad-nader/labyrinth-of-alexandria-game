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
    <div class="facing-arrow" [attr.data-dir]="facing" aria-hidden="true"></div>
    @if (braced) { <div class="parry-aura" aria-hidden="true"></div> }
    <div class="holder" #holder [style.filter]="manifest?.tint || null">
      <img class="ghost" #g3 alt="" /><img class="ghost" #g2 alt="" /><img class="ghost" #g1 alt="" />
      <img class="body" #body alt="Explorer" />
      @if (manifest?.lantern) {
        <div class="flame spr" [style]="flameStyle"></div>
      }
    </div>`,
  styles: [`
    :host { position: absolute; left: 0; top: 0; width: 64px; height: 64px; pointer-events: none; display: block; will-change: transform; z-index: 5; }
    .holder { position: absolute; left: 50%; bottom: 0; transform: translateX(-50%); }
    img { position: absolute; left: 0; bottom: 0; image-rendering: auto; user-select: none; -webkit-user-drag: none; }
    .ghost { display: none; }
    .flame { position: absolute; }
    .facing-arrow { position: absolute; width: 0; height: 0; border: 6px solid transparent; filter: drop-shadow(0 0 4px rgba(255, 196, 64, 0.9)); transition: all 90ms ease; }
    .facing-arrow[data-dir="UP"]    { left: 50%; top: -2px; transform: translateX(-50%); border-bottom-color: #ffd166; border-top-width: 0; }
    .facing-arrow[data-dir="DOWN"]  { left: 50%; bottom: -2px; transform: translateX(-50%); border-top-color: #ffd166; border-bottom-width: 0; }
    .facing-arrow[data-dir="LEFT"]  { top: 50%; left: -2px; transform: translateY(-50%); border-right-color: #ffd166; border-left-width: 0; }
    .facing-arrow[data-dir="RIGHT"] { top: 50%; right: -2px; transform: translateY(-50%); border-left-color: #ffd166; border-right-width: 0; }
    .parry-aura { position: absolute; inset: -4px; border-radius: 50%; border: 2px solid #ffd166; box-shadow: 0 0 16px rgba(255, 209, 102, 0.75), inset 0 0 12px rgba(255, 209, 102, 0.35); animation: parryPulse 0.6s ease-in-out infinite alternate; pointer-events: none; }
    @keyframes parryPulse { from { transform: scale(0.95); opacity: 0.75; } to { transform: scale(1.06); opacity: 1; } }
  `]
})
export class CharacterSpriteComponent implements AfterViewInit, OnDestroy {
  @Input() facing: Direction = 'DOWN';
  @Input() braced = false;
  @Input() set forceCharacterId(id: string | undefined) {
    this.forcedId = id;
    if (id) void this.useCharacter(id);
  }
  private forcedId?: string;
  @ViewChild('holder', { static: true }) holder!: ElementRef<HTMLElement>;
  @ViewChild('body', { static: true }) body!: ElementRef<HTMLImageElement>;
  @ViewChild('g1', { static: true }) g1!: ElementRef<HTMLImageElement>;
  @ViewChild('g2', { static: true }) g2!: ElementRef<HTMLImageElement>;
  @ViewChild('g3', { static: true }) g3!: ElementRef<HTMLImageElement>;

  manifest: CharacterManifest | null = null;
  flameStyle: Record<string, string> = {};
  private raf = 0;
  private subs: Subscription[] = [];
  private override: { req: HeroAnimRequest; anim: ResolvedAnimation; start: number; queue?: string[] } | null = null;
  private cache = new Map<string, ResolvedAnimation>();
  private shownSrc = '';
  private lastFrame = 0;
  private clock = 0;
  private lastNow = 0;
  private imgCache = new Map<string, HTMLImageElement>();
  private fidgetState: { loopsLeft: number; activeFidget: string | null; fidgetStart: number; lastLoopIdx: number } = {
    loopsLeft: 2, activeFidget: null, fidgetStart: 0, lastLoopIdx: -1
  };

  constructor(private characters: CharacterService, private fx: FxTimelineService, private camera: CameraService, private sprite: SpriteService, private zone: NgZone) {}

  ngAfterViewInit(): void {
    this.subs.push(
      this.characters.selected$.subscribe(id => {
        if (!this.forcedId) void this.useCharacter(id);
      }),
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
    if (m.props?.animations) {
      for (const a of Object.values(m.props.animations)) {
        for (const f of a.frames) {
          const url = `assets/characters/${m.id}/${f}`;
          if (!this.imgCache.has(url)) { const i = new Image(); i.src = url; this.imgCache.set(url, i); }
        }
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
    if (req.name === 'special' && this.manifest?.special?.sequence?.length) {
      const seq = this.manifest.special.sequence;
      const anim = this.thinFrames(this.resolve(seq[0]));
      if (!anim) return;
      const perMs = Math.max(220, Math.floor(req.ms / seq.length));
      this.override = { req: { ...req, ms: perMs }, anim, start: performance.now(), queue: seq.slice(1) };
      return;
    }
    const key = req.name === 'walk' ? `walk_${DIR_NAME[(req.dir as Direction) || this.facing]}` : req.name;
    const anim = this.resolve(key);
    if (!anim) return;
    const ms = req.name === 'walk' ? Math.max(req.ms, 170) : req.ms;
    this.override = { req: { ...req, ms }, anim, start: performance.now() };
  }

  private thinFrames(anim: ResolvedAnimation | null): ResolvedAnimation | null {
    if (!anim || anim.frames.length <= 4) return anim;
    return { ...anim, frames: anim.frames.filter((_, i) => i % 2 === 0) };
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
    if (this.override && now - this.override.start >= this.override.req.ms && this.override.queue?.length) {
      const nextName = this.override.queue[0];
      const nextAnim = this.thinFrames(this.resolve(nextName));
      if (nextAnim) {
        this.override = { ...this.override, anim: nextAnim, start: now, queue: this.override.queue.slice(1) };
      } else {
        this.override = null;
      }
    }
    if (this.override && now - this.override.start < this.override.req.ms) {
      isOverride = true;
      anim = this.override.anim;
      const t = (now - this.override.start) / this.override.req.ms;
      idx = Math.min(anim.frames.length - 1, Math.floor(t * anim.frames.length));
      if (this.override.req.name === 'walk') {
        flip = anim.mirror;
      } else {
        flip = anim.mirror !== (this.facing === 'LEFT');     // side-view art faces RIGHT; mirror for LEFT
      }
      this.ghosts(this.override.req.name === 'dash');
    } else {
      this.override = null;
      this.ghosts(false);
      const base = this.baseName();
      if (base === 'idle_down' && this.manifest?.idle?.fidgets?.length) {
        if (this.fidgetState.activeFidget) {
          anim = this.resolve(this.fidgetState.activeFidget);
          const effFps = anim && anim.fps ? anim.fps * 0.7 : 0;
          const durMs = anim && effFps ? (anim.frames.length / effFps) * 1000 : 1100;
          const elapsed = now - this.fidgetState.fidgetStart;
          if (!anim || elapsed >= durMs) {
            this.fidgetState.activeFidget = null;
            const [minL, maxL] = this.manifest.idle.mainLoopsBeforeFidget ?? [2, 3];
            this.fidgetState.loopsLeft = minL + Math.floor(Math.random() * (maxL - minL + 1));
            anim = this.resolve(base);
          } else {
            idx = Math.min(anim.frames.length - 1, Math.floor((elapsed / durMs) * anim.frames.length));
            flip = anim.mirror;
          }
        } else {
          anim = this.resolve(base);
          if (anim) {
            const effFps = anim.fps ? anim.fps * 0.7 : 0;
            const totalFrames = effFps && anim.frames.length > 1 ? Math.floor((this.clock / 1000) * effFps) : 0;
            const loopIdx = anim.frames.length > 1 ? Math.floor(totalFrames / anim.frames.length) : 0;
            idx = totalFrames % anim.frames.length;
            flip = anim.mirror;
            if (loopIdx !== this.fidgetState.lastLoopIdx) {
              this.fidgetState.lastLoopIdx = loopIdx;
              this.fidgetState.loopsLeft--;
              if (this.fidgetState.loopsLeft <= 0) {
                const fids = this.manifest.idle.fidgets;
                this.fidgetState.activeFidget = fids[Math.floor(Math.random() * fids.length)];
                this.fidgetState.fidgetStart = now;
              }
            }
          }
        }
      } else {
        this.fidgetState.activeFidget = null;
        anim = this.resolve(base);
        if (anim) {
          const effFps = anim.fps ? anim.fps * 0.7 : 0;
          idx = effFps && anim.frames.length > 1 ? Math.floor((this.clock / 1000) * effFps) % anim.frames.length : 0;
          flip = anim.mirror;
        }
      }
    }
    if (!anim) { this.raf = requestAnimationFrame(t => this.frame(t)); return; }
    if (this.fx.frozen && isOverride) idx = this.lastFrame;   // hold the impact frame
    this.lastFrame = idx;

    const src = anim.frames[Math.min(idx, anim.frames.length - 1)];
    const img = this.body.nativeElement;
    if (src !== this.shownSrc) { img.src = src; this.shownSrc = src; }
    let ox = 0;
    let oy = !isOverride && !this.camera.isMoving ? Math.sin(now / 520) * 1 : 0;
    if (isOverride && this.override?.req.name === 'walk') {
      const t = (now - this.override.start) / this.override.req.ms;
      oy = -Math.sin(t * Math.PI) * 5;
    } else if (isOverride && this.override?.req.name === 'strike') {
      const t = (now - this.override.start) / this.override.req.ms;
      const lunge = Math.sin(t * Math.PI) * 9;
      ox = this.facing === 'LEFT' ? -lunge : this.facing === 'RIGHT' ? lunge : 0;
      oy = this.facing === 'UP' ? -lunge : this.facing === 'DOWN' ? lunge : 0;
    }
    img.style.transform = `translate(${ox}px, ${oy}px) scaleX(${flip ? -1 : 1})`;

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
