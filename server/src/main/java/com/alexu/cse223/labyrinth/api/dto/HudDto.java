package com.alexu.cse223.labyrinth.api.dto;

/** Head-Up Display payload produced by {@code HudProjector}. */
public class HudDto {

    private final int lives;
    private final PositionDto position;
    private final int turnNumber;
    private final double compassBearing;
    private final String compassDirection;
    private final int gemsCollected;
    private final String level;
    private final HeroStatusDto status;

    /**
     * Creates a CLASSIC HUD payload with no status block.
     *
     * @param lives            current lives
     * @param position         hero position
     * @param turnNumber       current turn
     * @param compassBearing   bearing to the nearest exit in degrees
     * @param compassDirection eight-point direction to the nearest exit
     * @param gemsCollected    gems collected
     * @param level            difficulty level ID
     */
    public HudDto(int lives, PositionDto position, int turnNumber, double compassBearing,
                  String compassDirection, int gemsCollected, String level) {
        this(lives, position, turnNumber, compassBearing, compassDirection, gemsCollected,
            level, null);
    }

    /**
     * Creates a HUD payload.
     *
     * @param lives            current lives
     * @param position         hero position
     * @param turnNumber       current turn
     * @param compassBearing   bearing to the nearest exit in degrees
     * @param compassDirection eight-point direction to the nearest exit
     * @param gemsCollected    gems collected
     * @param level            difficulty level ID
     * @param status           DEPTHS hero status, or {@code null} in CLASSIC
     */
    public HudDto(int lives, PositionDto position, int turnNumber, double compassBearing,
                  String compassDirection, int gemsCollected, String level, HeroStatusDto status) {
        this.lives = lives;
        this.position = position;
        this.turnNumber = turnNumber;
        this.compassBearing = compassBearing;
        this.compassDirection = compassDirection;
        this.gemsCollected = gemsCollected;
        this.level = level;
        this.status = status;
    }

    /** @return current lives */
    public int getLives() { return lives; }

    /** @return hero position */
    public PositionDto getPosition() { return position; }

    /** @return current turn */
    public int getTurnNumber() { return turnNumber; }

    /** @return bearing to the nearest exit in degrees */
    public double getCompassBearing() { return compassBearing; }

    /** @return eight-point direction to the nearest exit */
    public String getCompassDirection() { return compassDirection; }

    /** @return gems collected */
    public int getGemsCollected() { return gemsCollected; }

    /** @return difficulty level ID */
    public String getLevel() { return level; }

    /** @return DEPTHS hero status, or {@code null} in CLASSIC */
    public HeroStatusDto getStatus() { return status; }
}
