import { Injectable } from '@angular/core';
import { fromEvent, Subscription } from 'rxjs';
import { filter } from 'rxjs/operators';
import { ActionSpec, Direction } from '../models/enums';
import { GameStateService } from './game-state.service';
import { MazeRenderService } from './maze-render.service';

const CW: Record<Direction, Direction> = { UP: 'RIGHT', RIGHT: 'DOWN', DOWN: 'LEFT', LEFT: 'UP' };
const CCW: Record<Direction, Direction> = { UP: 'LEFT', LEFT: 'DOWN', DOWN: 'RIGHT', RIGHT: 'UP' };

/**
 * Keys: arrows / WASD move, Alt+dir or Q/E turn in place, Shift + direction DASH, J STRIKE, K PARRY, H FOCUS, L FIRE (Rift Gun), F flare map, R restart.
 * This class only translates keys to an ActionSpec; the server decides whether the action is legal.
 */
@Injectable({ providedIn: 'root' })
export class KeyboardService {
  private readonly keyMap: Record<string, Direction> = {
    ArrowUp: 'UP', w: 'UP', W: 'UP',
    ArrowDown: 'DOWN', s: 'DOWN', S: 'DOWN',
    ArrowLeft: 'LEFT', a: 'LEFT', A: 'LEFT',
    ArrowRight: 'RIGHT', d: 'RIGHT', D: 'RIGHT'
  };

  /** Set by the board while the pause screen is open: the game ignores every key. */
  paused = false;

  constructor(
    private gameStateService: GameStateService,
    private mazeRender: MazeRenderService
  ) {}

  /** Pure mapping, public for tests. Returns null for keys we do not handle. */
  actionFor(e: Pick<KeyboardEvent, 'key' | 'shiftKey'> & { altKey?: boolean }): ActionSpec | null {
    const dir = this.keyMap[e.key];
    if (dir) {
      if (e.altKey) return { type: 'TURN', direction: dir };
      return { type: e.shiftKey ? 'DASH' : 'MOVE', direction: dir };
    }
    switch (e.key.toLowerCase()) {
      case 'j': return { type: 'STRIKE' };
      case 'k': return { type: 'PARRY' };
      case 'h': return { type: 'SPECIAL' };
      case 'l': return { type: 'FIRE' };
      case 'g': return { type: 'FOCUS' };
      default: return null;
    }
  }

  private handles(e: KeyboardEvent): boolean {
    if (this.paused || e.ctrlKey || e.metaKey) return false;
    const t = e.target as HTMLElement | null;
    if (t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.isContentEditable)) return false;
    const k = e.key.toLowerCase();
    return this.actionFor(e) !== null || ['r', 'f', 'q', 'e'].includes(k);
  }

  startListening(): Subscription {
    return fromEvent<KeyboardEvent>(document, 'keydown').pipe(
      filter(event => this.handles(event))
    ).subscribe(event => {
      event.preventDefault();
      const k = event.key.toLowerCase();
      if (k === 'r') {
        this.gameStateService.restart();
      } else if (k === 'f') {
        this.mazeRender.toggleFlare();
      } else if (k === 'q' || k === 'e') {
        const cur = this.gameStateService.snapshot?.hero.facing ?? 'DOWN';
        this.gameStateService.act({ type: 'TURN', direction: k === 'e' ? CW[cur] : CCW[cur] });
      } else {
        const spec = this.actionFor(event);
        if (spec) this.gameStateService.act(spec);
      }
    });
  }
}
