package com.alexu.cse223.labyrinth.domain.model;

/** A marked cell where a rock will fall when its countdown reaches zero. */
public class Hazard {
    private final Position position;
    private final int warningTurns;
    private int turnsLeft;

    /**
     * Creates a hazard whose countdown starts at its full warning length.
     *
     * @param position cell that will collapse
     * @param warningTurns turns of warning before it collapses, at least 1
     */
    public Hazard(Position position, int warningTurns) {
        this.position = position;
        this.warningTurns = warningTurns;
        this.turnsLeft = warningTurns;
    }

    /** Counts down one turn; never goes below zero. */
    public void tick() {
        if (turnsLeft > 0) {
            turnsLeft--;
        }
    }

    /** @return the marked cell */
    public Position getPosition() { return position; }

    /** @return the full warning length this hazard started with */
    public int getWarningTurns() { return warningTurns; }

    /** @return turns until the collapse */
    public int getTurnsLeft() { return turnsLeft; }
}
