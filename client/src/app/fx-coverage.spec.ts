import { TestBed } from '@angular/core/testing';
import { FxTimelineService, KNOWN_EVENT_TYPES, NO_FX_NEEDED } from './services/fx-timeline.service';

/**
 * The one test that catches cross-agent drift (Blueprint 16.2): load the server's golden trace and assert that every event
 * `type` has either an FxTimeline handler or is explicitly listed as "no FX needed". A new server event that WP-4 does not
 * handle fails CI immediately.
 */
describe('fx-coverage (golden trace)', () => {
  let fx: FxTimelineService;
  let golden: { type: string; payload?: unknown }[] = [];

  beforeAll(async () => {
    const res = await fetch('test-assets/golden/depths-42.json');
    expect(res.ok).withContext('golden/depths-42.json must be served as a test asset (run npm run sync-golden)').toBeTrue();
    const raw = await res.json();
    golden = Array.isArray(raw) ? raw : raw.events;
  });

  beforeEach(() => { fx = TestBed.inject(FxTimelineService); });

  it('loads a non-empty golden trace', () => {
    expect(golden.length).toBeGreaterThan(0);
  });

  it('every event type in the golden trace has a handler or is listed as no-FX-needed', () => {
    const uncovered = [...new Set(golden.map(e => e.type))].filter(t => !fx.isCovered(t));
    expect(uncovered).withContext('events with no FX handler: ' + uncovered.join(', ')).toEqual([]);
  });

  it('every event type in the C0 catalogue is covered too (not only the ones the golden script happens to produce)', () => {
    const uncovered = KNOWN_EVENT_TYPES.filter(t => !fx.isCovered(t));
    expect(uncovered).toEqual([]);
  });

  it('the no-FX list only names real catalogue events and never duplicates a handler', () => {
    for (const t of NO_FX_NEEDED) {
      expect(KNOWN_EVENT_TYPES).withContext(t).toContain(t);
      expect(fx.handledTypes()).withContext(`${t} is both handled and listed as no-FX`).not.toContain(t);
    }
  });

  it('every handler belongs to a catalogue event (no typos silently never firing)', () => {
    for (const t of fx.handledTypes()) expect(KNOWN_EVENT_TYPES).withContext(t).toContain(t);
  });
});
