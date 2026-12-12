package com.alexu.cse223.labyrinth.domain.strategy;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Immutable metadata and strategy factory describing one difficulty level.
 */
public final class LevelProfile {

    private final String id;
    private final String displayName;
    private final String description;
    private final int enemyCount;
    private final Supplier<EnemyMovementStrategy> strategyFactory;

    /**
     * Creates a difficulty profile.
     *
     * @param id              unique level identifier (e.g. "EASY")
     * @param displayName     UI display label
     * @param description     short summary of guardian behaviour
     * @param enemyCount      number of enemies spawned for this difficulty
     * @param strategyFactory supplier producing fresh {@link EnemyMovementStrategy} instances
     * @throws IllegalArgumentException if required fields are invalid
     */
    public LevelProfile(String id,
                        String displayName,
                        String description,
                        int enemyCount,
                        Supplier<EnemyMovementStrategy> strategyFactory) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Level ID must not be null or blank");
        }
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("Display name must not be null or blank");
        }
        if (description == null) {
            throw new IllegalArgumentException("Description must not be null");
        }
        if (enemyCount < 0) {
            throw new IllegalArgumentException("Enemy count must be non-negative: " + enemyCount);
        }
        if (strategyFactory == null) {
            throw new IllegalArgumentException("Strategy factory must not be null");
        }
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.enemyCount = enemyCount;
        this.strategyFactory = strategyFactory;
    }

    /**
     * Returns the unique identifier for this difficulty level (for example {@code "EASY"}).
     * Guaranteed non-null and non-blank as enforced at construction; lookups in
     * {@link StrategyRegistry} compare it case-insensitively after trimming whitespace.
     *
     * @return non-blank difficulty level identifier
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the human-readable menu label displayed by API clients for this level.
     * Guaranteed non-null and non-blank as validated by the constructor.
     *
     * @return non-blank display label
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Returns a short explanation of the guardian count and AI behaviour at this level.
     * Guaranteed non-null as validated at construction, though it may be an empty string.
     *
     * @return non-null description text
     */
    public String getDescription() {
        return description;
    }

    /**
     * Returns the target number of enemy guardians spawned when starting a session at this level.
     * Always non-negative ({@code >= 0}); a value of {@code 0} spawns no enemies, and if a maze has
     * fewer open floor tiles than this count, spawning stops once all floor tiles are filled.
     *
     * @return non-negative guardian count
     */
    public int getEnemyCount() {
        return enemyCount;
    }

    /**
     * Returns the supplier used to instantiate movement strategies for guardians of this level.
     * Guaranteed non-null as validated at construction; callers invoke it once per guardian
     * so strategies with per-enemy state remain isolated.
     *
     * @return non-null {@link EnemyMovementStrategy} factory supplier
     */
    public Supplier<EnemyMovementStrategy> getStrategyFactory() {
        return strategyFactory;
    }

    /**
     * Instantiates a fresh {@link EnemyMovementStrategy} for one enemy.
     *
     * @return new strategy instance
     */
    public EnemyMovementStrategy createStrategy() {
        return Objects.requireNonNull(strategyFactory.get(), "Strategy factory returned null");
    }
}
