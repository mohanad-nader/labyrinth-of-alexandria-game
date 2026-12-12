/**
 * Deterministic cell hash used ONLY for presentation (decor, torches, floor variants).
 * Same (x, y) gives the same value on every machine, so the maze looks identical in every run and replay.
 */
export function hash(x: number, y: number): number {
  let h = Math.imul(x | 0, 73856093) ^ Math.imul(y | 0, 19349663);
  h ^= h >>> 13;
  h = Math.imul(h, 0x5bd1e995);
  h ^= h >>> 15;
  return h >>> 0;
}

/** Torch flicker phase in seconds: torches never animate in unison. */
export function torchPhase(x: number, y: number): number {
  return (hash(x, y) % 4) / 8;
}

/** Wall cells touching a walkable cell and passing the % 5 test use the decorated wall tile. */
export function isDecor(x: number, y: number): boolean {
  return hash(x, y) % 5 === 0;
}

/** Wall cells touching a walkable cell and passing the % 7 test also get a torch. */
export function isTorchSpot(x: number, y: number): boolean {
  return hash(x, y) % 7 === 0;
}
