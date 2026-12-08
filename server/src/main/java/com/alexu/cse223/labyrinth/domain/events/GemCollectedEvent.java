package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;

/** Emitted when the hero collects a gem, gaining one life (capped). */
public class GemCollectedEvent extends GameEvent {
    private final Position position;
    private final int currentLives;
    private final int totalGems;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param position cell of the gem
     * @param currentLives lives after pick-up
     * @param totalGems gems collected so far
     */
    public GemCollectedEvent(String gameId, Position position, int currentLives, int totalGems) {
        super(gameId, "GemCollected");
        this.position = position;
        this.currentLives = currentLives;
        this.totalGems = totalGems;
    }

    /** @return cell of the gem */
    public Position getPosition() { return position; }

    /** @return lives after pick-up */
    public int getCurrentLives() { return currentLives; }

    /** @return gems collected so far */
    public int getTotalGems() { return totalGems; }
}
