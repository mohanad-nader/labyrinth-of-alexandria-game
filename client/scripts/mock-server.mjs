// Dev fixture, NOT the game: a tiny stand-in for the Spring server so WP-4 can be built and demoed alone.
// It implements the C0 REST contract with trivial movement and canned events. It contains no real game rules.
//   node scripts/mock-server.mjs [port] [--static dist/client]     (default port 8080; with --static it also serves the built client)
import { createServer } from 'node:http';
import { existsSync, readFileSync, statSync } from 'node:fs';
import { extname, join, resolve } from 'node:path';

const port = Number(process.argv[2] && !process.argv[2].startsWith('--') ? process.argv[2] : 8080);
const staticIdx = process.argv.indexOf('--static');
const staticDir = staticIdx > 0 ? resolve(process.argv[staticIdx + 1]) : null;

const W = 24, H = 18;
const cells = Array.from({ length: H }, (_, y) => Array.from({ length: W }, (_, x) => (x === 0 || y === 0 || x === W - 1 || y === H - 1 ? 'WALL' : 'FLOOR')));
for (let x = 3; x < 20; x += 4) for (let y = 2; y < 14; y++) if (y % 6 !== 0) cells[y][x] = 'WALL';
cells[1][1] = 'ENTRANCE'; cells[16][22] = 'EXIT'; cells[5][6] = 'WELL'; cells[9][10] = 'LOOPHOLE'; cells[12][14] = 'LOOPHOLE';
cells[3][5] = 'CRACKED_WALL'; cells[7][8] = 'RUBBLE';

const MAZES = [
  { id: 'catacombs-1', name: 'The Upper Gallery', sourceFormat: 'JSON', width: W, height: H, theme: 'PHARAONIC' },
  { id: 'catacombs-2', name: 'Hall of Caracalla', sourceFormat: 'JSON', width: W, height: H, theme: 'GREEK' },
  { id: 'catacombs-3', name: 'The Great Library', sourceFormat: 'JSON', width: W, height: H, theme: 'LIBRARY' },
  { id: 'maze-legacy', name: 'The Old Passage', sourceFormat: 'LEGACY_TXT', width: W, height: H, theme: 'CATACOMB' }
];
const LEVELS = [
  { id: 'EASY', displayName: 'EASY', description: 'Wandering Shades (2)', enemyCount: 2 },
  { id: 'MEDIUM', displayName: 'MEDIUM', description: 'Bronze Hounds (3)', enemyCount: 3 },
  { id: 'HARD', displayName: 'HARD', description: 'Anubis (4) BFS', enemyCount: 4 }
];
const DIRS = { UP: [0, -1], DOWN: [0, 1], LEFT: [-1, 0], RIGHT: [1, 0] };
const games = new Map();
let counter = 1;

const P = (x, y) => ({ x, y });
const ev = (type, data = {}) => ({ type, timestamp: Date.now(), data });
const walkable = (x, y) => cells[y]?.[x] && !['WALL', 'CRACKED_WALL', 'RUBBLE'].includes(cells[y][x]);

const RIFT_RANGE = 8, RIFT_BANISH_MIN = 6;

/** One bolt of a Rift Gun shot (same payload as the server's RiftFired.bolts[]): runs to a wall, the range limit or the first enemy. */
function riftBolt(g, from, direction) {
  const [dx, dy] = DIRS[direction];
  const path = [];
  let x = from.x, y = from.y, target = null;
  for (let i = 0; i < RIFT_RANGE && !target; i++) {
    x += dx; y += dy;
    if (!walkable(x, y)) break;
    path.push(P(x, y));
    target = g.enemies.find(e => e.position.x === x && e.position.y === y) ?? null;
  }
  const impact = path.at(-1) ?? from;
  if (!target) return { direction, path, impact, result: 'FIZZLE' };
  const dest = banishDestination(g, from);
  target.position = dest;
  target.staggered = 2;
  return { direction, path, impact, result: 'BANISHED', enemyId: target.id, dest };
}

/** First free floor cell at least RIFT_BANISH_MIN from the hero (the hero's own cell if the maze has none). */
function banishDestination(g, from) {
  for (let y = 1; y < H - 1; y++) for (let x = 1; x < W - 1; x++) {
    const free = cells[y][x] === 'FLOOR' && !g.enemies.some(e => e.position.x === x && e.position.y === y);
    if (free && Math.abs(x - from.x) + Math.abs(y - from.y) >= RIFT_BANISH_MIN) return P(x, y);
  }
  return from;
}

function hud(g) {
  const h = g.hero, bearing = Math.round((Math.atan2(22 - h.position.x, -(16 - h.position.y)) * 180) / Math.PI + 360) % 360;
  return { lives: h.lives, position: h.position, turnNumber: g.turnNumber, compassBearing: bearing, compassDirection: 'SE', gemsCollected: h.gemsCollected, level: g.level,
    status: g.ruleSet === 'DEPTHS' ? { soul: h.soul, maxSoul: 6, riftCharges: h.riftCharges, riftMax: 3, lampRadius: h.lampRadius, pickaxeCharges: h.pickaxeCharges, dashCooldown: h.dashCooldown, parryCooldown: h.parryCooldown, facing: h.facing, effects: h.effects } : null };
}
function dto(g, events = []) {
  return { gameId: g.id, playerName: g.playerName, maze: { ...g.maze, cells }, hero: { ...g.hero, maxLives: 5, soul: g.ruleSet === 'DEPTHS' ? g.hero.soul : undefined },
    enemies: g.enemies, gems: g.gems, status: g.status, turnNumber: g.turnNumber, level: g.level, seed: g.seed, hud: hud(g), events,
    ruleSet: g.ruleSet, pickups: g.pickups, hazards: g.hazards, ...(g.status !== 'IN_PROGRESS' ? { score: { gemsCollected: g.hero.gemsCollected, turnsTaken: g.turnNumber, livesRemaining: g.hero.lives, elapsedTimeMs: 12345 } } : {}) };
}
function create(body) {
  const id = 'g' + counter++;
  const maze = MAZES.find(m => m.id === body.mazeId) ?? MAZES[0];
  const g = { id, playerName: body.playerName, maze, level: body.level ?? 'EASY', seed: body.seed ?? 42, ruleSet: body.ruleSet ?? 'CLASSIC', status: 'IN_PROGRESS', turnNumber: 0,
    hero: { position: P(1, 1), lives: 3, gemsCollected: 0, facing: 'RIGHT', soul: 0, riftCharges: 1, lampRadius: 3, pickaxeCharges: 0, dashCooldown: 0, parryCooldown: 0, effects: [] },
    enemies: [{ id: 'enemy-1', position: P(8, 3), staggered: 0 }, { id: 'enemy-2', position: P(14, 10), staggered: 0 }],
    gems: [{ position: P(3, 1) }, { position: P(7, 12) }], pickups: [{ kind: 'PICKAXE', position: P(4, 1) }, { kind: 'ANKH', position: P(6, 1) }], hazards: [] };
  games.set(id, g);
  return g;
}
function act(g, spec) {
  const events = [];
  const h = g.hero;
  const dir = spec.direction ?? h.facing;
  const [dx, dy] = DIRS[dir] ?? [0, 0];
  const from = { ...h.position };
  const fail = (m) => { const e = new Error(m); e.status = 400; throw e; };
  if (spec.direction && !DIRS[spec.direction]) fail('Bad direction');
  switch ((spec.type ?? '').toUpperCase()) {
    case 'MOVE': {
      const to = P(from.x + dx, from.y + dy);
      if (!walkable(to.x, to.y)) fail('Blocked by stone wall: turn not consumed');
      h.facing = dir; h.position = to;
      events.push(ev('HeroMoved', { from, to, direction: dir, compassBearing: 135, compassDirection: 'SE' }));
      break;
    }
    case 'DASH': {
      if (h.dashCooldown > 0) fail('Dash is cooling down');
      const over = P(from.x + dx, from.y + dy), to = P(from.x + 2 * dx, from.y + 2 * dy);
      if (!walkable(over.x, over.y) || !walkable(to.x, to.y)) fail('Cannot dash into a wall');
      h.facing = dir; h.position = to; h.dashCooldown = 3;
      events.push(ev('Dashed', { from, to, over, slain: [] }));
      break;
    }
    case 'STRIKE': {
      const target = P(from.x + dx, from.y + dy);
      const c = cells[target.y]?.[target.x];
      if (c === 'CRACKED_WALL') { if (h.pickaxeCharges < 1) fail('You need a pickaxe charge'); h.pickaxeCharges--; cells[target.y][target.x] = 'FLOOR'; events.push(ev('Struck', { from, target, result: 'WALL' }), ev('WallBroken', { pos: target, chargesLeft: h.pickaxeCharges })); }
      else if (c === 'RUBBLE') { cells[target.y][target.x] = 'FLOOR'; events.push(ev('Struck', { from, target, result: 'RUBBLE' }), ev('RubbleCleared', { pos: target })); }
      else { const en = g.enemies.find(e => e.position.x === target.x && e.position.y === target.y); events.push(ev('Struck', { from, target, result: en ? 'ENEMY' : 'WHIFF', ...(en ? { enemyId: en.id } : {}) })); if (en) { en.staggered = 1; h.soul = Math.min(6, h.soul + 1); } }
      break;
    }
    case 'PARRY': if (h.parryCooldown > 0) fail('Parry is cooling down'); h.parryCooldown = 2; events.push(ev('ParryStance')); break;
    case 'FOCUS': if (h.soul < 3) fail('Not enough Soul'); h.soul -= 3; h.lives = Math.min(5, h.lives + 1); events.push(ev('Focused', { lives: h.lives, soul: h.soul })); break;
    case 'FIRE': {
      if (h.riftCharges < 1) fail('Rift Gun is empty: collect a gem');
      h.riftCharges--;
      const bolts = Object.keys(DIRS).map(d => riftBolt(g, from, d));
      events.push(ev('RiftFired', { from, bolts }));
      break;
    }
    default: fail('Unknown or disabled action: ' + spec.type);
  }
  const here = cells[h.position.y][h.position.x];
  const gi = g.gems.findIndex(q => q.position.x === h.position.x && q.position.y === h.position.y);
  if (gi >= 0) { g.gems.splice(gi, 1); h.gemsCollected++; h.lives = Math.min(5, h.lives + 1); events.push(ev('GemCollected', { position: h.position, currentLives: h.lives, totalGems: h.gemsCollected })); if (g.ruleSet === 'DEPTHS') { h.riftCharges = Math.min(3, h.riftCharges + 1); events.push(ev('ArtifactCharged', { charges: h.riftCharges, max: 3, gemPos: h.position })); } }
  const pi = g.pickups.findIndex(q => q.position.x === h.position.x && q.position.y === h.position.y);
  if (pi >= 0 && g.ruleSet === 'DEPTHS') { const p = g.pickups.splice(pi, 1)[0]; if (p.kind === 'PICKAXE') h.pickaxeCharges = 3; else h.effects = [{ id: 'SUN_BLESSED', turnsLeft: 6 }]; events.push(ev('PickupCollected', { kind: p.kind, pos: h.position, ...(p.kind === 'PICKAXE' ? { pickaxeCharges: 3 } : {}) })); if (p.kind === 'ANKH') events.push(ev('EffectApplied', { id: 'SUN_BLESSED', turns: 6 })); }
  if (here === 'LOOPHOLE') { const to = h.position.x === 10 ? P(14, 12) : P(10, 9); events.push(ev('TeleportedThroughLoophole', { from: h.position, to })); h.position = to; }
  if (here === 'WELL') { h.lives--; h.position = P(1, 1); events.push(ev('LifeLost', { currentLives: h.lives, cause: 'WELL', respawnPosition: P(1, 1) })); }
  for (const e of g.enemies) { if (e.staggered > 0) { e.staggered--; continue; } const d = Object.values(DIRS)[(g.turnNumber + e.id.length) % 4]; if (walkable(e.position.x + d[0], e.position.y + d[1])) { const f = { ...e.position }; e.position = P(f.x + d[0], f.y + d[1]); events.push(ev('EnemyMoved', { enemyId: e.id, from: f, to: e.position })); } }
  if (g.enemies.some(e => e.position.x === h.position.x && e.position.y === h.position.y) && g.ruleSet === 'CLASSIC') { h.lives--; h.position = P(1, 1); events.push(ev('LifeLost', { currentLives: h.lives, cause: 'ENEMY', respawnPosition: P(1, 1) })); }
  if (h.lives <= 0) { g.status = 'LOST'; events.push(ev('GameEnded', { result: 'LOST' })); }
  if (here === 'EXIT') { g.status = 'WON'; events.push(ev('GameEnded', { result: 'WON' })); }
  h.dashCooldown = Math.max(0, h.dashCooldown - (spec.type === 'DASH' ? 0 : 1)); h.parryCooldown = Math.max(0, h.parryCooldown - (spec.type === 'PARRY' ? 0 : 1));
  g.turnNumber++;
  if (g.ruleSet === 'DEPTHS' && g.turnNumber === 4) { g.hazards = [{ kind: 'CAVE_IN', position: P(h.position.x + 1, h.position.y), turnsLeft: 2 }]; events.push(ev('CaveInWarned', { cells: [P(h.position.x + 1, h.position.y)], turnsLeft: 2 })); }
  else if (g.hazards.length) { const hz = g.hazards[0]; if (--hz.turnsLeft <= 0) { events.push(ev('CaveInStruck', { cells: [hz.position], rubble: [hz.position], crushedHero: false, dust: true })); g.hazards = []; h.effects = [{ id: 'LAMP_GUTTER', turnsLeft: 4 }]; h.lampRadius = 1; events.push(ev('EffectApplied', { id: 'LAMP_GUTTER', turns: 4 })); } }
  else if (h.lampRadius === 1 && g.turnNumber > 9) { h.lampRadius = 3; h.effects = []; events.push(ev('EffectExpired', { id: 'LAMP_GUTTER' })); }
  events.push(ev('TurnCompleted', { turnNumber: g.turnNumber, status: g.status, compassBearing: 135, compassDirection: 'SE' }));
  return events;
}

const MIME = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json', '.png': 'image/png', '.svg': 'image/svg+xml', '.ico': 'image/x-icon' };
const send = (res, code, body) => { res.writeHead(code, { 'Content-Type': 'application/json' }); res.end(JSON.stringify(body)); };
const err = (res, code, message) => send(res, code, { status: code, error: code === 404 ? 'NOT_FOUND' : code === 409 ? 'GAME_FINISHED' : 'ILLEGAL_MOVE', message, timestamp: new Date().toISOString() });

createServer(async (req, res) => {
  const url = new URL(req.url, 'http://x');
  if (url.pathname.startsWith('/api/')) {
    let body = ''; for await (const c of req) body += c; const json = body ? JSON.parse(body) : {};
    const parts = url.pathname.split('/').filter(Boolean);        // api, games, id, action
    try {
      if (req.method === 'GET' && parts[1] === 'mazes') return send(res, 200, MAZES);
      if (req.method === 'GET' && parts[1] === 'levels') return send(res, 200, LEVELS);
      if (req.method === 'POST' && parts[1] === 'games' && parts.length === 2) { const g = create(json); return send(res, 201, dto(g, [ev('GameStarted', { levelId: g.level, heroPosition: g.hero.position, lives: 3, compassBearing: 135, compassDirection: 'SE' })])); }
      const g = games.get(parts[2]);
      if (parts[1] === 'games' && !g) return err(res, 404, 'Game not found');
      if (req.method === 'GET' && parts.length === 3) return send(res, 200, dto(g));
      if (req.method === 'GET' && parts[3] === 'hud') return send(res, 200, hud(g));
      if (req.method === 'POST' && parts[3] === 'restart') { const n = create({ playerName: g.playerName, mazeId: g.maze.id, level: g.level, seed: g.seed, ruleSet: g.ruleSet }); games.delete(g.id); return send(res, 200, dto(n, [ev('GameStarted', { levelId: n.level, heroPosition: n.hero.position, lives: 3 })])); }
      if (req.method === 'POST' && (parts[3] === 'moves' || parts[3] === 'actions')) {
        if (g.status !== 'IN_PROGRESS') return err(res, 409, 'Game is already finished');
        const spec = parts[3] === 'moves' ? { type: 'MOVE', direction: json.direction } : json;
        try { const events = act(g, spec); return send(res, 200, dto(g, events)); } catch (e) { return err(res, e.status ?? 500, e.message); }
      }
      return err(res, 404, 'No such endpoint');
    } catch (e) { return err(res, 500, String(e)); }
  }
  if (staticDir) {
    let f = join(staticDir, decodeURIComponent(url.pathname));
    if (!existsSync(f) || statSync(f).isDirectory()) f = join(staticDir, 'index.html');
    res.writeHead(200, { 'Content-Type': MIME[extname(f)] ?? 'application/octet-stream' });
    return res.end(readFileSync(f));
  }
  res.writeHead(404); res.end();
}).listen(port, () => console.log(`[mock-server] http://localhost:${port}  (api${staticDir ? ' + static ' + staticDir : ''})`));
