import { TestBed } from '@angular/core/testing';
import { CellType } from '../models/enums';
import { THEMES } from '../data/theme-profile';
import { hash, isDecor, isTorchSpot } from '../util/hash';
import { ThemeService } from './theme.service';

describe('ThemeService', () => {
  let t: ThemeService;
  beforeEach(() => (t = TestBed.inject(ThemeService)));

  it('hash is deterministic and spreads over 0..3 for floor variants', () => {
    expect(hash(3, 4)).toBe(hash(3, 4));
    const seen = new Set<number>();
    for (let x = 0; x < 20; x++) for (let y = 0; y < 20; y++) seen.add(hash(x, y) % 4);
    expect(seen.size).toBe(4);
  });

  it('maps every cell type to a tile URL in the theme folder (or shared)', () => {
    const cells: CellType[] = ['WALL', 'FLOOR', 'ENTRANCE', 'EXIT', 'WELL', 'LOOPHOLE', 'CRACKED_WALL', 'RUBBLE'];
    for (const c of cells) {
      const url = t.spriteFor('GREEK', c, 2, 3);
      expect(url).toMatch(/^assets\/tiles_hd\/(greek|shared)\/[a-z_0-9]+\.png$/);
    }
  });

  it('exit and loophole are shared; loophole follows the frame', () => {
    expect(t.spriteFor('LIBRARY', 'EXIT', 0, 0)).toBe('assets/tiles_hd/shared/exit.png');
    expect(t.spriteFor('LIBRARY', 'LOOPHOLE', 0, 0, 2)).toBe('assets/tiles_hd/shared/loophole_2.png');
    expect(t.spriteFor('LIBRARY', 'LOOPHOLE', 0, 0, 6)).toBe('assets/tiles_hd/shared/loophole_2.png');
  });

  it('wall uses the decor tile exactly when hash % 5 == 0', () => {
    for (let x = 0; x < 12; x++) for (let y = 0; y < 12; y++) {
      const url = t.spriteFor('PHARAONIC', 'WALL', x, y);
      expect(url.endsWith(isDecor(x, y) ? 'wall_decor.png' : 'wall.png')).toBeTrue();
    }
  });

  it('floor picks floor_<hash % 4>', () => {
    expect(t.spriteFor('CATACOMB', 'FLOOR', 5, 7)).toBe(`assets/tiles_hd/catacomb/floor_${hash(5, 7) % 4}.png`);
  });

  it('missing or unknown theme falls back to the catacomb look', () => {
    expect(t.spriteFor(undefined, 'WALL', 1, 1)).toContain('/catacomb/');
    expect(t.spriteFor('ATLANTIS', 'WALL', 1, 1)).toContain('/catacomb/');
    expect(t.profile(undefined).id).toBe('CATACOMB');
  });

  it('ambient tint and lore come from the ThemeProfile (Master Plan 25)', () => {
    expect(t.tint('PHARAONIC')).toBe(THEMES.PHARAONIC.tint);
    expect(THEMES.LIBRARY.lore).toBe('Where knowledge fell.');
    expect(THEMES.CATACOMB.lore).toBe('What the city forgot.');
    expect(THEMES.LIBRARY.particles.kind).toBe('pages');
    expect(Object.keys(THEMES).sort()).toEqual(['CATACOMB', 'GREEK', 'LIBRARY', 'PHARAONIC']);
  });

  it('atlas key mapping (Blueprint 14.6): catacomb has no decor key, themes use the _<theme> suffix', () => {
    let x = 0; while (!isDecor(x, 0)) x++;
    expect(t.atlasKeyFor('CATACOMB', 'WALL', x, 0).key).toBe('wall');
    expect(t.atlasKeyFor('GREEK', 'WALL', x, 0).key).toBe('wall_greek_decor');
    expect(t.atlasKeyFor('LIBRARY', 'FLOOR', 1, 1)).toEqual({ key: 'floor_library', frame: hash(1, 1) % 4 });
    expect(t.atlasKeyFor('CATACOMB', 'CRACKED_WALL', 0, 0).key).toBe('wall_cracked');
    expect(t.atlasKeyFor('CATACOMB', 'LOOPHOLE', 0, 0).key).toBe('loophole');
  });

  it('a torch needs a wall that touches walkable floor and passes the % 7 test', () => {
    const cells: CellType[][] = Array.from({ length: 30 }, (_, y) => Array.from({ length: 30 }, (_, x) => (x === 0 || y === 0 || x === 29 || y === 29 ? 'WALL' : 'FLOOR')));
    let found = 0;
    for (let x = 1; x < 29; x++) {          // corners have no walkable neighbour
      expect(t.torchHere(cells, x, 0)).toBe(isTorchSpot(x, 0));      // border wall touches floor below
      expect(t.torchHere(cells, x, 15)).toBeFalse();                 // floor cells never carry torches
      if (t.torchHere(cells, x, 0)) found++;
    }
    expect(found).toBeGreaterThan(0);
    expect(t.torchHere([['WALL', 'WALL'], ['WALL', 'WALL']], 0, 0)).toBeFalse();   // buried wall: no neighbour, no torch
  });
});
