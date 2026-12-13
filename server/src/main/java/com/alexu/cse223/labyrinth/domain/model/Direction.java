package com.alexu.cse223.labyrinth.domain.model;

import java.util.Arrays;
import java.util.List;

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
     * Lists the two directions at right angles to this one, in declaration order (UP, DOWN, LEFT, RIGHT).
     *
     * @return the two perpendicular directions: LEFT then RIGHT for UP and DOWN, UP then DOWN for LEFT and RIGHT
     */
    public List<Direction> perpendiculars() {
        return Arrays.stream(values()).filter(d -> (d.dx == 0) != (dx == 0)).toList();
    }

    /**
     * Returns the opposite cardinal direction (UP<->DOWN, LEFT<->RIGHT).
     *
     * @return the opposite direction
     */
    public Direction opposite() {
        return switch (this) {
            case UP -> DOWN;
            case DOWN -> UP;
            case LEFT -> RIGHT;
            case RIGHT -> LEFT;
        };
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