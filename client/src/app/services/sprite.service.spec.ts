import { TestBed } from '@angular/core/testing';
import { Atlas, SpriteService } from './sprite.service';

const ATLAS: Atlas = { tile: 16, anims: {
  wall: { row: 0, frames: 1, fps: 0, loop: true },
  floor: { row: 3, frames: 4, fps: 0, loop: true },
  torch: { row: 20, frames: 4, fps: 8, loop: true },
  slash: { row: 24, frames: 3, fps: 24, loop: false }
} };

describe('SpriteService', () => {
  let s: SpriteService;
  beforeEach(() => { s = TestBed.inject(SpriteService); s.setAtlas(ATLAS); });

  it('animated sprite uses CSS steps() over frames/fps seconds and a per-instance negative delay', () => {
    const st = s.style('torch', { phase: 0.25 });
    expect(st['animation']).toBe('spr-4 0.5s steps(4) infinite');
    expect(st['animationDelay']).toBe('-0.25s');
    expect(st['transform']).toBe('scale(3)');
    expect(st['imageRendering']).toBe('pixelated');
    expect(st['backgroundPositionY']).toBe('-320px');
  });

  it('non-looping fx play once and hold the last frame', () => {
    expect(s.style('slash')['animation']).toBe('spr-3 0.125s steps(3) 1 forwards');
  });

  it('static strips and variants pick a frame instead of animating', () => {
    const st = s.style('floor', { frame: 2, scale: 4 });
    expect(st['animation']).toBeUndefined();
    expect(st['backgroundPositionX']).toBe('-32px');
    expect(st['transform']).toBe('scale(4)');
  });

  it('unknown key renders nothing instead of throwing', () => {
    expect(s.style('nope')).toEqual({ display: 'none' });
    expect(s.has('nope')).toBeFalse();
  });

  it('frameAt loops looping animations and holds the end of one-shots', () => {
    expect(s.frameAt('torch', 0)).toBe(0);
    expect(s.frameAt('torch', 130)).toBe(1);
    expect(s.frameAt('torch', 1000)).toBe(0);          // 8 frames elapsed -> wraps
    expect(s.frameAt('slash', 10_000)).toBe(2);
    expect(s.frameAt('wall', 5000)).toBe(0);
  });

  it('ships an atlas that honours the C0 contract: 44 animations / 109 frames', async () => {
    const atlas: Atlas = await (await fetch('assets/sprites/atlas.json')).json();
    const keys = Object.keys(atlas.anims);
    expect(keys.length).toBe(44);
    expect(keys.reduce((n, k) => n + atlas.anims[k].frames, 0)).toBe(109);
    for (const k of ['wall', 'wall_cracked', 'rubble', 'floor', 'entrance', 'exit', 'well', 'loophole', 'torch', 'brazier', 'lantern_flame',
                     'slash', 'parry_ring', 'dash_trail', 'dust_puff', 'spark', 'rock', 'telegraph', 'heart', 'soul_orb',
                     'rift_gun', 'rift_gun_empty', 'rift_bolt', 'rift_impact', 'wall_pharaonic', 'wall_greek_decor', 'floor_library']) {
      expect(keys).withContext(k).toContain(k);
    }
  });
});
