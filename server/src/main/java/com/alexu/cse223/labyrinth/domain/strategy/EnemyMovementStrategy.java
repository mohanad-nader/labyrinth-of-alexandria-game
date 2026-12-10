package com.alexu.cse223.labyrinth.domain.strategy;

import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.List;

/**
 * Strategy pattern interface defining how an enemy guardian selects its next cell each turn.
 */
@FunctionalInterface
public interface EnemyMovementStrategy {

    /**
     * Computes the enemy's next grid coordinate.
     *
     * @param currentPosition     enemy's current coordinate
     * @param maze                current labyrinth grid
     * @param heroPosition        hero's current coordinate
     * @param otherEnemyPositions coordinates occupied by all other enemies
     * @param randomSource        seeded randomness source for deterministic behaviour
     * @return chosen coordinate (or {@code currentPosition} if boxed in)
     */
    Position nextMove(Position currentPosition,
                      Maze maze,
                      Position heroPosition,
                      List<Position> otherEnemyPositions,
                      RandomSource randomSource);
}
