import { Injectable } from '@angular/core';
import { GameState } from '../models/game-state.model';
import { Position } from '../models/position.model';

export type CellVisibility = 'lit' | 'memory' | 'hidden';

/** Default lamp radius when the server sends none (CLASSIC / older server). In DEPTHS the DTO value always wins. */
export const DEFAULT_LAMP_RADIUS = 3;

/** Pure presentation: fog of war and map memory. The lamp radius is a SERVER field; the client never computes it. */
@Injectable({ providedIn: 'root' })
export class MazeRenderService {
  readonly torchRadius = DEFAULT_LAMP_RADIUS;
  private exploredKeysByGame = new Map<string, Set<string>>();
  flareMap = false;

  toggleFlare(): boolean {
    this.flareMap = !this.flareMap;
    return this.flareMap;
  }

  resetMemory(gameId: string): void {
    this.exploredKeysByGame.delete(gameId);
  }

  /** Radius in force right now: HeroDto.lampRadius (3 normally, 1 under Lamp Gutter), else the classic default. */
  radius(state: GameState): number {
    return state.hero.lampRadius ?? this.torchRadius;
  }

  recordVisibleCells(state: GameState): void {
    let set = this.exploredKeysByGame.get(state.gameId);
    if (!set) {
      set = new Set<string>();
      this.exploredKeysByGame.set(state.gameId, set);
    }
    const { x: hx, y: hy } = state.hero.position;
    const r = this.radius(state);
    for (let y = Math.max(0, hy - r); y <= Math.min(state.maze.height - 1, hy + r); y++) {
      for (let x = Math.max(0, hx - r); x <= Math.min(state.maze.width - 1, hx + r); x++) {
        if (Math.abs(x - hx) + Math.abs(y - hy) <= r) {
          set.add(`${x},${y}`);
        }
      }
    }
  }

  /** Cheap change signal: the explored set only ever grows (until resetMemory). */
  exploredCount(gameId: string): number {
    return this.exploredKeysByGame.get(gameId)?.size ?? 0;
  }

  isExplored(gameId: string, x: number, y: number): boolean {
    return this.exploredKeysByGame.get(gameId)?.has(`${x},${y}`) ?? false;
  }

  getVisibility(x: number, y: number, state: GameState): CellVisibility {
    if (this.flareMap || state.status !== 'IN_PROGRESS') {
      return 'lit';
    }
    const revealEnemies = (state.hero.effects ?? []).some(e => e.id === 'REVEAL_ENEMIES');
    if (revealEnemies && state.enemies.some(e => Math.abs(e.position.x - x) <= 1 && Math.abs(e.position.y - y) <= 1)) {
      return 'lit';
    }
    const dist = Math.abs(x - state.hero.position.x) + Math.abs(y - state.hero.position.y);
    if (dist <= this.radius(state)) {
      return 'lit';
    }
    return this.isExplored(state.gameId, x, y) ? 'memory' : 'hidden';
  }

  /** Shows eerie eyes 1-2 tiles beyond lamplight if a guardian stalks nearby. */
  isEnemySoundEcho(x: number, y: number, state: GameState): boolean {
    if (this.flareMap) return false;
    const dist = Math.abs(x - state.hero.position.x) + Math.abs(y - state.hero.position.y);
    const r = this.radius(state);
    if (dist <= r || dist > r + 2) return false;
    return state.enemies.some(e => e.position.x === x && e.position.y === y);
  }

  hasEntity(list: { position: Position }[], x: number, y: number): boolean {
    return list.some(item => item.position.x === x && item.position.y === y);
  }
}
