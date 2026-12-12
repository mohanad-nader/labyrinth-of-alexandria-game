# 🏛️ The Labyrinth of Alexandria

A turn-based maze escape game set in the catacombs beneath Alexandria. Reach an exit while guardians hunt you, wells swallow you and collapsed passages throw you across the map.

Course project for **CSE 223: Programming II**, Faculty of Engineering, Alexandria University (Prof. Khaled Nagi).

- **Server:** Java 17, Spring Boot 3.2, Maven. All game rules live here.
- **Client:** Angular 17 single-page app. It renders what the server sends and holds no game rules.

## Quick start

Prerequisites: **JDK 17**, **Maven 3.6.3+**, **Node.js 18.13+ or 20.9+** with npm.

```bash
# Terminal 1: backend on http://localhost:8080
cd server && mvn spring-boot:run

# Terminal 2: frontend on http://localhost:4200
cd client && npm install && npx ng serve
```

Open <http://localhost:4200>.

The Angular dev server forwards `/api` to port 8080 through `client/proxy.conf.json`. The server also allows CORS requests from `http://localhost:4200`.

## Gameplay

You start at the entrance with **3 lives** (maximum 5). Step on an exit to win; at 0 lives you lose.

| Element | Effect |
|---|---|
| Wall | Blocks movement. An illegal move does not use a turn |
| Well | Lose a life and return to the entrance |
| Loophole | Teleport to the paired passage |
| Guardian | Contact costs a life and returns you to the entrance |
| Gem | +1 life, up to 5 |
| Brass compass | Points along the shortest path towards an exit |

**Visibility:** torchlight fog of war (radius 3) with memory of explored cells. `F` toggles a map flare.

### Difficulty levels

| Level | Guardians | Behaviour |
|---|---|---|
| `EASY` | 2 | Random walk |
| `MEDIUM` | 3 | Chase when you are within sensing range |
| `HARD` | 4 | Follow the shortest path to you |

### Mazes

| ID | Name | Size | Theme | Format |
|---|---|---|---|---|
| `catacombs-1` | The Upper Gallery | 15 × 15 | Pharaonic | JSON |
| `catacombs-2` | Hall of Caracalla | 20 × 15 | Greek | JSON |
| `catacombs-3` | The Great Library | 25 × 17 | Library | JSON |
| `maze-legacy` | The Old Passage | 12 × 10 | Catacomb | Legacy text |

### Rule sets

- **`CLASSIC`** (API default): the course specification. The only action is movement.
- **`DEPTHS`** (optional): adds the actions below, a pickaxe, cracked walls, cave-ins, a lamp debuff and an Ankh power-up.

### Controls

| Key | Action | Rule set |
|---|---|---|
| Arrows / `WASD` | Move | Both |
| `R` | Restart | Both |
| `F` | Toggle map flare | Both |
| `Shift` + direction | Dash two cells | `DEPTHS` |
| `J` | Strike the cell you face | `DEPTHS` |
| `K` | Parry | `DEPTHS` |
| `H` | Focus: spend Soul to heal | `DEPTHS` |
| `L` | Fire the Rift Gun (charged by gems) | `DEPTHS` |

## Architecture

```
Angular SPA ──REST/JSON──> api ──> facade ──> domain (pure Java)
                                     └──────> repository
                           config wires the beans
```

| Layer | Responsibility |
|---|---|
| `api` | REST controllers, DTOs, error handling |
| `facade` | `GameFacade`, the controllers' only way into the game, and the event-fed HUD |
| `domain` | Model, engine, rules, strategies, events; no Spring imports |
| `repository` | `GameRegistry`, in-memory store of mazes and live games |
| `config` | Spring wiring, CORS, maze loading, themes |

Games are held in memory and are lost when the server stops.

### Design patterns

| Pattern | Main classes |
|---|---|
| Factory Method | `EntityFactory`, `CatacombEntityFactory` |
| Builder | `GameSessionBuilder`, `MazeBuilder` |
| Singleton | `GameRegistry` |
| Facade | `GameFacade` |
| Observer | `GameEventPublisher`, `GameEventListener`, `HudProjector` |
| Strategy | `EnemyMovementStrategy`, `StrategyRegistry` |
| Adapter | `MazeSource`, `LegacyTextMazeReader`, `TextMazeAdapter` |

To add a difficulty level, write a new `EnemyMovementStrategy` and register it from a `@Component` that implements `LevelRegistrar`. No existing class changes.

**Determinism:** all game randomness comes from a seeded `RandomSource`. The same maze, level, rule set, seed and action list give the same game.

## Server

Run these from `server/`.

| Task | Command |
|---|---|
| Run | `mvn spring-boot:run` |
| Test with coverage | `mvn clean test` |
| Package | `mvn clean package` |
| Run the packaged jar | `java -jar target/labyrinth-1.0.0.jar` |
| Generate Javadoc | `mvn javadoc:javadoc` |

- Coverage report: `target/site/jacoco/index.html` (copy to `docs/coverage/` for submission). The course requires at least 80% line coverage; our target is 85%.
- Javadoc: `target/site/apidocs/index.html` (copy to `docs/javadoc/`).
- Domain purity check, which should print nothing:
  ```bash
  grep -rn "springframework" src/main/java/com/alexu/cse223/labyrinth/domain
  ```

### Configuration

Settings are in `server/src/main/resources/application.properties`.

| Key | Default | Meaning |
|---|---|---|
| `server.port` | `8080` | HTTP port |
| `labyrinth.rules.default` | `CLASSIC` | Rule set when a request names none |
| `labyrinth.gem.spawn-probability` | `0.15` | Chance of a new gem each turn |
| `labyrinth.gem.max-on-board` | `3` | Maximum gems at once |
| `labyrinth.hero.initial-lives` / `max-lives` | `3` / `5` | Life limits |
| `labyrinth.enemy.sensing-radius` | `5` | Sensing range of chasing guardians |
| `labyrinth.depths.*` | see file | `DEPTHS` balance settings |

If you change the port, update `client/proxy.conf.json` too.

### Golden trace

`GoldenTraceTest` replays a fixed `DEPTHS` game and compares its events with `src/test/resources/golden/depths-42.json`. While that file is `[]`, the comparison is skipped. To record it:

```bash
mvn test -Dtest=GoldenTraceTest -Dgolden.record=true
```

Review the result before committing it. Later changes need a review from the other three members, because the client tests read the same file.

## Client

Run these from `client/`.

| Task | Command |
|---|---|
| Install dependencies | `npm install` |
| Run with the API proxy | `npx ng serve` |
| Production build | `npx ng build` |
| Unit tests (needs Chrome) | `npx ng test` |

Sprites are served from `client/src/assets/sprites/`.

## API

Base URL: `http://localhost:8080`. Bodies are JSON.

| Method | Path | Purpose | Success |
|---|---|---|---|
| `GET` | `/api/mazes` | List mazes | 200 |
| `GET` | `/api/levels` | List difficulty levels | 200 |
| `POST` | `/api/games` | Start a game | 201 |
| `GET` | `/api/games/{id}` | Get the game state | 200 |
| `POST` | `/api/games/{id}/moves` | Move one cell | 200 |
| `POST` | `/api/games/{id}/actions` | Perform any action | 200 |
| `GET` | `/api/games/{id}/hud` | Get the event-fed HUD | 200 |
| `POST` | `/api/games/{id}/restart` | Start a new game with the same settings | 200 |
| `DELETE` | `/api/games/{id}` | Delete a game | 204 |

Restart returns a **new** `gameId`.

### Request bodies

| Endpoint | Fields |
|---|---|
| `POST /api/games` | `mazeId` and `level` (required); `playerName`, `seed`, `ruleSet` (optional) |
| `POST .../moves` | `direction`: `UP`, `DOWN`, `LEFT`, `RIGHT` |
| `POST .../actions` | `type`: `MOVE`, `DASH`, `STRIKE`, `PARRY`, `FOCUS`, `FIRE`; `direction` for `MOVE` and `DASH` |

### Errors

Errors have the fields `status`, `error`, `message` and `timestamp`.

| Status | `error` | When |
|---|---|---|
| 400 | `BAD_REQUEST` | Illegal move or action, cooldown, missing resource, invalid value |
| 400 | `MALFORMED_REQUEST` | The body is not valid JSON |
| 404 | `NOT_FOUND` | Unknown game or maze |
| 409 | `GAME_FINISHED` | Turn sent to a finished game |

### Example

```bash
# Start a game; copy gameId from the response
curl -s -X POST http://localhost:8080/api/games \
  -H 'Content-Type: application/json' \
  -d '{"playerName":"Nadia","mazeId":"catacombs-3","level":"EASY","seed":42,"ruleSet":"DEPTHS"}'

# Dash to the right
curl -s -X POST http://localhost:8080/api/games/<ID>/actions \
  -H 'Content-Type: application/json' \
  -d '{"type":"DASH","direction":"RIGHT"}'

# Read the HUD
curl -s http://localhost:8080/api/games/<ID>/hud
```

## Team

| Member | Work package | Owns |
|---|---|---|
| A | WP-1: Rules | `domain.model`, `domain.engine`, `domain.action`, `domain.rules`, `domain.events` |
| B | WP-2: Patterns and world | `domain.mechanic`, `domain.creation`, `domain.strategy`, `domain.adapter`, `repository`, mazes, `RuleSetRegistry`, `ActionRegistry` |
| C | WP-3: API and facade | `facade`, `api`, `config`, `pom.xml`, server tests for these, this README |
| D | WP-4: Client and art | `client/`, `sprites/`, `docs/uml/` |

### Workflow

- Each member works on a feature branch and opens a pull request into `develop` with one review.
- `main` receives tested milestones from `develop`.
- Changes to the shared contract (interfaces, JSON fields, event names, sprite keys) are announced to the whole team.

## Project layout

```
.
├── README.md
├── server/     Spring Boot application and tests
├── client/     Angular application
├── sprites/    Sprite atlas sources
└── docs/       UML, Javadoc, coverage, report
```


## Merged layout (Parts A + B + C + D)

```
server/   Spring Boot 3.2 / Java 17 (Parts A-C, Part B is the superset; rules, patterns, facade, REST)
client/   Angular 17 (Part D) with the HD art (assets/tiles_hd, assets/sprites, assets/characters)
sprites/  atlas generator + atlas.json      tools/  tile / character generators
docs/     UML, screenshots, README-PartD.md (client details, keys, art replacement)
```

Run: `cd server && mvn spring-boot:run` then `cd client && npm install && npm start` (http://localhost:4200).
No server? `node client/scripts/mock-server.mjs 8080`.

Golden trace: `server/src/test/resources/golden/depths-42.json` ships empty; record it once with
`mvn test -Dtest=GoldenTraceTest -Dgolden.record=true`. Until then the client tests use their bundled sample.
