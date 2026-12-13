import { rockShadowScale, SHADOW_MAX_SCALE, SHADOW_MIN_SCALE } from './rock-shadow';

describe('rockShadowScale', () => {
  it('is small on the first warning turn and full size on the last', () => {
    expect(rockShadowScale(2, 2)).toBe(SHADOW_MIN_SCALE);
    expect(rockShadowScale(1, 2)).toBe(SHADOW_MAX_SCALE);
  });

  it('grows evenly across a longer warning', () => {
    const sizes = [4, 3, 2, 1].map(t => rockShadowScale(t, 4));
    expect(sizes[0]).toBe(SHADOW_MIN_SCALE);
    expect(sizes[3]).toBe(SHADOW_MAX_SCALE);
    expect(sizes[1]).toBeGreaterThan(sizes[0]);
    expect(sizes[2]).toBeGreaterThan(sizes[1]);
    expect(sizes[3]).toBeGreaterThan(sizes[2]);
  });

  it('is full size when the warning is a single turn', () => {
    expect(rockShadowScale(1, 1)).toBe(SHADOW_MAX_SCALE);
  });

  it('never leaves the min/max range for out-of-range input', () => {
    expect(rockShadowScale(9, 2)).toBe(SHADOW_MIN_SCALE);
    expect(rockShadowScale(0, 2)).toBe(SHADOW_MAX_SCALE);
  });
});
