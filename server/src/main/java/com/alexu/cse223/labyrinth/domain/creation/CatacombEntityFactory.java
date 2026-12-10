package com.alexu.cse223.labyrinth.domain.creation;

import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.strategy.EnemyMovementStrategy;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Concrete Factory creating catacomb guardians and relic gems.
 */
public class CatacombEntityFactory extends EntityFactory {

    private final AtomicInteger fallbackIds = new AtomicInteger(0);

    /**
     * Creates a catacomb guardian with the requested ID, or a generated {@code guardian-N} ID
     * when {@code id} is null or blank.
     *
     * @param id       unique enemy identifier
     * @param position starting coordinate
     * @param strategy movement strategy
     * @return new {@link Enemy}
     */
    @Override
    public Enemy createEnemy(String id, Position position, EnemyMovementStrategy strategy) {
        String resolvedId = (id == null || id.isBlank())
            ? "guardian-" + fallbackIds.incrementAndGet()
            : id;
        return new Enemy(resolvedId, position, strategy);
    }

    /**
     * Creates an uncollected catacomb gem at {@code position}.
     *
     * @param position spawn coordinate
     * @return new {@link Gem}
     */
    @Override
    public Gem createGem(Position position) {
        return new Gem(position);
    }
}
