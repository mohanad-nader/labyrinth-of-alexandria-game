package com.alexu.cse223.labyrinth.domain.strategy;

import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.List;

/**
 * MEDIUM difficulty strategy: patrols randomly until the hero enters {@code sensingRadius},
 * then steps greedily toward the neighbour with the smallest Manhattan distance to the hero.
 */
public class GreedyChaseStrategy implements EnemyMovementStrategy {

    private static final int DEFAULT_SENSING_RADIUS = 5;

    private final int sensingRadius;

    /**
     * Creates a greedy chase strategy with the default sensing radius (5).
     */
    public GreedyChaseStrategy() {
        this(DEFAULT_SENSING_RADIUS);
    }

    /**
     * Creates a greedy chase strategy with the given sensing threshold.
     *
     * @param sensingRadius Manhattan distance within which the enemy detects and chases the hero
     * @throws IllegalArgumentException if {@code sensingRadius < 0}
     */
    public GreedyChaseStrategy(int sensingRadius) {
        if (sensingRadius < 0) {
            throw new IllegalArgumentException("Sensing radius must be non-negative: " + sensingRadius);
        }
        this.sensingRadius = sensingRadius;
    }

    /**
     * Moves greedily closer to the hero when within {@code sensingRadius}, or walks randomly otherwise.
     *
     * @param currentPosition     enemy's current coordinate
     * @param maze                current labyrinth grid
     * @param heroPosition        hero's current coordinate
     * @param otherEnemyPositions coordinates occupied by other enemies
     * @param randomSource        seeded randomness source
     * @return next position, or {@code currentPosition} when boxed in
     */
    @Override
    public Position nextMove(Position currentPosition,
                             Maze maze,
                             Position heroPosition,
                             List<Position> otherEnemyPositions,
                             RandomSource randomSource) {
        if (heroPosition != null && currentPosition.equals(heroPosition)) {
            return currentPosition;
        }
        List<Position> candidates = maze.getWalkableNeighboursForEnemy(currentPosition);
        if (otherEnemyPositions != null) {
            candidates.removeAll(otherEnemyPositions);
        }
        if (candidates.isEmpty()) {
            return currentPosition;
        }

        if (heroPosition != null && currentPosition.manhattanDistance(heroPosition) <= sensingRadius) {
            Position best = candidates.get(0);
            int bestDistance = best.manhattanDistance(heroPosition);
            for (int i = 1; i < candidates.size(); i++) {
                Position candidate = candidates.get(i);
                int distance = candidate.manhattanDistance(heroPosition);
                if (distance < bestDistance) {
                    best = candidate;
                    bestDistance = distance;
                }
            }
            return best;
        }

        return candidates.get(randomSource.nextInt(candidates.size()));
    }

    /** @return Manhattan sensing threshold */
    public int getSensingRadius() {
        return sensingRadius;
    }
}
