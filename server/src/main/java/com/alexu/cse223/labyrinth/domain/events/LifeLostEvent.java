package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;

/** Emitted whenever the hero loses a life and returns to the ENTRANCE. */
public class LifeLostEvent extends GameEvent {
    private final int currentLives;
    private final String cause;
    private final Position respawnPosition;
    private final double compassBearing;
    private final String compassDirection;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param currentLives lives remaining after the loss
     * @param cause what cost the life, e.g. ENEMY or WELL
     * @param respawnPosition cell the hero was returned to
     * @param compassBearing compass bearing in degrees, 0 = North
     * @param compassDirection 8-point cardinal label of the bearing
     */
    public LifeLostEvent(String gameId, int currentLives, String cause, Position respawnPosition, double compassBearing, String compassDirection) {
        super(gameId, "LifeLost");
        this.currentLives = currentLives;
        this.cause = cause;
        this.respawnPosition = respawnPosition;
        this.compassBearing = compassBearing;
        this.compassDirection = compassDirection;
    }

    /** @return lives remaining after the loss */
    public int getCurrentLives() { return currentLives; }

    /** @return what cost the life, e.g. ENEMY or WELL */
    public String getCause() { return cause; }

    /** @return cell the hero was returned to */
    public Position getRespawnPosition() { return respawnPosition; }

    /** @return compass bearing in degrees, 0 = North */
    public double getCompassBearing() { return compassBearing; }

    /** @return 8-point cardinal label of the bearing */
    public String getCompassDirection() { return compassDirection; }
}
