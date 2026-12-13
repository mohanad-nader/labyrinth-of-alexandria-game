import { Injectable } from '@angular/core';
import { fromEvent, Subscription } from 'rxjs';
import { filter } from 'rxjs/operators';
import { ActionSpec, Direction } from '../models/enums';
import { GameStateService } from './game-state.service';
import { MazeRenderService } from './maze-render.service';

const CW: Record<Direction, Direction> = { UP: 'RIGHT', RIGHT: 'DOWN', DOWN: 'LEFT', LEFT: 'UP' };
const CCW: Record<Direction, Direction> = { UP: 'LEFT', LEFT: 'DOWN', DOWN: 'RIGHT', RIGHT: 'UP' };

export type KeybindAction =
  | 'UP'
  | 'DOWN'
  | 'LEFT'
  | 'RIGHT'
  | 'TURN_LEFT'
  | 'TURN_RIGHT'
  | 'STRIKE'
  | 'PARRY'
  | 'SPECIAL'
  | 'FIRE'
  | 'RESTART';

export const KEYBIND_ORDER: KeybindAction[] = [
  'UP',
  'DOWN',
  'LEFT',
  'RIGHT',
  'TURN_LEFT',
  'TURN_RIGHT',
  'STRIKE',
  'PARRY',
  'SPECIAL',
  'FIRE',
  'RESTART'
];

export const KEYBIND_LABELS: Record<KeybindAction, string> = {
  UP: 'Move Up',
  DOWN: 'Move Down',
  LEFT: 'Move Left',
  RIGHT: 'Move Right',
  TURN_LEFT: 'Turn Left',
  TURN_RIGHT: 'Turn Right',
  STRIKE: 'Strike',
  PARRY: 'Parry',
  SPECIAL: 'Special Ability',
  FIRE: 'Fire Rift Gun',
  RESTART: 'Restart Stage'
};

export const DEFAULT_KEYBINDS: Record<KeybindAction, string> = {
  UP: 'w',
  DOWN: 's',
  LEFT: 'a',
  RIGHT: 'd',
  TURN_LEFT: 'q',
  TURN_RIGHT: 'e',
  STRIKE: 'j',
  PARRY: 'k',
  SPECIAL: 'h',
  FIRE: 'l',
  RESTART: 'r'
};

const STORAGE_KEY = 'labyrinth.keybinds';

const ARROW_FALLBACK: Record<string, Direction> = {
  ArrowUp: 'UP',
  ArrowDown: 'DOWN',
  ArrowLeft: 'LEFT',
  ArrowRight: 'RIGHT'
};

/**
 * Translates keyboard input to an ActionSpec using customizable keybinds
 * (persisted in localStorage) plus Arrow-key movement fallbacks.
 */
@Injectable({ providedIn: 'root' })
export class KeyboardService {
  private bindings: Record<KeybindAction, string> = { ...DEFAULT_KEYBINDS };

  /** Set by the board while the pause screen is open: the game ignores every key. */
  paused = false;

  constructor(
    private gameStateService: GameStateService,
    private mazeRender: MazeRenderService
  ) {
    this.loadBindings();
  }

  private loadBindings(): void {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return;
      const parsed = JSON.parse(raw) as Partial<Record<KeybindAction, string>>;
      for (const action of KEYBIND_ORDER) {
        if (typeof parsed[action] === 'string') {
          this.bindings[action] = this.normalizeKey(parsed[action]!);
        }
      }
    } catch {
      // ignore storage errors
    }
  }

  private saveBindings(): void {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(this.bindings));
    } catch {
      // ignore storage errors
    }
  }

  normalizeKey(key: string): string {
    if (!key) return '';
    if (key.length === 1) return key.toLowerCase();
    return key;
  }

  formatKey(key: string): string {
    if (!key) return 'Unbound';
    if (key === ' ') return 'Space';
    if (key === 'ArrowUp') return '↑';
    if (key === 'ArrowDown') return '↓';
    if (key === 'ArrowLeft') return '←';
    if (key === 'ArrowRight') return '→';
    return key.length === 1 ? key.toUpperCase() : key;
  }

  getBindings(): Record<KeybindAction, string> {
    return { ...this.bindings };
  }

  setBinding(action: KeybindAction, rawKey: string): { ok: boolean; conflictWith?: KeybindAction } {
    const key = this.normalizeKey(rawKey);
    if (!key) return { ok: false };
    for (const other of KEYBIND_ORDER) {
      if (other !== action && this.bindings[other] === key) {
        return { ok: false, conflictWith: other };
      }
    }
    this.bindings[action] = key;
    this.saveBindings();
    return { ok: true };
  }

  clearBinding(action: KeybindAction): void {
    this.bindings[action] = '';
    this.saveBindings();
  }

  resetDefaults(): void {
    this.bindings = { ...DEFAULT_KEYBINDS };
    this.saveBindings();
  }

  private actionForKey(normalized: string): KeybindAction | null {
    if (!normalized) return null;
    for (const action of KEYBIND_ORDER) {
      if (this.bindings[action] === normalized) return action;
    }
    return null;
  }

  /** Pure mapping, public for tests. Returns null for keys we do not handle. */
  actionFor(e: Pick<KeyboardEvent, 'key' | 'shiftKey'> & { altKey?: boolean }): ActionSpec | null {
    const norm = this.normalizeKey(e.key);
    const bound = this.actionForKey(norm);

    const dir: Direction | undefined =
      bound === 'UP' || bound === 'DOWN' || bound === 'LEFT' || bound === 'RIGHT'
        ? bound
        : !bound
          ? ARROW_FALLBACK[e.key]
          : undefined;

    if (dir) {
      if (e.altKey) return { type: 'TURN', direction: dir };
      return { type: e.shiftKey ? 'DASH' : 'MOVE', direction: dir };
    }

    switch (bound) {
      case 'STRIKE': return { type: 'STRIKE' };
      case 'PARRY': return { type: 'PARRY' };
      case 'SPECIAL': return { type: 'SPECIAL' };
      case 'FIRE': return { type: 'FIRE' };
      default: return null;
    }
  }

  private handles(e: KeyboardEvent): boolean {
    if (this.paused || e.ctrlKey || e.metaKey) return false;
    const t = e.target as HTMLElement | null;
    if (t && (t.tagName === 'INPUT' || t.tagName === 'TEXTAREA' || t.isContentEditable)) return false;
    const norm = this.normalizeKey(e.key);
    const bound = this.actionForKey(norm);
    return this.actionFor(e) !== null || bound === 'RESTART' || bound === 'TURN_LEFT' || bound === 'TURN_RIGHT';
  }

  startListening(): Subscription {
    return fromEvent<KeyboardEvent>(document, 'keydown').pipe(
      filter(event => this.handles(event))
    ).subscribe(event => {
      event.preventDefault();
      const norm = this.normalizeKey(event.key);
      const bound = this.actionForKey(norm);
      if (bound === 'RESTART') {
        this.gameStateService.restart();
      } else if (bound === 'TURN_LEFT' || bound === 'TURN_RIGHT') {
        const cur = this.gameStateService.snapshot?.hero.facing ?? 'DOWN';
        this.gameStateService.act({ type: 'TURN', direction: bound === 'TURN_RIGHT' ? CW[cur] : CCW[cur] });
      } else {
        const spec = this.actionFor(event);
        if (spec) this.gameStateService.act(spec);
      }
    });
  }
}
