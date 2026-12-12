import { Injectable } from '@angular/core';
import { CellType, Theme } from '../models/enums';
import { profileOf, ThemeProfile, TILES_ROOT } from '../data/theme-profile';
import { hash, isDecor, isTorchSpot } from '../util/hash';

/** Presentation only: maps (theme, cell, x, y) to art. No rule lives here; the server just sends `maze.theme`. */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  profile(theme: Theme | string | undefined | null): ThemeProfile {
    return profileOf(theme);
  }

  /** Ambient light colour fed to the lighting layer. */
  tint(theme: Theme | string | undefined | null): string {
    return profileOf(theme).tint;
  }

  /**
   * Part 17.4: URL of the 64 px HD tile.
   *   WALL -> wall | wall_decor (hash % 5 == 0), FLOOR -> floor_<hash % 4>, CRACKED_WALL -> wall_cracked, RUBBLE -> rubble,
   *   WELL -> well, ENTRANCE -> entrance, EXIT -> shared/exit, LOOPHOLE -> shared/loophole_<frame>
   * Art is replaceable by file name, so a missing decor tile just means swapping a PNG, never code.
   */
  spriteFor(theme: Theme | string | undefined | null, cell: CellType, x: number, y: number, frame = 0): string {
    const folder = profileOf(theme).tiles;
    const base = `${TILES_ROOT}/${folder}`;
    switch (cell) {
      case 'WALL':         return `${base}/${isDecor(x, y) ? 'wall_decor' : 'wall'}.png`;
      case 'FLOOR':        return `${base}/floor_${hash(x, y) % 4}.png`;
      case 'CRACKED_WALL': return `${base}/wall_cracked.png`;
      case 'RUBBLE':       return `${base}/rubble.png`;
      case 'WELL':         return `${base}/well.png`;
      case 'ENTRANCE':     return `${base}/entrance.png`;
      case 'EXIT':         return `${TILES_ROOT}/shared/exit.png`;
      case 'LOOPHOLE':     return `${TILES_ROOT}/shared/loophole_${((frame % 4) + 4) % 4}.png`;
      default:             return `${base}/floor_0.png`;
    }
  }

  /** Part 15.4 / 14.6 atlas-key mapping (16 px art). Kept for the atlas fallback and for tests. */
  atlasKeyFor(theme: Theme | string | undefined | null, cell: CellType, x: number, y: number): { key: string; frame?: number } {
    const id = (theme ?? 'CATACOMB').toString().toUpperCase();
    const t = id === 'CATACOMB' ? '' : `_${id.toLowerCase()}`;
    switch (cell) {
      case 'WALL':         return { key: isDecor(x, y) && t ? `wall${t}_decor` : `wall${t}` };   // CATACOMB has no decor key
      case 'FLOOR':        return { key: `floor${t}`, frame: hash(x, y) % 4 };
      case 'CRACKED_WALL': return { key: 'wall_cracked' };
      case 'RUBBLE':       return { key: 'rubble' };
      default:             return { key: cell.toLowerCase() };
    }
  }

  /** A wall that touches a walkable cell may carry a torch. */
  torchHere(cells: CellType[][], x: number, y: number): boolean {
    if (cells[y]?.[x] !== 'WALL' || !isTorchSpot(x, y)) return false;
    return this.touchesWalkable(cells, x, y);
  }

  touchesWalkable(cells: CellType[][], x: number, y: number): boolean {
    const open = (cx: number, cy: number) => {
      const c = cells[cy]?.[cx];
      return !!c && c !== 'WALL' && c !== 'CRACKED_WALL';
    };
    return open(x + 1, y) || open(x - 1, y) || open(x, y + 1) || open(x, y - 1);
  }
}
