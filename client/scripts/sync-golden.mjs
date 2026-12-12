// Copies the server's golden trace into the Karma test assets so fx-coverage.spec.ts reads the REAL file.
// If the server file is not there yet (WP-3 not merged), the bundled sample stays in place.
import { copyFileSync, existsSync, mkdirSync, readFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const src = resolve(here, '../../server/src/test/resources/golden/depths-42.json');
const dst = resolve(here, '../src/test-assets/golden/depths-42.json');

mkdirSync(dirname(dst), { recursive: true });
// the server ships an empty [] until someone records it (mvn test -Dtest=GoldenTraceTest -Dgolden.record=true)
const recorded = existsSync(src) && JSON.parse(readFileSync(src, 'utf8')).length > 0;
if (recorded) {
  copyFileSync(src, dst);
  console.log('[sync-golden] copied server golden trace ->', dst);
} else {
  console.log('[sync-golden] server golden trace missing or still empty, keeping bundled sample:', dst);
}
