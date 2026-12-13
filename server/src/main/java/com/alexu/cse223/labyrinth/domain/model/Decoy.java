package com.alexu.cse223.labyrinth.domain.model;

/** A decoy placed by Adham that all enemies prioritize until it expires or is hit. */
public class Decoy {
    private final Position position;
    private int turnsLeft;

    /**
     * Creates a decoy at {@code position} lasting {@code durationTurns} turns.
     *
     * @param position      grid cell of the decoy
     * @param durationTurns number of turns before removal
     */
    public Decoy(Position position, int durationTurns) {
        this.position = position;
        this.turnsLeft = durationTurns;
    }

    /** Counts down one turn; never goes below zero. */
    public void tick() {
        if (turnsLeft > 0) {
            turnsLeft--;
        }
    }

    /** @return grid coordinate of this decoy */
    public Position getPosition() { return position; }

    /** @return turns remaining before this decoy disappears */
    public int getTurnsLeft() { return turnsLeft; }
}
