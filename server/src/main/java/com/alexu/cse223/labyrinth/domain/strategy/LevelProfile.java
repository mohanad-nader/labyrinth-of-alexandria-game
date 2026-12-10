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

    /** @return level identifier */
    public String getId() {
        return id;
    }

    /** @return human-readable menu label */
    public String getDisplayName() {
        return displayName;
    }

    /** @return summary of guardian behaviour */
    public String getDescription() {
        return description;
    }

    /** @return number of enemies spawned at this difficulty */
    public int getEnemyCount() {
        return enemyCount;
    }

    /** @return supplier constructing movement strategies for enemies */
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
