package com.alexu.cse223.labyrinth.domain.strategy;

import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.List;

/**
 * EASY difficulty strategy: wanders uniformly at random across open enemy-walkable neighbours.
 */
public class RandomWalkStrategy implements EnemyMovementStrategy {

    /**
     * Picks one free walkable neighbour using {@code randomSource}, or stays put if boxed in.
     *
     * @param currentPosition     enemy's current coordinate
     * @param maze                current labyrinth grid
     * @param heroPosition        hero's current coordinate
     * @param otherEnemyPositions coordinates occupied by other enemies
     * @param randomSource        seeded randomness source
     * @return next position, or {@code currentPosition} when no neighbour is free
     */
    @Override
    public Position nextMove(Position currentPosition,
                             Maze maze,
                             Position heroPosition,
                             List<Position> otherEnemyPositions,
                             RandomSource randomSource) {
        List<Position> candidates = maze.getWalkableNeighboursForEnemy(currentPosition);
        if (otherEnemyPositions != null) {
            candidates.removeAll(otherEnemyPositions);
        }
        if (candidates.isEmpty()) {
            return currentPosition;
        }
        return candidates.get(randomSource.nextInt(candidates.size()));
    }
}
