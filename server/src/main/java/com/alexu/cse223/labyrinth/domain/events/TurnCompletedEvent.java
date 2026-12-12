package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.GameStatus;

/** Emitted at the end of every turn so observers hold exact turn and compass state. */
public class TurnCompletedEvent extends GameEvent {
    private final int turnNumber;
    private final GameStatus status;
    private final double compassBearing;
    private final String compassDirection;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param turnNumber turn counter
     * @param status lifecycle status after the turn
     * @param compassBearing compass bearing in degrees, 0 = North
     * @param compassDirection 8-point cardinal label of the bearing
     */
    public TurnCompletedEvent(String gameId, int turnNumber, GameStatus status, double compassBearing, String compassDirection) {
        super(gameId, "TurnCompleted");
        this.turnNumber = turnNumber;
        this.status = status;
        this.compassBearing = compassBearing;
        this.compassDirection = compassDirection;
    }

    /** @return turn counter */
    public int getTurnNumber() { return turnNumber; }

    /** @return lifecycle status after the turn */
    public GameStatus getStatus() { return status; }

    /** @return compass bearing in degrees, 0 = North */
    public double getCompassBearing() { return compassBearing; }

    /** @return 8-point cardinal label of the bearing */
    public String getCompassDirection() { return compassDirection; }
}
