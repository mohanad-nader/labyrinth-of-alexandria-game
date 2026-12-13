package com.alexu.cse223.labyrinth.domain.creation;

import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.engine.SeededRandomSource;
import com.alexu.cse223.labyrinth.domain.engine.TutorialDirector;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.strategy.LevelProfile;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * GoF Builder: assembles a complete, deterministic {@link GameState} session step by step.
 */
public class GameSessionBuilder {

    private static final int MIN_ENEMY_ENTRANCE_DISTANCE = 3;

    private String playerName = "Explorer";
    private Maze maze;
    private LevelProfile levelProfile;
    private Long seed;
    private Clock clock = Clock.systemUTC();
    private Supplier<String> idSupplier = () -> UUID.randomUUID().toString();
    private double gemSpawnProbability = 0.15;
    private int maxGemsOnBoard = 3;
    private int initialLives = 3;
    private int maxLives = 5;
    private EntityFactory entityFactory;
    private RuleSet ruleSet = RuleSet.classic();
    private HazardPlacer hazardPlacer;
    private String characterId = "";

    /**
     * Sets the explorer display name (defaults to {@code "Explorer"} when null or blank).
     *
     * @param playerName player display name
     * @return this builder
     */
    public GameSessionBuilder playerName(String playerName) {
        this.playerName = (playerName == null || playerName.isBlank()) ? "Explorer" : playerName.trim();
        return this;
    }

    /**
     * Sets the session maze (should be a private copy when mutating terrain in DEPTHS).
     *
     * @param maze validated labyrinth
     * @return this builder
     */
    public GameSessionBuilder maze(Maze maze) {
        this.maze = maze;
        return this;
    }

    /**
     * Sets the difficulty level profile determining enemy count and AI strategies.
     *
     * @param levelProfile registered difficulty profile
     * @return this builder
     */
    public GameSessionBuilder levelProfile(LevelProfile levelProfile) {
        this.levelProfile = levelProfile;
        return this;
    }

    /**
     * Sets the deterministic RNG seed, or {@code null} to derive one from the configured {@link Clock}.
     *
     * @param seed RNG seed
     * @return this builder
     */
    public GameSessionBuilder seed(Long seed) {
        this.seed = seed;
        return this;
    }

    /**
     * Sets the {@link Clock} used to supply the session start timestamp and fallback seed.
     * Defaults to {@link Clock#systemUTC()}.
     *
     * @param clock clock instance, non-null
     * @return this builder
     * @throws IllegalArgumentException if {@code clock} is null
     */
    public GameSessionBuilder clock(Clock clock) {
        if (clock == null) {
            throw new IllegalArgumentException("Clock must not be null");
        }
        this.clock = clock;
        return this;
    }

    /**
     * Sets the supplier producing the unique session identifier. Defaults to random UUID strings.
     *
     * @param idSupplier supplier returning non-blank session IDs, non-null
     * @return this builder
     * @throws IllegalArgumentException if {@code idSupplier} is null
     */
    public GameSessionBuilder idSupplier(Supplier<String> idSupplier) {
        if (idSupplier == null) {
            throw new IllegalArgumentException("ID supplier must not be null");
        }
        this.idSupplier = idSupplier;
        return this;
    }

    /**
     * Sets the per-turn probability of spawning a new gem.
     *
     * @param gemSpawnProbability probability in {@code [0.0, 1.0]}
     * @return this builder
     */
    public GameSessionBuilder gemSpawnProbability(double gemSpawnProbability) {
        this.gemSpawnProbability = gemSpawnProbability;
        return this;
    }

    /**
     * Sets the maximum number of simultaneous uncollected gems allowed on the grid.
     *
     * @param maxGemsOnBoard non-negative gem cap
     * @return this builder
     */
    public GameSessionBuilder maxGemsOnBoard(int maxGemsOnBoard) {
        this.maxGemsOnBoard = maxGemsOnBoard;
        return this;
    }

    /**
     * Sets the hero's starting lives.
     *
     * @param initialLives positive life count
     * @return this builder
     */
    public GameSessionBuilder initialLives(int initialLives) {
        this.initialLives = initialLives;
        return this;
    }

    /**
     * Sets the hero's upper life cap.
     *
     * @param maxLives maximum lives reachable via gems or healing
     * @return this builder
     */
    public GameSessionBuilder maxLives(int maxLives) {
        this.maxLives = maxLives;
        return this;
    }

    /**
     * Sets the Factory Method creator used to instantiate enemies.
     *
     * @param entityFactory entity factory
     * @return this builder
     */
    public GameSessionBuilder entityFactory(EntityFactory entityFactory) {
        this.entityFactory = entityFactory;
        return this;
    }

    /**
     * Sets the session rule set (defaults to {@link RuleSet#classic()} if null).
     *
     * @param ruleSet CLASSIC or DEPTHS rule bundle
     * @return this builder
     */
    public GameSessionBuilder ruleSet(RuleSet ruleSet) {
        this.ruleSet = ruleSet != null ? ruleSet : RuleSet.classic();
        return this;
    }

    /**
     * Sets the optional DEPTHS hazard placer invoked when building a DEPTHS session.
     *
     * @param hazardPlacer DEPTHS cracked-wall and pickup placer
     * @return this builder
     */
    public GameSessionBuilder hazardPlacer(HazardPlacer hazardPlacer) {
        this.hazardPlacer = hazardPlacer;
        return this;
    }

    /**
     * Sets the selected hero character ID (e.g. {@code "badr"}, {@code "ziad"}, {@code "smasher"},
     * {@code "adham"}, {@code "omar"}).
     *
     * @param characterId character identifier, or null/blank for none
     * @return this builder
     */
    public GameSessionBuilder characterId(String characterId) {
        this.characterId = characterId == null ? "" : characterId.trim();
        return this;
    }

    /**
     * Validates configuration, spawns hero and guardians, wires the rule set, and places DEPTHS
     * hazards when active.
     *
     * @return initialized {@link GameState}
     * @throws IllegalStateException if required fields or numeric bounds are invalid
     */
    public GameState build() {
        if (maze == null) {
            throw new IllegalStateException("Maze is required");
        }
        if (levelProfile == null) {
            throw new IllegalStateException("LevelProfile is required");
        }
        if (entityFactory == null) {
            throw new IllegalStateException("EntityFactory is required");
        }
        if (initialLives <= 0 || maxLives < initialLives) {
            throw new IllegalStateException("Invalid initial/max lives configuration");
        }
        if (gemSpawnProbability < 0.0 || gemSpawnProbability > 1.0 || maxGemsOnBoard < 0) {
            throw new IllegalStateException("Invalid gem spawn configuration");
        }

        long nowMs = clock.millis();
        long actualSeed = seed != null ? seed : nowMs;
        String gameId = idSupplier.get();
        if (gameId == null || gameId.isBlank()) {
            throw new IllegalStateException("Session ID supplier must return a non-blank ID");
        }
        RandomSource rng = new SeededRandomSource(actualSeed);
        Hero hero = new Hero(maze.getEntrance(), initialLives, maxLives);
        if (!characterId.isBlank()) {
            hero.setCharacterId(characterId);
            if (ruleSet.isDepths()) {
                hero.setSpecialCooldown(5);
            }
        }
        List<Enemy> enemies = spawnEnemies(rng);

        GameState state = new GameState(
            gameId,
            playerName,
            maze,
            hero,
            enemies,
            new ArrayList<>(),
            GameStatus.IN_PROGRESS,
            0,
            levelProfile.getId(),
            actualSeed,
            nowMs,
            rng,
            gemSpawnProbability,
            maxGemsOnBoard);

        state.setRules(ruleSet);
        if (state.isTutorial()) {
            TutorialDirector.initStep(state, 1, entityFactory);
        } else if (ruleSet.isDepths()) {
            state.setNextCaveInTurn(ruleSet.cfg().caveInFirstTurn());
            if (hazardPlacer != null) {
                hazardPlacer.place(state, ruleSet.cfg());
            }
        }
        return state;
    }

    private List<Enemy> spawnEnemies(RandomSource rng) {
        List<Position> farFloors = new ArrayList<>();
        List<Position> nearFloors = new ArrayList<>();
        Position entrance = maze.getEntrance();

        for (Position pos : maze.getFloorPositions()) {
            if (pos.manhattanDistance(entrance) >= MIN_ENEMY_ENTRANCE_DISTANCE) {
                farFloors.add(pos);
            } else {
                nearFloors.add(pos);
            }
        }

        List<Enemy> enemies = new ArrayList<>();
        int count = levelProfile.getEnemyCount();
        for (int i = 0; i < count; i++) {
            List<Position> pool = !farFloors.isEmpty() ? farFloors : nearFloors;
            if (pool.isEmpty()) {
                break;
            }
            Position spawnPos = pool.remove(rng.nextInt(pool.size()));
            enemies.add(entityFactory.createEnemy(
                "guardian-" + (i + 1),
                spawnPos,
                levelProfile.createStrategy()));
        }
        return enemies;
    }
}
