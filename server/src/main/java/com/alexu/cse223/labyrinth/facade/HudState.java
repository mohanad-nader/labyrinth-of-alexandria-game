package com.alexu.cse223.labyrinth.facade;

import com.alexu.cse223.labyrinth.api.dto.HeroStatusDto;
import com.alexu.cse223.labyrinth.domain.model.Position;

/**
 * Mutable HUD snapshot maintained per game solely from domain events by {@link HudProjector}.
 * Access is guarded by the projector, which locks on the instance.
 */
public class HudState {

    private int lives;
    private Position position;
    private int turnNumber;
    private double compassBearing;
    private String compassDirection;
    private int gemsCollected;
    private String level;
    private HeroStatusDto status;

    /**
     * Constructs an initial HUD projection with no status block.
     *
     * @param lives            starting lives
     * @param position         starting coordinate
     * @param turnNumber       initial turn
     * @param compassBearing   initial bearing in degrees
     * @param compassDirection initial eight-point direction
     * @param gemsCollected    initial gem count
     * @param level            level ID
     */
    public HudState(int lives, Position position, int turnNumber, double compassBearing,
                    String compassDirection, int gemsCollected, String level) {
        this.lives = lives;
        this.position = position;
        this.turnNumber = turnNumber;
        this.compassBearing = compassBearing;
        this.compassDirection = compassDirection;
        this.gemsCollected = gemsCollected;
        this.level = level;
    }

    /** @return current lives */
    public int getLives() { return lives; }

    /** @param lives current lives */
    public void setLives(int lives) { this.lives = lives; }

    /** @return hero position */
    public Position getPosition() { return position; }

    /** @param position hero position */
    public void setPosition(Position position) { this.position = position; }

    /** @return current turn */
    public int getTurnNumber() { return turnNumber; }

    /** @param turnNumber current turn */
    public void setTurnNumber(int turnNumber) { this.turnNumber = turnNumber; }

    /** @return bearing to the nearest exit in degrees */
    public double getCompassBearing() { return compassBearing; }

    /** @param compassBearing bearing to the nearest exit in degrees */
    public void setCompassBearing(double compassBearing) { this.compassBearing = compassBearing; }

    /** @return eight-point direction to the nearest exit */
    public String getCompassDirection() { return compassDirection; }

    /** @param compassDirection eight-point direction to the nearest exit */
    public void setCompassDirection(String compassDirection) { this.compassDirection = compassDirection; }

    /** @return gems collected */
    public int getGemsCollected() { return gemsCollected; }

    /** @param gemsCollected gems collected */
    public void setGemsCollected(int gemsCollected) { this.gemsCollected = gemsCollected; }

    /** @return difficulty level ID */
    public String getLevel() { return level; }

    /** @param level difficulty level ID */
    public void setLevel(String level) { this.level = level; }

    /** @return DEPTHS hero status, or {@code null} in CLASSIC */
    public HeroStatusDto getStatus() { return status; }

    /** @param status DEPTHS hero status, or {@code null} in CLASSIC */
    public void setStatus(HeroStatusDto status) { this.status = status; }
}
