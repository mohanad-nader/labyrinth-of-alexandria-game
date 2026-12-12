import { Injectable } from '@angular/core';
import { fromEvent, Subscription } from 'rxjs';
import { filter } from 'rxjs/operators';
import { ActionSpec, Direction } from '../models/enums';
import { GameStateService } from './game-state.service';
import { MazeRenderService } from './maze-render.service';

/**
 * Keys: arrows / WASD move, Shift + direction DASH, J STRIKE, K PARRY, H FOCUS, L FIRE (Rift Gun), F flare map, R restart.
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

  constructor(
    private gameStateService: GameStateService,
    private mazeRender: MazeRenderService
  ) {}

  /** Pure mapping, public for tests. Returns null for keys we do not handle. */
  actionFor(e: Pick<KeyboardEvent, 'key' | 'shiftKey'>): ActionSpec | null {
    const dir = this.keyMap[e.key];
    if (dir) return { type: e.shiftKey ? 'DASH' : 'MOVE', direction: dir };
    switch (e.key.toLowerCase()) {
      case 'j': return { type: 'STRIKE' };
      case 'k': return { type: 'PARRY' };
      case 'h': return { type: 'FOCUS' };
      case 'l': return { type: 'FIRE' };
      default: return null;
    }
  }

  private handles(e: KeyboardEvent): boolean {
    if (e.ctrlKey || e.metaKey || e.altKey) return false;
    const t = e.target as HTMLElement | null;
    if (t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.isContentEditable)) return false;
    return this.actionFor(e) !== null || ['r', 'f'].includes(e.key.toLowerCase());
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
      } else {
        const spec = this.actionFor(event);
        if (spec) this.gameStateService.act(spec);
      }
    });
  }
}
