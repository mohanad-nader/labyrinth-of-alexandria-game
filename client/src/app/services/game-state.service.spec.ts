import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { ActionSpec } from '../models/enums';
import { GameState } from '../models/game-state.model';
import { FxTimelineService } from './fx-timeline.service';
import { GameApiService } from './game-api.service';
import { GameStateService } from './game-state.service';

const state = (turn = 0, status: GameState['status'] = 'IN_PROGRESS'): GameState => ({
  gameId: 'g1', playerName: 'T', status, turnNumber: turn, level: 'EASY', seed: 42, events: [],
  maze: { id: 'm', name: 'M', width: 8, height: 8, cells: Array.from({ length: 8 }, () => Array(8).fill('FLOOR')) },
  hero: { position: { x: 1, y: 1 }, lives: 3, maxLives: 5, gemsCollected: 0 }, enemies: [], gems: [],
  hud: { lives: 3, position: { x: 1, y: 1 }, turnNumber: turn, compassBearing: 0, compassDirection: 'N', gemsCollected: 0, level: 'EASY' }
});

describe('GameStateService: one-slot input buffer', () => {
  let svc: GameStateService;
  let calls: ActionSpec[];
  let replies: Subject<GameState>[];
  let release: () => void;
  let api: any, fx: any;

  beforeEach(() => {
    calls = []; replies = [];
    api = {
      createGame: () => of(state()),
      getGame: () => of(state()),
      restartGame: () => of(state()),
      act: (_id: string, spec: ActionSpec) => { calls.push(spec); const s = new Subject<GameState>(); replies.push(s); return s; }
    };
    fx = { skip: jasmine.createSpy('skip'), shake$: new Subject(), play: jasmine.createSpy('play').and.callFake(() => new Promise<void>(r => (release = r))) };
    TestBed.configureTestingModule({ providers: [
      { provide: GameApiService, useValue: api }, { provide: FxTimelineService, useValue: fx },
      { provide: Router, useValue: { navigate: () => Promise.resolve(true) } }
    ] });
    svc = TestBed.inject(GameStateService);
    svc.startGame({ playerName: 'T', mazeId: 'm', level: 'EASY' }).subscribe();
  });

  const reply = (i: number, s = state(i + 1)) => { replies[i].next(s); replies[i].complete(); };

  it('sends the first action immediately', () => {
    svc.act({ type: 'MOVE', direction: 'RIGHT' });
    expect(calls).toEqual([{ type: 'MOVE', direction: 'RIGHT' }]);
  });

  it('while busy, further inputs are NOT sent; only the newest is kept (never queue more than one)', async () => {
    svc.act({ type: 'MOVE', direction: 'RIGHT' });
    svc.act({ type: 'MOVE', direction: 'DOWN' });
    svc.act({ type: 'STRIKE' });
    expect(calls.length).toBe(1);
    expect(fx.skip).toHaveBeenCalledTimes(2);
    reply(0);
    release();
    await Promise.resolve(); await Promise.resolve();
    expect(calls.length).toBe(2);
    expect(calls[1]).toEqual({ type: 'STRIKE' });         // the middle input was dropped, the newest survived
  });

  it('state renders at once; FX decorate it afterwards', () => {
    let rendered = -1;
    svc.gameState.subscribe(s => (rendered = s?.turnNumber ?? -1));
    svc.act({ type: 'MOVE', direction: 'RIGHT' });
    reply(0, state(7));
    expect(rendered).toBe(7);
    expect(fx.play).toHaveBeenCalled();
  });

  it('a 400 clears the buffer and unlocks input (an illegal action costs no turn)', () => {
    svc.act({ type: 'DASH', direction: 'LEFT' });
    svc.act({ type: 'MOVE', direction: 'UP' });                         // buffered
    replies[0].error({ status: 400, error: { message: 'Dash is cooling down' } });
    svc.act({ type: 'MOVE', direction: 'DOWN' });                       // not locked: goes straight out
    expect(calls.length).toBe(2);
    expect(calls[1]).toEqual({ type: 'MOVE', direction: 'DOWN' });
  });

  it('a 400 shows the server message in the banner, a 409 reloads the game', () => {
    let banner = '';
    TestBed.inject(Router);
    const hud = (svc as any).hudService;
    hud.statusBanner.subscribe((m: string) => (banner = m));
    svc.act({ type: 'FIRE' });
    replies[0].error({ status: 400, error: { message: 'Rift Gun is empty: collect a gem' } });
    expect(banner).toBe('Rift Gun is empty: collect a gem');
    const getGame = spyOn(api, 'getGame').and.callThrough();
    svc.act({ type: 'MOVE', direction: 'UP' });
    replies[1].error({ status: 409, error: { message: 'Game is already finished' } });
    expect(getGame).toHaveBeenCalled();
  });

  it('does nothing when no game is loaded or the game is finished', () => {
    const fresh = TestBed.inject(GameStateService);
    (fresh as any).gameState$.next(state(3, 'WON'));
    fresh.act({ type: 'MOVE', direction: 'UP' });
    expect(calls.length).toBe(0);
  });

  it('D-pad move() is just a MOVE action', () => {
    svc.move('LEFT');
    expect(calls[0]).toEqual({ type: 'MOVE', direction: 'LEFT' });
  });

  it('starting a new game clears any stale buffered input', () => {
    svc.act({ type: 'MOVE', direction: 'RIGHT' });
    svc.act({ type: 'MOVE', direction: 'DOWN' });
    svc.startGame({ playerName: 'T', mazeId: 'm', level: 'EASY' }).subscribe();
    svc.act({ type: 'MOVE', direction: 'UP' });
    expect(calls.length).toBe(2);                                         // not blocked by the previous game's in-flight action
  });

  it('createGame errors propagate to the caller (menu shows the message)', () => {
    spyOn(api, 'createGame').and.returnValue(throwError(() => ({ error: { message: 'boom' } })));
    let msg = '';
    svc.startGame({ playerName: 'T', mazeId: 'm', level: 'EASY' }).subscribe({ error: e => (msg = e.error.message) });
    expect(msg).toBe('boom');
  });
});
