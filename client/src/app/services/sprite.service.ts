import { Injectable } from '@angular/core';
import { BehaviorSubject } from 'rxjs';

export interface AtlasAnim {
  row: number;
  frames: number;
  fps: number;
  loop: boolean;
}

export interface Atlas {
  tile: number;
  sheetWidth?: number;
  sheetHeight?: number;
  anims: Record<string, AtlasAnim>;
}

export interface SpriteStyleOptions {
  scale?: number;
  phase?: number;      // seconds, negative animation-delay so torches never flicker in unison
  frame?: number;      // for static strips and variants (fps 0)
}

export const ATLAS_IMAGE = 'assets/sprites/labyrinth_atlas.png';
export const ATLAS_JSON = 'assets/sprites/atlas.json';

/**
 * Presentation only: knows where each animation lives in the 16 px atlas and how to draw it.
 * DOM sprites animate with CSS steps(); canvas layers use frameAt() + draw().
 */
@Injectable({ providedIn: 'root' })
export class SpriteService {
  atlas: Atlas = { tile: 16, anims: {} };
  image: HTMLImageElement | null = null;
  private readonly ready$ = new BehaviorSubject<boolean>(false);
  readonly ready = this.ready$.asObservable();

  /** Loads atlas.json and the PNG once. Safe to call several times. */
  async load(): Promise<void> {
    if (this.ready$.value) return;
    try {
      const res = await fetch(ATLAS_JSON);
      this.atlas = (await res.json()) as Atlas;
      this.image = await this.loadImage(ATLAS_IMAGE);
    } catch (e) {
      console.warn('Sprite atlas failed to load; sprites will not render.', e);
    }
    this.ready$.next(true);
  }

  /** Test seam and offline fallback. */
  setAtlas(atlas: Atlas): void {
    this.atlas = atlas;
    this.ready$.next(true);
  }

  has(key: string): boolean {
    return !!this.atlas.anims[key];
  }

  anim(key: string): AtlasAnim | undefined {
    return this.atlas.anims[key];
  }

  /** CSS for a DOM sprite. The element is 16x16 and scaled (default x3); position it with a wrapper. */
  style(key: string, opts: SpriteStyleOptions = {}): Record<string, string> {
    const a = this.atlas.anims[key];
    if (!a) return { display: 'none' };
    const s = opts.scale ?? 3;
    const base: Record<string, string> = {
      width: '16px',
      height: '16px',
      transform: `scale(${s})`,
      transformOrigin: '0 0',
      imageRendering: this.atlas.tile > 16 ? 'auto' : 'pixelated',
      ...(this.atlas.tile > 16 && this.atlas.sheetWidth
        ? { backgroundSize: `${this.atlas.sheetWidth * 16 / this.atlas.tile}px ${(this.atlas.sheetHeight ?? 0) * 16 / this.atlas.tile}px` }
        : {}),
      backgroundImage: `url(${ATLAS_IMAGE})`,
      backgroundRepeat: 'no-repeat',
      backgroundPositionY: `-${a.row * 16}px`
    };
    if (!a.fps) {
      return { ...base, backgroundPositionX: `-${(opts.frame ?? 0) * 16}px` };   // static strip or variants
    }
    return {
      ...base,
      animation: `spr-${a.frames} ${a.frames / a.fps}s steps(${a.frames}) ${a.loop ? 'infinite' : '1 forwards'}`,
      animationDelay: `-${opts.phase ?? 0}s`
    };
  }

  /** Frame index of an animation at a time offset (ms). Non-looping animations hold their last frame. */
  frameAt(key: string, elapsedMs: number): number {
    const a = this.atlas.anims[key];
    if (!a || !a.fps || a.frames <= 1) return 0;
    const f = Math.floor((elapsedMs / 1000) * a.fps);
    return a.loop ? f % a.frames : Math.min(a.frames - 1, f);
  }

  /** Canvas draw of one atlas frame at pixel position (dx, dy), size = 16 * scale. Optional rotation about the centre. */
  draw(ctx: CanvasRenderingContext2D, key: string, frame: number, dx: number, dy: number, scale = 4, rot = 0, alpha = 1): void {
    const a = this.atlas.anims[key];
    if (!a || !this.image) return;
    const size = 16 * scale;
    ctx.save();
    ctx.globalAlpha = alpha;
    const T = this.atlas.tile || 16;           // source cell (16 placeholder, 64 HD); destination stays 16*scale
    ctx.imageSmoothingEnabled = T > 16;
    if (rot) {
      ctx.translate(dx + size / 2, dy + size / 2);
      ctx.rotate(rot);
      ctx.drawImage(this.image, frame * T, a.row * T, T, T, -size / 2, -size / 2, size, size);
    } else {
      ctx.drawImage(this.image, frame * T, a.row * T, T, T, dx, dy, size, size);
    }
    ctx.restore();
  }

  private loadImage(src: string): Promise<HTMLImageElement> {
    return new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => resolve(img);
      img.onerror = () => reject(new Error('image failed: ' + src));
      img.src = src;
    });
  }
}
