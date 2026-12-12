import { TestBed } from '@angular/core/testing';
import { GameState } from '../models/game-state.model';
import { LightingLayerComponent } from '../components/lighting-layer/lighting-layer.component';
import { MazeRenderService } from './maze-render.service';

const mk = (lamp?: number, hx = 5, hy = 5): GameState => ({
  gameId: 'g', playerName: 'p', status: 'IN_PROGRESS', turnNumber: 0, level: 'EASY', seed: 1, events: [],
  maze: { id: 'm', name: 'm', width: 12, height: 12, cells: Array.from({ length: 12 }, () => Array(12).fill('FLOOR')) },
  hero: { position: { x: hx, y: hy }, lives: 3, maxLives: 5, gemsCollected: 0, ...(lamp !== undefined ? { lampRadius: lamp } : {}) },
  enemies: [{ id: 'e', position: { x: 5, y: 9 } }], gems: [],
  hud: { lives: 3, position: { x: hx, y: hy }, turnNumber: 0, compassBearing: 0, compassDirection: 'N', gemsCollected: 0, level: 'EASY' }
});

describe('MazeRenderService: the lamp radius is a SERVER value', () => {
  let r: MazeRenderService;
  beforeEach(() => (r = TestBed.inject(MazeRenderService)));

  it('uses HeroDto.lampRadius, falling back to 3 only when the server sends none', () => {
    expect(r.radius(mk())).toBe(3);
    expect(r.radius(mk(1))).toBe(1);
    expect(r.radius(mk(0))).toBe(0);
  });

  it('Lamp Gutter (radius 1) shrinks what is lit; the rest becomes memory only if it was seen before', () => {
    const a = mk(3); r.recordVisibleCells(a);
    expect(r.getVisibility(5, 8, a)).toBe('lit');
    const b = mk(1); r.recordVisibleCells(b);
    expect(r.getVisibility(5, 8, b)).toBe('memory');
    expect(r.getVisibility(5, 6, b)).toBe('lit');
    expect(r.getVisibility(11, 11, b)).toBe('hidden');
  });

  it('flare map and finished games light everything', () => {
    const a = mk(1);
    r.toggleFlare();
    expect(r.getVisibility(0, 0, a)).toBe('lit');
    r.toggleFlare();
    expect(r.getVisibility(0, 0, { ...a, status: 'WON' })).toBe('lit');
  });

  it('enemy echo shows 1-2 tiles beyond the lamp, follows the lamp radius, and is off under flare', () => {
    expect(r.isEnemySoundEcho(5, 9, mk(3))).toBeTrue();      // distance 4: just past radius 3
    expect(r.isEnemySoundEcho(5, 9, mk(1))).toBeFalse();     // distance 4 > 1 + 2
    r.toggleFlare();
    expect(r.isEnemySoundEcho(5, 9, mk(3))).toBeFalse();
  });

  it('memory resets per game', () => {
    const a = mk(3); r.recordVisibleCells(a);
    expect(r.isExplored('g', 5, 5)).toBeTrue();
    r.resetMemory('g');
    expect(r.isExplored('g', 5, 5)).toBeFalse();
  });
});

describe('LightingLayer radius easing', () => {
  it('moves toward the server radius over ~300 ms and never overshoots', () => {
    let r = 3;
    for (let i = 0; i < 5; i++) r = LightingLayerComponent.ease(r, 1, 16);
    expect(r).toBeLessThan(3);
    expect(r).toBeGreaterThan(1);
    expect(LightingLayerComponent.ease(3, 1, 300)).toBe(1);
    expect(LightingLayerComponent.ease(3, 1, 1000)).toBe(1);
  });
});
