import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { CINEMATIC_BUDGET_MS, FxTimelineService, HUD_GUN, SpawnRequest, TURN_BUDGET_MS } from './fx-timeline.service';
import { GameEventDto } from '../models/game-state.model';

const ev = (type: string, data: Record<string, any> = {}): GameEventDto => ({ type, timestamp: 0, data });
const P = (x: number, y: number) => ({ x, y });

describe('FxTimelineService', () => {
  let fx: FxTimelineService;
  beforeEach(() => { fx = TestBed.inject(FxTimelineService); });

  it('returns immediately for an empty or missing event list', async () => {
    await fx.play([]);
    await fx.play(undefined);
    expect().nothing();
  });

  it('Struck on an enemy: hit-stop 70 ms, shake 3 px, slash spawned', fakeAsync(() => {
    const stops: number[] = [], shakes: { amp: number }[] = [], spawns: SpawnRequest[] = [];
    fx.hitStop$.subscribe(v => stops.push(v)); fx.shake$.subscribe(v => shakes.push(v)); fx.spawn$.subscribe(v => spawns.push(v));
    void fx.play([ev('Struck', { from: P(1, 1), target: P(2, 1), result: 'ENEMY', enemyId: 'enemy-1' })]);
    tick(500);
    expect(stops).toEqual([70]);
    expect(shakes[0].amp).toBe(3);
    expect(spawns.some(s => s.key === 'slash')).toBeTrue();
  }));

  it('Struck whiff: slash plays but NO hit-stop (a miss is visibly cheaper but not free)', fakeAsync(() => {
    const stops: number[] = [];
    fx.hitStop$.subscribe(v => stops.push(v));
    void fx.play([ev('Struck', { from: P(1, 1), target: P(2, 1), result: 'WHIFF' })]);
    tick(500);
    expect(stops).toEqual([]);
  }));

  it('slash is rotated by the strike direction', fakeAsync(() => {
    const spawns: SpawnRequest[] = [];
    fx.spawn$.subscribe(v => spawns.push(v));
    void fx.play([ev('Struck', { from: P(1, 1), target: P(1, 2), result: 'WHIFF' })]);
    tick(10);
    expect(spawns.find(s => s.key === 'slash')!.rot).toBeCloseTo(Math.PI / 2, 5);
  }));

  it('Parried: parry ring, desaturate, 90 ms hit-stop', fakeAsync(() => {
    const spawns: SpawnRequest[] = [], overlays: string[] = [], stops: number[] = [];
    fx.spawn$.subscribe(v => spawns.push(v)); fx.overlay$.subscribe(v => overlays.push(v)); fx.hitStop$.subscribe(v => stops.push(v));
    void fx.play([ev('Parried', { enemyId: 'e', pos: P(3, 3), facing: 'RIGHT', turns: 2 })]);
    tick(300);
    expect(spawns[0].key).toBe('parry_ring');
    expect(overlays).toContain('desat');
    expect(stops).toEqual([90]);
  }));

  it('ArtifactCharged: lapis spark flies from the gem tile to the HUD gun icon', () => {
    const spawns: SpawnRequest[] = [];
    fx.spawn$.subscribe(v => spawns.push(v));
    void fx.play([ev('ArtifactCharged', { charges: 2, max: 3, gemPos: P(4, 5) })]);
    const s = spawns[0];
    expect(s.key).toBe('spark');
    expect([s.x, s.y]).toEqual([4, 5]);
    expect([s.toX, s.toY]).toEqual([HUD_GUN.x, HUD_GUN.y]);
    expect(s.ms).toBe(350);
  });

  it('ArtifactCharged pulses the gun after the spark lands', fakeAsync(() => {
    let pulses = 0;
    fx.gunPulse$.subscribe(() => pulses++);
    void fx.play([ev('ArtifactCharged', { charges: 1, max: 3, gemPos: P(1, 1) })]);
    tick(349); expect(pulses).toBe(0);
    tick(5); expect(pulses).toBe(1);
  }));

  const bolt = (direction: string, path: { x: number; y: number }[], from = P(5, 5), extra: object = {}) =>
    ({ direction, path, impact: path.length ? path[path.length - 1] : from, result: 'FIZZLE', ...extra });
  const row = (from: { x: number; y: number }, n: number, dx: number, dy: number) =>
    Array.from({ length: n }, (_, i) => P(from.x + dx * (i + 1), from.y + dy * (i + 1)));

  it('RiftFired: one bolt per direction, each travelling 40 ms per tile (capped at 240), impact after its own travel time', fakeAsync(() => {
    const spawns: SpawnRequest[] = [];
    fx.spawn$.subscribe(v => spawns.push(v));
    void fx.play([ev('RiftFired', { from: P(5, 5), bolts: [
      bolt('UP', row(P(5, 5), 3, 0, -1)), bolt('DOWN', row(P(5, 5), 2, 0, 1)), bolt('LEFT', row(P(5, 5), 4, -1, 0)), bolt('RIGHT', row(P(5, 5), 1, 1, 0)),
    ] })]);
    const flying = spawns.filter(s => s.key === 'rift_bolt');
    expect(flying.map(s => s.ms)).toEqual([120, 80, 160, 40]);
    expect(flying.map(s => [s.toX, s.toY])).toEqual([[5, 2], [5, 7], [1, 5], [6, 5]]);
    expect(flying.map(s => s.rot)).toEqual([-Math.PI / 2, Math.PI / 2, Math.PI, 0]);
    expect(spawns.some(s => s.key === 'rift_impact')).toBeFalse();
    tick(41);
    expect(spawns.filter(s => s.key === 'rift_impact').length).toBe(1);
    tick(500);
    expect(spawns.filter(s => s.key === 'rift_impact').length).toBe(4);
  }));

  it('RiftFired waits for the slowest bolt before the next event', async () => {
    const waited = await new Promise<number>(resolve => {
      const start = performance.now();
      void fx.play([ev('RiftFired', { from: P(5, 5), bolts: [bolt('UP', row(P(5, 5), 1, 0, -1)), bolt('RIGHT', row(P(5, 5), 3, 1, 0))] })])
        .then(() => resolve(performance.now() - start));
    });
    expect(waited).toBeGreaterThanOrEqual(115);
  });

  it('RiftFired draws nothing for a bolt that starts against a wall, and a banish spark appears at the destination', fakeAsync(() => {
    const spawns: SpawnRequest[] = [];
    fx.spawn$.subscribe(v => spawns.push(v));
    void fx.play([ev('RiftFired', { from: P(1, 1), bolts: [
      bolt('UP', [], P(1, 1)), bolt('LEFT', [], P(1, 1)),
      bolt('RIGHT', row(P(1, 1), 2, 1, 0), P(1, 1), { result: 'BANISHED', enemyId: 'e1', dest: P(7, 7) }),
    ] })]);
    expect(spawns.filter(s => s.key === 'rift_bolt').length).toBe(1);
    tick(80 + 120 + 1);
    expect(spawns.some(s => s.key === 'spark' && s.x === 7 && s.y === 7)).toBeTrue();
    tick(500);
  }));

  it('RiftFired travel time never exceeds 240 ms however long the path', () => {
    const spawns: SpawnRequest[] = [];
    fx.spawn$.subscribe(v => spawns.push(v));
    void fx.play([ev('RiftFired', { from: P(0, 0), bolts: [bolt('RIGHT', Array.from({ length: 12 }, (_, i) => P(i + 1, 0)), P(0, 0))] })]);
    expect(spawns[0].ms).toBe(240);
  });

  it('CaveInStruck: rocks + dust overlays and an 8 px shake', () => {
    const overlays: string[] = [], shakes: { amp: number }[] = [];
    fx.overlay$.subscribe(v => overlays.push(v)); fx.shake$.subscribe(v => shakes.push(v));
    void fx.play([ev('CaveInStruck', { cells: [], rubble: [], crushedHero: false, dust: true })]);
    expect(overlays).toEqual(['rocks', 'dust']);
    expect(shakes[0].amp).toBe(8);
  });

  it('LifeLost: red flash, 100 ms hit-stop, vignette pulse, hurt animation', () => {
    const overlays: string[] = [], stops: number[] = [], anims: string[] = [];
    fx.overlay$.subscribe(v => overlays.push(v)); fx.hitStop$.subscribe(v => stops.push(v)); fx.heroAnim$.subscribe(a => anims.push(a.name));
    void fx.play([ev('LifeLost', { currentLives: 2, cause: 'ENEMY' })]);
    expect(overlays).toEqual(['flashRed', 'vignettePulse']);
    expect(stops).toEqual([100]);
    expect(anims).toContain('hurt');
  });

  it('a normal turn never waits longer than the 280 ms budget', fakeAsync(() => {
    let done = false;
    const events = [ev('Dashed', { from: P(1, 1), to: P(3, 1) }), ev('Struck', { from: P(3, 1), target: P(4, 1), result: 'ENEMY' }),
                    ev('Parried', { enemyId: 'e', pos: P(4, 1), facing: 'RIGHT', turns: 2 }), ev('LifeLost', { currentLives: 1, cause: 'WELL' })];
    void fx.play(events).then(() => (done = true));
    tick(TURN_BUDGET_MS - 1);
    expect(done).toBeFalse();
    tick(2);
    expect(done).toBeTrue();
    tick(500);                                   // let the last hit-stop timer expire
  }));

  it('Focus gets the cinematic budget (500 ms) and still ends within 700', fakeAsync(() => {
    let done = false;
    void fx.play([ev('Focused', { lives: 4, soul: 0 })]).then(() => (done = true));
    tick(499); expect(done).toBeFalse();
    tick(2); expect(done).toBeTrue();
    expect(CINEMATIC_BUDGET_MS).toBe(700);
  }));

  it('skip() ends the wait early: a buffered input is never held hostage by an animation', fakeAsync(() => {
    let done = false;
    void fx.play([ev('Focused', { lives: 4, soul: 0 })]).then(() => (done = true));
    tick(50);
    fx.skip();
    tick(0);
    expect(done).toBeTrue();
  }));

  it('unknown event types are ignored without throwing', fakeAsync(() => {
    let done = false;
    void fx.play([ev('SomethingFromTheFuture')]).then(() => (done = true));
    tick(0);
    expect(done).toBeTrue();
  }));

  it('hit-stop freezes the sprite clocks for exactly its duration', fakeAsync(() => {
    fx.hitStop$.next(70);
    expect(fx.frozen).toBeTrue();
    tick(71);
    expect(fx.frozen).toBeFalse();
  }));

  it('isCovered: handled types, no-FX types, and unknown types', () => {
    expect(fx.isCovered('Struck')).toBeTrue();
    expect(fx.isCovered('TurnCompleted')).toBeTrue();
    expect(fx.isCovered('Nope')).toBeFalse();
  });
});
