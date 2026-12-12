import { TestBed } from '@angular/core/testing';
import { CameraService, cameraTarget, TILE } from './camera.service';

describe('CameraService', () => {
  let cam: CameraService;
  beforeEach(() => { cam = TestBed.inject(CameraService); cam.configure(40, 40); });

  it('shows a 15x11 viewport on a big maze and the whole maze on a small one', () => {
    expect([cam.viewCols, cam.viewRows]).toEqual([15, 11]);
    cam.configure(12, 10);
    expect([cam.viewCols, cam.viewRows]).toEqual([12, 10]);
    expect(cam.bounds.maxX).toBe(0);
    expect(cam.bounds.maxY).toBe(0);
  });

  it('snapTo centres on the hero but clamps to the maze edges', () => {
    cam.snapTo(1, 1, 'DOWN');
    expect([cam.x, cam.y]).toEqual([0, 0]);
    cam.snapTo(39, 39, 'DOWN');
    expect(cam.x).toBe(cam.bounds.maxX);
    expect(cam.y).toBe(cam.bounds.maxY);
    cam.snapTo(20, 20, 'DOWN');
    expect(cam.x).toBeGreaterThan(0);
  });

  it('dead zone: small hero moves do not move the camera, big ones do', () => {
    const b = cam.bounds;
    const cur = { x: 10 * TILE, y: 10 * TILE };
    const centreTileX = (cur.x + (15 * TILE) / 2 - TILE / 2) / TILE;
    const still = cameraTarget(centreTileX * TILE + 20, 15 * TILE, cur, b, undefined);
    expect(still.x).toBe(cur.x);
    const moved = cameraTarget((centreTileX + 3) * TILE, 15 * TILE, cur, b, undefined);
    expect(moved.x).toBeGreaterThan(cur.x);
  });

  it('leads in the facing direction', () => {
    const b = cam.bounds, cur = { x: 10 * TILE, y: 10 * TILE };
    const heroX = (10 + 7) * TILE, heroY = (10 + 5) * TILE;
    const right = cameraTarget(heroX + 2 * TILE, heroY, cur, b, 'RIGHT');
    const left = cameraTarget(heroX + 2 * TILE, heroY, cur, b, 'LEFT');
    expect(right.x).toBeGreaterThan(left.x);
  });

  it('hero walks one tile per ~90 ms and then stops moving', () => {
    cam.snapTo(5, 5, 'RIGHT');
    cam.setHero(6, 5, 'RIGHT');
    expect(cam.isMoving).toBeTrue();
    cam.update(45);
    expect(cam.heroX).toBeCloseTo(5 * TILE + TILE / 2, 3);
    cam.update(45);
    expect(cam.heroX).toBe(6 * TILE);
    expect(cam.isMoving).toBeFalse();
  });

  it('long jumps (loophole, respawn) snap instead of sliding across the map', () => {
    cam.snapTo(2, 2, 'DOWN');
    cam.setHero(30, 25, 'DOWN');
    expect([cam.heroX, cam.heroY]).toEqual([30 * TILE, 25 * TILE]);
    expect(cam.isMoving).toBeFalse();
  });

  it('the camera eases toward its target instead of snapping', () => {
    cam.snapTo(10, 10, 'DOWN');
    const before = cam.x;
    cam.setHero(14, 10, 'RIGHT');
    cam.update(16);
    const after1 = cam.x;
    for (let i = 0; i < 20; i++) cam.update(16);
    expect(after1).toBeGreaterThanOrEqual(before);
    expect(cam.x).toBeGreaterThan(after1);
  });

  it('shake offsets stay within the requested amplitude and die out', () => {
    cam.addShake(6, 100);
    let max = 0;
    for (let i = 0; i < 5; i++) { cam.update(16); max = Math.max(max, Math.abs(cam.shakeX), Math.abs(cam.shakeY)); }
    expect(max).toBeLessThanOrEqual(6);
    for (let i = 0; i < 10; i++) cam.update(16);
    expect([cam.shakeX, cam.shakeY]).toEqual([0, 0]);
  });

  it('toView maps a tile to viewport pixels', () => {
    cam.snapTo(1, 1, 'DOWN');
    expect(cam.toView(3, 2)).toEqual({ x: 3 * TILE - cam.x, y: 2 * TILE - cam.y });
  });
});
