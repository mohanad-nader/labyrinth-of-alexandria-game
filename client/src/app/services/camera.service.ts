import { Injectable } from '@angular/core';
import { Direction } from '../models/enums';
import { prefersReducedMotion } from '../util/reduced-motion';

export const TILE = 64;
export const VIEW_COLS = 15;
export const VIEW_ROWS = 11;
export const CAMERA_EASE_MS = 90;
const DEAD_ZONE = 0.6;      // tiles the hero may drift from the view centre before the camera moves
const LEAD = 0.45;          // tiles of look-ahead in the facing direction
const HERO_SPEED = TILE / 150;   // px per ms: crisp 150 ms step so walk frames read clearly

export interface CameraBounds {
  viewCols: number;
  viewRows: number;
  maxX: number;
  maxY: number;
}

/** Camera target in px for a hero tile, with dead zone, facing lead and clamping to the maze. Pure and unit-tested. */
export function cameraTarget(
  heroPxX: number, heroPxY: number, current: { x: number; y: number }, b: CameraBounds, facing: Direction | undefined
): { x: number; y: number } {
  const vw = b.viewCols * TILE, vh = b.viewRows * TILE;
  const lead = facing === 'LEFT' ? [-LEAD, 0] : facing === 'RIGHT' ? [LEAD, 0] : facing === 'UP' ? [0, -LEAD] : facing === 'DOWN' ? [0, LEAD] : [0, 0];
  const cx = heroPxX + TILE / 2 + lead[0] * TILE;
  const cy = heroPxY + TILE / 2 + lead[1] * TILE;
  const dz = DEAD_ZONE * TILE;
  const midX = current.x + vw / 2, midY = current.y + vh / 2;
  let tx = current.x, ty = current.y;
  if (cx - midX > dz) tx = cx - dz - vw / 2; else if (midX - cx > dz) tx = cx + dz - vw / 2;
  if (cy - midY > dz) ty = cy - dz - vh / 2; else if (midY - cy > dz) ty = cy + dz - vh / 2;
  return { x: Math.min(Math.max(0, tx), b.maxX), y: Math.min(Math.max(0, ty), b.maxY) };
}

/**
 * Camera + hero draw position. A 40x40 maze at 64 px does not fit a screen, so the view is ~15x11 tiles and follows the hero.
 * The board advances it each animation frame; the lighting layer and FX overlay read the same numbers, so everything agrees.
 */
@Injectable({ providedIn: 'root' })
export class CameraService {
  viewCols = VIEW_COLS;
  viewRows = VIEW_ROWS;
  mazeCols = VIEW_COLS;
  mazeRows = VIEW_ROWS;
  x = 0;
  y = 0;
  heroX = 0;            // hero draw position in px (eased)
  heroY = 0;
  shakeX = 0;
  shakeY = 0;
  private target = { x: 0, y: 0 };
  private heroTarget = { x: 0, y: 0 };
  private facing: Direction | undefined;
  theme = 'CATACOMB';                        // set by the board; the FX overlay picks debris and particles from it
  private shakes: { amp: number; ms: number; t: number }[] = [];
  viewportEl: HTMLElement | null = null;     // registered by the board so the FX overlay can map tiles to page px
  scale = 1;

  configure(mazeCols: number, mazeRows: number): void {
    this.mazeCols = mazeCols;
    this.mazeRows = mazeRows;
    this.viewCols = Math.min(VIEW_COLS, mazeCols);
    this.viewRows = Math.min(VIEW_ROWS, mazeRows);
  }

  /** Widen/heighten the view to fill a bigger screen (never beyond the maze). Called by the board when the window changes. */
  setView(cols: number, rows: number): void {
    this.viewCols = Math.max(1, Math.min(cols, this.mazeCols));
    this.viewRows = Math.max(1, Math.min(rows, this.mazeRows));
  }

  get bounds(): CameraBounds {
    return {
      viewCols: this.viewCols, viewRows: this.viewRows,
      maxX: Math.max(0, (this.mazeCols - this.viewCols) * TILE),
      maxY: Math.max(0, (this.mazeRows - this.viewRows) * TILE)
    };
  }

  get viewWidthPx(): number { return this.viewCols * TILE; }
  get viewHeightPx(): number { return this.viewRows * TILE; }

  /** Tile the hero is drawn on right now (fractional while tweening). */
  get heroTile(): { x: number; y: number } {
    return { x: this.heroX / TILE, y: this.heroY / TILE };
  }

  /** Jump straight to the hero (new game, restart, first frame). */
  snapTo(tx: number, ty: number, facing?: Direction): void {
    this.heroTarget = { x: tx * TILE, y: ty * TILE };
    this.heroX = this.heroTarget.x;
    this.heroY = this.heroTarget.y;
    this.facing = facing;
    const t = cameraTarget(this.heroX, this.heroY, { x: this.heroX - this.viewWidthPx / 2, y: this.heroY - this.viewHeightPx / 2 }, this.bounds, facing);
    this.x = this.target.x = t.x;
    this.y = this.target.y = t.y;
  }

  /** Set the hero's authoritative tile; the draw position eases toward it. Long jumps (teleport, respawn) snap. */
  setHero(tx: number, ty: number, facing?: Direction): void {
    const nx = tx * TILE, ny = ty * TILE;
    const far = Math.hypot(nx - this.heroX, ny - this.heroY) > TILE * 2.5;
    this.heroTarget = { x: nx, y: ny };
    this.facing = facing ?? this.facing;
    if (far) { this.heroX = nx; this.heroY = ny; }
  }

  /** Advance by dt ms: hero walks one tile per 90 ms, camera eases with a ~90 ms time constant feel. */
  update(dtMs: number): void {
    const dt = Math.min(dtMs, 100);
    const step = HERO_SPEED * dt;
    this.heroX = this.approach(this.heroX, this.heroTarget.x, step);
    this.heroY = this.approach(this.heroY, this.heroTarget.y, step);
    this.target = cameraTarget(this.heroX, this.heroY, this.target, this.bounds, this.facing);
    const k = 1 - Math.exp(-dt / (CAMERA_EASE_MS / 3));
    this.x += (this.target.x - this.x) * k;
    this.y += (this.target.y - this.y) * k;
    this.updateShake(dt);
  }

  /** True while the hero draw position has not reached the authoritative tile yet (drives the walk animation). */
  get isMoving(): boolean {
    return this.heroX !== this.heroTarget.x || this.heroY !== this.heroTarget.y;
  }

  /** Screen shake. Amplitude is halved under prefers-reduced-motion. Several shakes stack by taking the strongest. */
  addShake(amp: number, ms: number): void {
    this.shakes.push({ amp: prefersReducedMotion() ? amp / 2 : amp, ms, t: 0 });
  }

  private updateShake(dt: number): void {
    let sx = 0, sy = 0;
    this.shakes = this.shakes.filter(s => (s.t += dt) < s.ms);
    for (const s of this.shakes) {
      const decay = 1 - s.t / s.ms;
      const a = s.amp * decay;
      if (Math.abs(a) > Math.abs(sx)) { sx = (Math.random() * 2 - 1) * a; sy = (Math.random() * 2 - 1) * a; }
    }
    this.shakeX = Math.round(sx);
    this.shakeY = Math.round(sy);
  }

  /** Kick the camera: used by dash and strike. Decays through the shake system. */
  kick(dx: number, dy: number): void {
    this.x = Math.min(Math.max(0, this.x + dx), this.bounds.maxX);
    this.y = Math.min(Math.max(0, this.y + dy), this.bounds.maxY);
  }

  /** Tile coordinates -> pixel inside the viewport (shake included). */
  toView(tx: number, ty: number): { x: number; y: number } {
    return { x: tx * TILE - this.x + this.shakeX, y: ty * TILE - this.y + this.shakeY };
  }

  private approach(cur: number, target: number, step: number): number {
    const d = target - cur;
    return Math.abs(d) <= step ? target : cur + Math.sign(d) * step;
  }
}
