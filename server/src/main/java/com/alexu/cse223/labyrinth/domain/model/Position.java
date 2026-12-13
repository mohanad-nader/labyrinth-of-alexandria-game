package com.alexu.cse223.labyrinth.domain.model;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable 2D grid coordinate within a labyrinth.
 * Origin (0, 0) sits at the top-left corner; X grows rightward and Y grows downward.
 */
public final class Position {
    private final int x;
    private final int y;

    /**
     * Creates a new immutable grid coordinate.
     *
     * @param x zero-based column index (horizontal)
     * @param y zero-based row index (vertical)
     */
    public Position(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /**
     * Computes a new Position one grid step away in the given direction.
     *
     * @param direction non-null movement direction
     * @return a new Position shifted by {@code (dx, dy)}
     * @throws IllegalArgumentException if direction is null
     */
    public Position move(Direction direction) {
        if (direction == null) {
            throw new IllegalArgumentException("Direction must not be null");
        }
        return new Position(this.x + direction.getDx(), this.y + direction.getDy());
    }

    /**
     * Finds the direction that leads from this position to a neighbouring one.
     *
     * @param other target coordinate, must not be null
     * @return the direction of a one-step move to {@code other}, or empty if it is not an orthogonal neighbour
     * @throws IllegalArgumentException if other is null
     */
    public Optional<Direction> directionTo(Position other) {
        if (other == null) {
            throw new IllegalArgumentException("Target position must not be null");
        }
        return Arrays.stream(Direction.values()).filter(d -> move(d).equals(other)).findFirst();
    }

    /**
     * Calculates the Manhattan (L1) grid distance to another position.
     *
     * @param other target coordinate, must not be null
     * @return {@code |this.x - other.x| + |this.y - other.y|}
     * @throws IllegalArgumentException if other is null
     */
    public int manhattanDistance(Position other) {
        if (other == null) {
            throw new IllegalArgumentException("Target position must not be null");
        }
        return Math.abs(this.x - other.x) + Math.abs(this.y - other.y);
    }

    /**
     * Computes the true compass bearing in degrees from this position toward a target position.
     * Convention: 0.0 = North (up, -Y), 90.0 = East (+X), 180.0 = South (+Y), 270.0 = West (-X).
     * Returns 0.0 if both positions are identical.
     *
     * @param target destination coordinate, must not be null
     * @return normalized bearing in {@code [0.0, 360.0)} degrees
     * @throws IllegalArgumentException if target is null
     */
    public double bearingTo(Position target) {
        if (target == null) {
            throw new IllegalArgumentException("Target position must not be null");
        }
        if (this.equals(target)) {
            return 0.0;
        }
        double dx = target.x - this.x;
        double dy = target.y - this.y; // Y grows downward, so North is -dy
        double radians = Math.atan2(dx, -dy);
        double degrees = Math.toDegrees(radians);
        double normalized = (degrees + 360.0) % 360.0;
        return normalized == 360.0 ? 0.0 : normalized;
    }

    /**
     * Converts this position to its JSON-friendly form.
     *
     * @return a new ordered map {@code {x, y}}
     */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("x", x);
        m.put("y", y);
        return m;
    }

    /**
     * Returns the zero-based column coordinate.
     *
     * @return column index
     */
    public int getX() {
        return x;
    }

    /**
     * Returns the zero-based row coordinate.
     *
     * @return row index
     */
    public int getY() {
        return y;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Position other)) return false;
        return this.x == other.x && this.y == other.y;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y);
    }

    @Override
    public String toString() {
        return "(" + x + "," + y + ")";
    }
}
