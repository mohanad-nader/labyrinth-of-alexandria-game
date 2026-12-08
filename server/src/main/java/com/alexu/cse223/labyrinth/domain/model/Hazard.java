package com.alexu.cse223.labyrinth.domain.model;

/** v2: a marked cell that collapses when its countdown reaches zero. */
public class Hazard {
    private final Position position;
    private int turnsLeft;

    /**
     * Creates a hazard.
     *
     * @param position cell that will collapse
     * @param turnsLeft turns until it collapses
     */
    public Hazard(Position position, int turnsLeft) {
        this.position = position;
        this.turnsLeft = turnsLeft;
    }

    /** Counts down one turn; never goes below zero. */
    public void tick() {
        if (turnsLeft > 0) {
            turnsLeft--;
        }
    }

    /** @return the marked cell */
    public Position getPosition() { return position; }

    /** @return turns until the collapse */
    public int getTurnsLeft() { return turnsLeft; }
}
