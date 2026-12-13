/** What the seed field of the menu holds. */
export type SeedInput =
  | { kind: 'none' }                       // left empty: the server picks a seed
  | { kind: 'seed'; value: number }        // a usable seed
  | { kind: 'invalid' };                   // typed, but not a whole number the server can store exactly

/**
 * Reads the menu's seed field. A seed must be a whole number that a JSON number carries exactly,
 * otherwise the server would receive a different seed than the one shown on screen.
 *
 * @param raw the field's model value: a string, a number, or null while the number input is empty or invalid
 */
export function parseSeed(raw: unknown): SeedInput {
  const text = String(raw ?? '').trim();
  if (text === '') return { kind: 'none' };
  const value = Number(text);
  return Number.isSafeInteger(value) ? { kind: 'seed', value } : { kind: 'invalid' };
}
