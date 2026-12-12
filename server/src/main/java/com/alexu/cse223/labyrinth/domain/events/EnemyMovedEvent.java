package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;

/** Emitted whenever a guardian shifts onto an adjacent cell. */
public class EnemyMovedEvent extends GameEvent {
    private final String enemyId;
    private final Position from;
    private final Position to;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param enemyId enemy identifier
     * @param from previous cell
     * @param to new cell
     */
    public EnemyMovedEvent(String gameId, String enemyId, Position from, Position to) {
        super(gameId, "EnemyMoved");
        this.enemyId = enemyId;
        this.from = from;
        this.to = to;
    }

    /** @return enemy identifier */
    public String getEnemyId() { return enemyId; }

    /** @return previous cell */
    public Position getFrom() { return from; }

    /** @return new cell */
    public Position getTo() { return to; }
}
