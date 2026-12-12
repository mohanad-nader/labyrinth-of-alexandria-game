package com.alexu.cse223.labyrinth.domain.creation;

import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.strategy.EnemyMovementStrategy;

/**
 * Factory Method abstraction for constructing enemies and gems without coupling callers
 * to concrete entity subclasses or naming conventions.
 */
public abstract class EntityFactory {

    /**
     * Creates an enemy guardian at the given coordinate.
     *
     * @param id       unique enemy identifier within the session
     * @param position starting coordinate
     * @param strategy movement strategy governing turn-by-turn decisions
     * @return new {@link Enemy} instance
     */
    public abstract Enemy createEnemy(String id, Position position, EnemyMovementStrategy strategy);

    /**
     * Creates a collectible gem at the given coordinate.
     *
     * @param position spawn coordinate
     * @return new {@link Gem} instance
     */
    public abstract Gem createGem(Position position);
}
