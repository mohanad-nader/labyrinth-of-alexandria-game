package com.alexu.cse223.labyrinth.domain.model;

/**
 * Represents a collectible relic/gem lying on a maze FLOOR cell.
 */
public class Gem {
    private final Position position;
    private boolean collected;

    /**
     * Creates an uncollected gem at the specified coordinate.
     *
     * @param position grid coordinate where the gem spawned
     * @throws IllegalArgumentException if position is null
     */
    public Gem(Position position) {
        if (position == null) {
            throw new IllegalArgumentException("Gem position must not be null");
        }
        this.position = position;
        this.collected = false;
    }

    /**
     * Marks this gem as picked up so it is removed from active board gems.
     */
    public void collect() {
        this.collected = true;
    }

    /** @return whether this gem has already been collected */
    public boolean isCollected() { return collected; }

    /** @return coordinate where this gem sits */
    public Position getPosition() { return position; }
}