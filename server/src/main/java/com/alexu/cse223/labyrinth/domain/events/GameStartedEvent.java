package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;

/** Emitted when a new or restarted game session begins. */
public class GameStartedEvent extends GameEvent {
    private final String levelId;
    private final Position heroPosition;
    private final int lives;
    private final double compassBearing;
    private final String compassDirection;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param levelId difficulty identifier
     * @param heroPosition hero's starting cell
     * @param lives starting lives
     * @param compassBearing compass bearing in degrees, 0 = North
     * @param compassDirection 8-point cardinal label of the bearing
     */
    public GameStartedEvent(String gameId, String levelId, Position heroPosition, int lives, double compassBearing, String compassDirection) {
        super(gameId, "GameStarted");
        this.levelId = levelId;
        this.heroPosition = heroPosition;
        this.lives = lives;
        this.compassBearing = compassBearing;
        this.compassDirection = compassDirection;
    }

    /** @return difficulty identifier */
    public String getLevelId() { return levelId; }

    /** @return hero's starting cell */
    public Position getHeroPosition() { return heroPosition; }

    /** @return starting lives */
    public int getLives() { return lives; }

    /** @return compass bearing in degrees, 0 = North */
    public double getCompassBearing() { return compassBearing; }

    /** @return 8-point cardinal label of the bearing */
    public String getCompassDirection() { return compassDirection; }
}
