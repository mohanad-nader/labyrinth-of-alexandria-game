package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;

/** Emitted when a new gem materialises on a free FLOOR cell. */
public class GemSpawnedEvent extends GameEvent {
    private final Position position;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param position cell where the gem appeared
     */
    public GemSpawnedEvent(String gameId, Position position) {
        super(gameId, "GemSpawned");
        this.position = position;
    }

    /** @return cell where the gem appeared */
    public Position getPosition() { return position; }
}
