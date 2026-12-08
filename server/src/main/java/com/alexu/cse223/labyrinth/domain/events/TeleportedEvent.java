package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;

/** Emitted when the hero enters a loophole and is hurled to its partner. */
public class TeleportedEvent extends GameEvent {
    private final Position from;
    private final Position to;
    private final double compassBearing;
    private final String compassDirection;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param from loophole entered
     * @param to partner loophole reached
     * @param compassBearing compass bearing in degrees, 0 = North
     * @param compassDirection 8-point cardinal label of the bearing
     */
    public TeleportedEvent(String gameId, Position from, Position to, double compassBearing, String compassDirection) {
        super(gameId, "TeleportedThroughLoophole");
        this.from = from;
        this.to = to;
        this.compassBearing = compassBearing;
        this.compassDirection = compassDirection;
    }

    /** @return loophole entered */
    public Position getFrom() { return from; }

    /** @return partner loophole reached */
    public Position getTo() { return to; }

    /** @return compass bearing in degrees, 0 = North */
    public double getCompassBearing() { return compassBearing; }

    /** @return 8-point cardinal label of the bearing */
    public String getCompassDirection() { return compassDirection; }
}
