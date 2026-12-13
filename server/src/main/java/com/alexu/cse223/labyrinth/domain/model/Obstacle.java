package com.alexu.cse223.labyrinth.domain.model;

/** A temporary barrier placed by Ziad that blocks movement for a fixed number of turns. */
public class Obstacle {
    private final Position position;
    private int turnsLeft;

    /**
     * Creates an obstacle at {@code position} lasting {@code durationTurns} turns.
     *
     * @param position      grid cell of the obstacle
     * @param durationTurns number of turns before removal
     */
    public Obstacle(Position position, int durationTurns) {
        this.position = position;
        this.turnsLeft = durationTurns;
    }

    /** Counts down one turn; never goes below zero. */
    public void tick() {
        if (turnsLeft > 0) {
            turnsLeft--;
        }
    }

    /** @return grid coordinate of this obstacle */
    public Position getPosition() { return position; }

    /** @return turns remaining before this obstacle disappears */
    public int getTurnsLeft() { return turnsLeft; }
}
