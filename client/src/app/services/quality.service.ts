import { Injectable } from '@angular/core';

export type QualityLevel = 0 | 1 | 2;
export type QualityMode = 'auto' | QualityLevel;

const KEY = 'labyrinth.quality';
export const QUALITY_NAMES = ['High', 'Medium', 'Low'] as const;

/**
 * Render quality. Presentation only: it never touches game rules.
 *   0 High   - everything (lighting at 60 fps while the camera moves, dust motes, torch bloom)
 *   1 Medium - no dust motes, lighting redrawn at most 30 fps
 *   2 Low    - Medium + lighting at 20 fps, quarter-resolution darkness, no bloom gradients
 * 'auto' starts at Medium and steps DOWN to Low (never up) when the measured frame rate stays under ~38 fps.
 * High is available from the pause screen for machines that can afford it.
 */
@Injectable({ providedIn: 'root' })
export class QualityService {
  mode: QualityMode = 'auto';
  /** Effective level right now. */
  level: QualityLevel = 1;                    // auto starts at Medium so the first seconds are smooth
  private acc = 0;
  private n = 0;
  private slowWindows = 0;

  constructor() {
    try {
      const v = localStorage.getItem(KEY);
      if (v === '0' || v === '1' || v === '2') { this.mode = Number(v) as QualityLevel; this.level = this.mode; }
    } catch { /* storage blocked: stay on auto */ }
  }

  get ambient(): boolean { return this.level === 0; }
  get bloom(): boolean { return this.level < 2; }
  /** Darkness canvas scale (1 = full resolution). */
  get lightRes(): number { return this.level === 2 ? 0.25 : 0.5; }
  /** Minimum ms between lighting redraws; 0 = redraw every frame while the camera moves. */
  get lightInterval(): number { return this.level === 0 ? 0 : this.level === 1 ? 32 : 48; }

  get label(): string {
    return this.mode === 'auto' ? `Auto (${QUALITY_NAMES[this.level]})` : QUALITY_NAMES[this.mode];
  }

  /** auto -> High -> Medium -> Low -> auto */
  cycle(): void {
    this.mode = this.mode === 'auto' ? 0 : this.mode === 2 ? 'auto' : ((this.mode + 1) as QualityLevel);
    if (this.mode !== 'auto') this.level = this.mode; else { this.level = 1; this.slowWindows = 0; }
    try { this.mode === 'auto' ? localStorage.removeItem(KEY) : localStorage.setItem(KEY, String(this.mode)); } catch { /* ignore */ }
  }

  /** Fed one frame time per animation frame by the board; steps the level down after two slow ~2 s windows in a row. */
  sample(dtMs: number): void {
    if (this.mode !== 'auto' || this.level === 2 || dtMs > 250) return;   // >250 ms = tab was hidden, not slowness
    this.acc += dtMs; this.n++;
    if (this.n < 90) return;
    const avg = this.acc / this.n;
    this.acc = 0; this.n = 0;
    this.slowWindows = avg > 26 ? this.slowWindows + 1 : 0;
    if (this.slowWindows >= 2) { this.level = (this.level + 1) as QualityLevel; this.slowWindows = 0; }
  }
}
