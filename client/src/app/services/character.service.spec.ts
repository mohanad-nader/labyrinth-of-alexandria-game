import { TestBed } from '@angular/core/testing';
import { CharacterManifest } from '../models/character.model';
import { CharacterService } from './character.service';

const anim = (n: string) => ({ frames: [`frames/${n}_0.png`, `frames/${n}_1.png`], fps: 8, loop: true });
const dummy = (over: Partial<CharacterManifest> = {}): CharacterManifest => ({
  id: 'dummy', name: 'Dummy', author: 'test', frameSize: [64, 96], anchor: 'bottom-center', displayHeightTiles: 1.4,
  animations: { walk_down: anim('walk_down'), walk_right: anim('walk_right'), strike: anim('strike') },
  fallbacks: { fire: 'strike' }, ...over
});

describe('CharacterService', () => {
  let svc: CharacterService;
  beforeEach(() => { localStorage.removeItem('labyrinth.character'); svc = TestBed.inject(CharacterService); });
  afterEach(() => localStorage.removeItem('labyrinth.character'));

  it('adding a character needs no code: a dummy manifest resolves its own frames', () => {
    const m = dummy();
    expect(svc.frames(m, 'strike')).toEqual(['assets/characters/dummy/frames/strike_0.png', 'assets/characters/dummy/frames/strike_1.png']);
  });

  it('a missing animation falls back along the chain (fire -> strike)', () => {
    const r = svc.resolve(dummy(), 'fire');
    expect(r.resolvedName).toBe('strike');
    expect(r.frames.length).toBe(2);
  });

  it('an unknown animation with no fallback ends on walk_down instead of crashing', () => {
    expect(svc.resolve(dummy(), 'death').resolvedName).toBe('walk_down');
    expect(svc.frames(dummy(), 'death')[0]).toContain('walk_down_0');
  });

  it('mirrors left from right when only one side exists, and the other way round', () => {
    const left = svc.resolve(dummy(), 'walk_left');
    expect(left.mirror).toBeTrue();
    expect(left.resolvedName).toBe('walk_right');
    const m2 = dummy({ animations: { walk_left: anim('walk_left'), walk_down: anim('walk_down') } });
    expect(svc.resolve(m2, 'walk_right')).toEqual(jasmine.objectContaining({ mirror: true, resolvedName: 'walk_left' }));
    expect(svc.resolve(dummy(), 'walk_right').mirror).toBeFalse();
  });

  it('a fallback loop is cut off after a few hops', () => {
    const m = dummy({ fallbacks: { a: 'b', b: 'a' } });
    expect(svc.resolve(m, 'a').frames.length).toBeGreaterThan(0);
    expect(svc.frames(m, 'a')).toEqual(jasmine.any(Array));
  });

  it('a character with no animations at all yields an empty animation, never an exception', () => {
    expect(svc.resolve(dummy({ animations: {} }), 'walk_down').frames).toEqual([]);
  });

  it('selection is stored in the browser only and emitted', () => {
    const seen: string[] = [];
    svc.selected$.subscribe(v => seen.push(v));
    svc.select('dummy');
    expect(localStorage.getItem('labyrinth.character')).toBe('dummy');
    expect(seen[seen.length - 1]).toBe('dummy');
  });

  it('loads the shipped roster and the placeholder manifest satisfies the required animation set', async () => {
    const roster = await svc.roster();
    expect(roster.length).toBeGreaterThan(0);
    const m = roster[0];
    for (const name of ['walk_down', 'walk_left', 'walk_right', 'walk_up', 'parry', 'strike', 'dash', 'focus', 'hurt', 'blessing']) {
      expect(m.animations[name]).withContext(name).toBeDefined();
      expect(m.animations[name].frames.length).withContext(name).toBe(4);
    }
    expect(svc.resolve(m, 'fire').resolvedName).toBe('strike');       // the placeholder deliberately has no fire row
  });
});
