import { parseSeed } from './seed';

describe('parseSeed', () => {
  it('treats an empty field as "no seed"', () => {
    for (const empty of ['', '   ', null, undefined]) expect(parseSeed(empty)).toEqual({ kind: 'none' });
  });

  it('accepts whole numbers typed or rolled, as text or number', () => {
    expect(parseSeed('42')).toEqual({ kind: 'seed', value: 42 });
    expect(parseSeed(42)).toEqual({ kind: 'seed', value: 42 });
    expect(parseSeed(' 7 ')).toEqual({ kind: 'seed', value: 7 });
  });

  it('keeps 0 and negative seeds', () => {
    expect(parseSeed(0)).toEqual({ kind: 'seed', value: 0 });
    expect(parseSeed('-5')).toEqual({ kind: 'seed', value: -5 });
  });

  it('rejects decimals, text and numbers too big to be stored exactly', () => {
    for (const bad of ['1.5', 'abc', '12e', Number.MAX_SAFE_INTEGER + 2, Infinity, NaN]) {
      expect(parseSeed(bad)).toEqual({ kind: 'invalid' });
    }
  });
});
