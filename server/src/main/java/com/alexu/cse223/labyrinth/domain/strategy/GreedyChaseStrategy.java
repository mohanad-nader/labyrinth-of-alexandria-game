package com.alexu.cse223.labyrinth.domain.strategy;

import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.ArrayList;
import java.util.List;

/**
 * MEDIUM difficulty strategy: takes a greedy step that strictly reduces Manhattan distance
 * to the hero when the hero is within {@code sensingRadius}; otherwise falls back to a random walk.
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
     * Computes the next position by taking a greedy step that strictly reduces Manhattan distance
     * when the hero is within {@code sensingRadius}. Among equally optimal distance-reducing
     * neighbours, ties are broken uniformly via {@code randomSource}. Falls back to a random walk
     * across free walkable neighbours when the hero is outside {@code sensingRadius} or when no
     * free neighbour strictly reduces the distance, and stays put if boxed in.
     *
     * @param currentPosition     enemy's current coordinate
     * @param maze                current labyrinth grid
     * @param heroPosition        hero's current coordinate
     * @param otherEnemyPositions coordinates occupied by other enemies
     * @param randomSource        seeded randomness source
     * @return next position, or {@code currentPosition} when boxed in or already on the hero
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

        if (heroPosition != null) {
            int currentDistance = currentPosition.manhattanDistance(heroPosition);
            if (currentDistance <= sensingRadius) {
                List<Position> bestCandidates = findBestImprovingNeighbours(
                    candidates, heroPosition, currentDistance);
                if (!bestCandidates.isEmpty()) {
                    if (bestCandidates.size() == 1) {
                        return bestCandidates.get(0);
                    }
                    return bestCandidates.get(randomSource.nextInt(bestCandidates.size()));
                }
            }
        }

        return candidates.get(randomSource.nextInt(candidates.size()));
    }

    private static List<Position> findBestImprovingNeighbours(List<Position> candidates,
                                                              Position heroPosition,
                                                              int currentDistance) {
        int bestDistance = currentDistance;
        List<Position> best = new ArrayList<>();
        for (Position candidate : candidates) {
            int distance = candidate.manhattanDistance(heroPosition);
            if (distance < bestDistance) {
                bestDistance = distance;
                best.clear();
                best.add(candidate);
            } else if (distance == bestDistance && distance < currentDistance) {
                best.add(candidate);
            }
        }
        return best;
    }

    /**
     * Returns the inclusive Manhattan distance threshold within which this guardian switches
     * from random patrol to greedy chasing. Guaranteed non-negative ({@code >= 0}, defaulting to
     * {@code 5} via the no-arg constructor); a radius of {@code 0} only matches the hero's own
     * tile, causing the guardian to patrol randomly on every move.
     *
     * @return non-negative inclusive Manhattan sensing radius
     */
    public int getSensingRadius() {
        return sensingRadius;
    }
}
