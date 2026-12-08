package com.alexu.cse223.labyrinth.domain.model;

/**
 * Cardinal movement directions inside the labyrinth grid.
 * Grid origin (0, 0) is the top-left corner: X increases East (RIGHT), Y increases South (DOWN).
 */
public enum Direction {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    private final int dx;
    private final int dy;

    Direction(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    /**
     * Returns the horizontal column delta associated with this direction.
     *
     * @return -1 for LEFT, +1 for RIGHT, 0 otherwise
     */
    public int getDx() {
        return dx;
    }

    /**
     * Returns the vertical row delta associated with this direction.
     *
     * @return -1 for UP, +1 for DOWN, 0 otherwise
     */
    public int getDy() {
        return dy;
    }
}