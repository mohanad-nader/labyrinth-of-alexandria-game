package com.alexu.cse223.labyrinth.domain.strategy;

import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.List;

/**
 * HARD difficulty strategy: tracks the hero along the BFS shortest path across enemy-walkable cells.
 */
public class ShortestPathChaseStrategy implements EnemyMovementStrategy {

    /**
     * Follows the shortest BFS path to the hero when reachable and unblocked; if another enemy occupies
     * the preferred step, picks the free neighbour with the shortest remaining path, or falls back to
     * random walk when the hero is unreachable.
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

        if (heroPosition != null) {
            List<Position> path = maze.findShortestPathForEnemy(currentPosition, heroPosition);
            if (!path.isEmpty()) {
                Position next = path.get(0);
                if (otherEnemyPositions == null || !otherEnemyPositions.contains(next)) {
                    return next;
                }
                Position detour = bestDetour(candidates, maze, heroPosition);
                if (detour != null) {
                    return detour;
                }
            }
        }

        return candidates.get(randomSource.nextInt(candidates.size()));
    }

    private static Position bestDetour(List<Position> candidates, Maze maze, Position heroPosition) {
        Position best = null;
        int bestLength = Integer.MAX_VALUE;
        for (Position candidate : candidates) {
            if (candidate.equals(heroPosition)) {
                return candidate;
            }
            List<Position> tail = maze.findShortestPathForEnemy(candidate, heroPosition);
            if (!tail.isEmpty() && tail.size() < bestLength) {
                bestLength = tail.size();
                best = candidate;
            }
        }
        return best;
    }
}
