/** Shadow width (as a fraction of a tile) at the first warning turn. */
export const SHADOW_MIN_SCALE = 0.35;
/** Shadow width (as a fraction of a tile) on the last warning turn, right before the rock falls. */
export const SHADOW_MAX_SCALE = 1;

/**
 * How big the falling-rock shadow is drawn: small when the warning starts, full size on the last
 * turn before the rock lands. Sizes in between grow evenly, so longer warnings keep working.
 *
 * @param turnsLeft    turns until the rock falls (the last visible turn is 1)
 * @param warningTurns full warning length the hazard started with
 * @returns scale between {@link SHADOW_MIN_SCALE} and {@link SHADOW_MAX_SCALE}
 */
export function rockShadowScale(turnsLeft: number, warningTurns: number): number {
  if (warningTurns <= 1) return SHADOW_MAX_SCALE;
  const progress = (warningTurns - turnsLeft) / (warningTurns - 1);
  const clamped = Math.min(1, Math.max(0, progress));
  return SHADOW_MIN_SCALE + (SHADOW_MAX_SCALE - SHADOW_MIN_SCALE) * clamped;
}
