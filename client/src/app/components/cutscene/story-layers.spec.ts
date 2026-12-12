import { LAYER_NAMES } from './story-layers';
import { StoryScript } from '../../models/story.model';

describe('intro.json', () => {
  let script: StoryScript;
  beforeAll(async () => { script = await (await fetch('assets/story/intro.json')).json(); });

  it('has 6 panels totalling about 45 seconds', () => {
    expect(script.panels.length).toBe(6);
    const total = script.panels.reduce((a, p) => a + p.ms, 0);
    expect(total).toBeGreaterThan(35000);
    expect(total).toBeLessThan(50000);
  });

  it('every panel only references layers that exist', () => {
    for (const p of script.panels) for (const l of p.layers) expect(LAYER_NAMES).withContext(`${p.id} -> ${l}`).toContain(l);
  });

  it('each panel has 1-2 short lines and only the last panel ends the story', () => {
    script.panels.forEach((p, i) => {
      expect(p.text.length).toBeGreaterThanOrEqual(1);
      expect(p.text.length).toBeLessThanOrEqual(2);
      expect(!!p.end).toBe(i === script.panels.length - 1);
    });
  });

  it('carries the donkey epilogue and a version for the seen-flag', () => {
    expect(script.version).toBeGreaterThanOrEqual(1);
    expect(script.epilogue_after_first_win?.text.join(' ')).toContain('donkey');
  });
});
