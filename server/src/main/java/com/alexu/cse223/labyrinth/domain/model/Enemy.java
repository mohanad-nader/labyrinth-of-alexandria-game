package com.alexu.cse223.labyrinth.domain.model;

import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.strategy.EnemyMovementStrategy;
import java.util.List;

/**
 * A catacomb guardian whose movement logic is delegated to a runtime {@link EnemyMovementStrategy}.
 */
public class Enemy {
    private final String id;
    private Position position;
    private Position previousPosition;      // the cell it stood on before its last move or teleport
    private final Position spawnPosition;   // v2: where a slain enemy respawns
    private int staggered;                  // v2: turns left in which this enemy skips its move
    private EnemyMovementStrategy strategy;

    /**
     * Constructs an enemy with an identifier, initial location, and movement strategy.
     *
     * @param id       unique enemy identifier within the session
     * @param position starting FLOOR coordinate
     * @param strategy movement strategy governing turn-by-turn decisions
     * @throws IllegalArgumentException if any argument is null
     */
    public Enemy(String id, Position position, EnemyMovementStrategy strategy) {
        if (id == null || position == null || strategy == null) {
            throw new IllegalArgumentException("Enemy id, position, and strategy must not be null");
        }
        this.id = id;
        this.position = position;
        this.previousPosition = position;
        this.spawnPosition = position;
        this.strategy = strategy;
    }

    /**
     * Computes and performs one movement step via the assigned {@link EnemyMovementStrategy}.
     *
     * @param maze                current labyrinth grid
     * @param heroPosition        hero's current coordinate
     * @param otherEnemyPositions coordinates occupied by other enemies (must not overlap)
     * @param randomSource        injected deterministic randomness source
     * @return updated coordinate after moving (may equal previous coordinate if boxed in)
     */
    public Position move(Maze maze, Position heroPosition,
                         List<Position> otherEnemyPositions, RandomSource randomSource) {
        Position next = strategy.nextMove(this.position, maze, heroPosition,
                                          otherEnemyPositions, randomSource);
        this.previousPosition = this.position;
        this.position = next;
        return next;
    }

    /**
     * Allows swapping movement strategy at runtime without replacing the enemy instance.
     *
     * @param strategy new movement strategy, must not be null
     * @throws IllegalArgumentException if strategy is null
     */
    public void setStrategy(EnemyMovementStrategy strategy) {
        if (strategy == null) {
            throw new IllegalArgumentException("Strategy must not be null");
        }
        this.strategy = strategy;
    }

    /**
     * v2: teleports the enemy without using its strategy (knockback, banish, respawn).
     *
     * @param p destination coordinate, must not be null
     * @throws IllegalArgumentException if p is null
     */
    public void moveTo(Position p) {
        if (p == null) {
            throw new IllegalArgumentException("Target position must not be null");
        }
        this.previousPosition = this.position;
        this.position = p;
    }

    /**
     * Cancels the last step: the enemy goes back to the cell it stood on before it, as if it had not moved.
     * Used when a step onto the hero is parried.
     */
    public void undoMove() {
        this.position = previousPosition;
    }

    /**
     * v2: staggers the enemy so it skips its next moves. A longer stagger is never shortened.
     *
     * @param turns number of moves to skip
     */
    public void stagger(int turns) {
        staggered = Math.max(staggered, turns);
    }

    /**
     * v2: spends one stagger turn if any are left.
     *
     * @return true if the enemy is staggered this turn and must skip its move
     */
    public boolean consumeStagger() {
        if (staggered > 0) {
            staggered--;
            return true;
        }
        return false;
    }

    /** @return the cell this enemy stood on before its last move; its current cell if it has not moved yet */
    public Position getPreviousPosition() { return previousPosition; }

    /** @return the cell this enemy started on and respawns at */
    public Position getSpawnPosition() { return spawnPosition; }

    /** @return stagger turns remaining */
    public int getStaggered() { return staggered; }

    /** @return unique enemy identifier */
    public String getId() { return id; }

    /** @return current coordinate */
    public Position getPosition() { return position; }

    /** @return active movement strategy */
    public EnemyMovementStrategy getStrategy() { return strategy; }
}
