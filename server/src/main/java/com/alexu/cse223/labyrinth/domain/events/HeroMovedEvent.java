package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Position;

/** Emitted after the hero completes a valid one-cell movement step. */
public class HeroMovedEvent extends GameEvent {
    private final Position from;
    private final Position to;
    private final Direction direction;
    private final double compassBearing;
    private final String compassDirection;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param from cell the hero left
     * @param to cell the hero entered
     * @param direction direction of the step
     * @param compassBearing compass bearing in degrees, 0 = North
     * @param compassDirection 8-point cardinal label of the bearing
     */
    public HeroMovedEvent(String gameId, Position from, Position to, Direction direction, double compassBearing, String compassDirection) {
        super(gameId, "HeroMoved");
        this.from = from;
        this.to = to;
        this.direction = direction;
        this.compassBearing = compassBearing;
        this.compassDirection = compassDirection;
    }

    /** @return cell the hero left */
    public Position getFrom() { return from; }

    /** @return cell the hero entered */
    public Position getTo() { return to; }

    /** @return direction of the step */
    public Direction getDirection() { return direction; }

    /** @return compass bearing in degrees, 0 = North */
    public double getCompassBearing() { return compassBearing; }

    /** @return 8-point cardinal label of the bearing */
    public String getCompassDirection() { return compassDirection; }
}
