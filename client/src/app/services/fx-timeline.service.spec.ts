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
    void fx.play([ev('Parried', { enemyId: 'e', from: P(3, 3), to: P(4, 3), turns: 2 })]);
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

  it('RiftFired: bolt travels 40 ms per tile (capped at 240), impact lands after the travel time', fakeAsync(() => {
    const spawns: SpawnRequest[] = [];
    fx.spawn$.subscribe(v => spawns.push(v));
    void fx.play([ev('RiftFired', { from: P(1, 1), path: [P(2, 1), P(3, 1), P(4, 1)], impact: P(4, 1), result: 'FIZZLE' })]);
    expect(spawns[0].key).toBe('rift_bolt');
    expect(spawns[0].ms).toBe(120);
    expect(spawns.some(s => s.key === 'rift_impact')).toBeFalse();
    tick(121);
    expect(spawns.some(s => s.key === 'rift_impact')).toBeTrue();
    tick(500);
  }));

  it('RiftFired travel time never exceeds 240 ms however long the path', () => {
    const spawns: SpawnRequest[] = [];
    fx.spawn$.subscribe(v => spawns.push(v));
    void fx.play([ev('RiftFired', { from: P(0, 0), path: Array.from({ length: 12 }, (_, i) => P(i, 0)), impact: P(11, 0), result: 'FIZZLE' })]);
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
                    ev('Parried', { from: P(4, 1), to: P(5, 1), turns: 2 }), ev('LifeLost', { currentLives: 1, cause: 'WELL' })];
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
