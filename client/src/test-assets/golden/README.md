# Golden trace

`depths-42.json` here is a SAMPLE written by WP-4 so the client tests run before WP-3 merges.
`npm test` runs `scripts/sync-golden.mjs`, which overwrites this file with the real
`server/src/test/resources/golden/depths-42.json` whenever that file exists.
Format: a JSON array of `{ "type": "<event class name>", "payload": { ... } }`, one entry per event, in order.
