import { Injectable } from '@angular/core';
import { Router } from '@angular/router';
import { BehaviorSubject, Observable, Subject, tap } from 'rxjs';
import { ActionSpec, Direction } from '../models/enums';
import { CreateGameRequest, GameState } from '../models/game-state.model';
import { HudData } from '../models/hud.model';
import { FxTimelineService } from './fx-timeline.service';
import { GameApiService } from './game-api.service';
import { HudService } from './hud.service';
import { MazeRenderService } from './maze-render.service';
import { CharacterService } from './character.service';

@Injectable({ providedIn: 'root' })
export class GameStateService {
  private readonly gameState$ = new BehaviorSubject<GameState | null>(null);
  private readonly hud$ = new BehaviorSubject<HudData | null>(null);
  private readonly loadError$ = new BehaviorSubject<string | null>(null);

  readonly gameState = this.gameState$.asObservable();
  readonly hud = this.hud$.asObservable();
  readonly loadError = this.loadError$.asObservable();
  /** Emits whenever an action was rejected by the server (400/409), for UI that wants to react beyond the banner. */
  readonly error$ = new Subject<any>();

  // One-slot input buffer: never lock input, never queue more than one action.
  private busy = false;
  private queued: ActionSpec | null = null;

  constructor(
    private api: GameApiService,
    private hudService: HudService,
    private mazeRender: MazeRenderService,
    private fx: FxTimelineService,
    private router: Router,
    private characters: CharacterService
  ) {}

  get currentGameId(): string | null {
    return this.gameState$.value?.gameId ?? null;
  }

  get snapshot(): GameState | null {
    return this.gameState$.value;
  }

  startGame(request: CreateGameRequest): Observable<GameState> {
    this.loadError$.next(null);
    this.resetInput();
    const payload: CreateGameRequest = {
      ...request,
      characterId: request.characterId || this.characters.selected$.value
    };
    return this.api.createGame(payload).pipe(
      tap(state => {
        this.hudService.reset();
        this.applyState(state);
      })
    );
  }

  loadGame(gameId: string): void {
    if (this.currentGameId === gameId && this.gameState$.value) {
      return;
    }
    this.loadError$.next(null);
    this.api.getGame(gameId).subscribe({
      next: state => this.applyState(state),
      error: err => this.loadError$.next(err.error?.message || 'Expedition not found')
    });
  }

  /** Back-compat for the D-pad: MOVE in a direction. */
  move(direction: Direction): void {
    this.act({ type: 'MOVE', direction });
  }

  /**
   * Send one action. If a previous action is still being performed (its FX are playing), keep ONLY the newest request
   * and cut the current wait short, so a button mash feels instant and can never pile up.
   */
  act(spec: ActionSpec): void {
    const state = this.gameState$.value;
    if (!state || state.status !== 'IN_PROGRESS') return;
    if (this.busy) {
      this.queued = spec;
      this.fx.skip();
      return;
    }
    this.busy = true;
    this.api.act(state.gameId, spec).subscribe({
      next: s => {
        this.applyState(s, false);                                   // state renders at once; FX decorate it
        if (spec.type === 'SPECIAL') {
          this.fx.heroAnim$.next({ name: 'special', ms: 1050 });
        }
        void this.fx.play(s.events).finally(() => this.drain());
      },
      error: e => {
        this.queued = null;
        this.busy = false;
        this.error$.next(e);
        this.handleError(e, state, spec);
      }
    });
  }

  private drain(): void {
    this.busy = false;
    const q = this.queued;
    this.queued = null;
    if (q) this.act(q);
  }

  private resetInput(): void {
    this.busy = false;
    this.queued = null;
  }

  private handleError(err: any, state: GameState, spec?: ActionSpec): void {
    const gameId = state.gameId;
    if (err?.status === 400) {
      if (spec?.type === 'MOVE' && spec.direction && state.ruleSet === 'DEPTHS') {
        this.fx.shake$.next({ amp: 1.5, ms: 60 });
        this.api.act(gameId, { type: 'TURN', direction: spec.direction }).subscribe({
          next: s => this.applyState(s, false),
          error: () => this.hudService.showRejected(err.error?.message)
        });
        return;
      }
      this.hudService.showRejected(err.error?.message);
      this.fx.shake$.next({ amp: 2, ms: 80 });                       // the board bumps; the turn counter did not move
    } else if (err?.status === 409) {
      this.api.getGame(gameId).subscribe(s => this.applyState(s));
    } else if (err?.status === 404) {
      this.loadError$.next(err.error?.message || 'Expedition not found');
    }
  }

  restart(): void {
    const gameId = this.currentGameId;
    if (!gameId) return;
    this.resetInput();
    this.api.restartGame(gameId).subscribe(newState => {
      this.mazeRender.resetMemory(gameId);
      this.hudService.reset();
      this.applyState(newState);
      void this.router.navigate(['/game', newState.gameId], { replaceUrl: true });
    });
  }

  private applyState(state: GameState, withEvents = true): void {
    this.mazeRender.recordVisibleCells(state);
    this.gameState$.next(state);
    this.hud$.next(state.hud);
    if (state.events?.length) {
      this.hudService.processTurnEvents(state.events, state.turnNumber);
    }
    void withEvents;
  }
}
