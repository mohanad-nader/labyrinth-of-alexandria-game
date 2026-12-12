import { AfterViewInit, Component, ElementRef, Input, NgZone, OnChanges, OnDestroy, SimpleChanges, ViewChild } from '@angular/core';
import { FxTimelineService } from '../../services/fx-timeline.service';

interface AnubisAnim {
  frames: string[];
  fps: number;
  loop: boolean;
}

interface AnubisManifest {
  id: string;
  frameSize: [number, number];
  animations: Record<string, AnubisAnim>;
}

const ANUBIS_BASE = 'assets/game-menu/anubis/';
let manifestPromise: Promise<AnubisManifest | null> | null = null;
const imgCache = new Map<string, HTMLImageElement>();

function loadAnubisManifest(): Promise<AnubisManifest | null> {
  if (!manifestPromise) {
    manifestPromise = fetch(ANUBIS_BASE + 'anubis.json')
      .then(r => (r.ok ? (r.json() as Promise<AnubisManifest>) : null))
      .then(m => {
        if (m) {
          for (const a of Object.values(m.animations)) {
            for (const f of a.frames) {
              const url = ANUBIS_BASE + f;
              if (!imgCache.has(url)) {
                const img = new Image();
                img.src = url;
                imgCache.set(url, img);
              }
            }
          }
        }
        return m;
      })
      .catch(() => null);
  }
  return manifestPromise;
}

/**
 * Renders an HD 24-frame animated Legio Anubis Sentinel using assets/game-menu/anubis/anubis.json.
 */
@Component({
  selector: 'app-enemy-sprite',
  standalone: true,
  template: `<img #img class="anubis-img" alt="Guardian" draggable="false" />`,
  styles: [`
    :host { position: absolute; left: 50%; bottom: -2px; transform: translateX(-50%); width: 88px; height: 88px; pointer-events: none; display: block; }
    .anubis-img { width: 100%; height: 100%; object-fit: contain; image-rendering: auto; user-select: none; -webkit-user-drag: none; }
  `]
})
export class EnemySpriteComponent implements AfterViewInit, OnChanges, OnDestroy {
  @Input() staggered = false;
  @Input() adjacent = false;
  @Input() faceLeft = false;
  @Input() posKey = '';
  @ViewChild('img', { static: true }) imgRef!: ElementRef<HTMLImageElement>;

  private manifest: AnubisManifest | null = null;
  private raf = 0;
  private lastNow = 0;
  private clock = Math.random() * 600;
  private walkUntil = 0;
  private hurtStart = 0;
  private shownSrc = '';

  constructor(private fx: FxTimelineService, private zone: NgZone) {}

  ngAfterViewInit(): void {
    void loadAnubisManifest().then(m => { this.manifest = m; });
    this.zone.runOutsideAngular(() => { this.raf = requestAnimationFrame(t => this.frame(t)); });
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['posKey'] && !changes['posKey'].firstChange) {
      this.walkUntil = performance.now() + 200;
    }
    if (changes['staggered'] && this.staggered) {
      this.hurtStart = performance.now();
    }
  }

  ngOnDestroy(): void {
    cancelAnimationFrame(this.raf);
  }

  private frame(now: number): void {
    const dt = Math.min(64, now - (this.lastNow || now));
    this.lastNow = now;
    if (!this.fx.frozen) this.clock += dt;

    const m = this.manifest;
    if (m) {
      let animKey = 'idle';
      let elapsed = this.clock;
      if (this.staggered) {
        animKey = 'hurt';
        elapsed = now - (this.hurtStart || now);
      } else if (now < this.walkUntil) {
        animKey = 'walk';
      } else if (this.adjacent) {
        animKey = 'attack';
      }

      const anim = m.animations[animKey] ?? m.animations['idle'];
      if (anim && anim.frames.length > 0) {
        const rawIdx = Math.floor((Math.max(0, elapsed) / 1000) * (anim.fps || 6));
        const idx = anim.loop ? rawIdx % anim.frames.length : Math.min(anim.frames.length - 1, rawIdx);
        const src = ANUBIS_BASE + anim.frames[idx];
        const el = this.imgRef.nativeElement;
        if (src !== this.shownSrc) {
          el.src = src;
          this.shownSrc = src;
        }
        el.style.transform = `scaleX(${this.faceLeft ? -1 : 1})`;
      }
    }
    this.raf = requestAnimationFrame(t => this.frame(t));
  }
}
