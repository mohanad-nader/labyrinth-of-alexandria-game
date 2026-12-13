import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { KeyboardService } from './keyboard.service';

describe('KeyboardService key map', () => {
  let k: KeyboardService;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideRouter([])] });
    k = TestBed.inject(KeyboardService);
  });
  const key = (key: string, shiftKey = false) => k.actionFor({ key, shiftKey });

  it('arrows and WASD move', () => {
    expect(key('ArrowUp')).toEqual({ type: 'MOVE', direction: 'UP' });
    expect(key('a')).toEqual({ type: 'MOVE', direction: 'LEFT' });
    expect(key('s')).toEqual({ type: 'MOVE', direction: 'DOWN' });
    expect(key('d')).toEqual({ type: 'MOVE', direction: 'RIGHT' });
  });

  it('Shift + direction dashes (arrows and capital WASD)', () => {
    expect(key('ArrowRight', true)).toEqual({ type: 'DASH', direction: 'RIGHT' });
    expect(key('W', true)).toEqual({ type: 'DASH', direction: 'UP' });
  });

  it('J strike, K parry, H focus, L fire (no direction: strike and parry use hero.facing, the Rift Gun fires all four ways)', () => {
    expect(key('j')).toEqual({ type: 'STRIKE' });
    expect(key('K')).toEqual({ type: 'PARRY' });
    expect(key('h')).toEqual({ type: 'SPECIAL' });
    expect(key('g')).toEqual({ type: 'FOCUS' });
    expect(key('l')).toEqual({ type: 'FIRE' });
  });

  it('F and R are not actions (flare map / restart are handled separately); other keys are ignored', () => {
    expect(key('f')).toBeNull();
    expect(key('r')).toBeNull();
    expect(key('x')).toBeNull();
    expect(key('Escape')).toBeNull();
  });
});
