package com.alexu.cse223.labyrinth.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class PositionTest {

    private static final double EPS = 1e-9;

    @Test
    @DisplayName("constructor stores x and y; origin is top-left")
    void storesCoordinates() {
        Position p = new Position(3, 4);
        assertEquals(3, p.getX());
        assertEquals(4, p.getY());
    }

    @ParameterizedTest
    @CsvSource({"UP,5,4", "DOWN,5,6", "LEFT,4,5", "RIGHT,6,5"})
    @DisplayName("move shifts one cell in each of the four directions (Y grows downward)")
    void moveInEachDirection(Direction d, int x, int y) {
        assertEquals(new Position(x, y), new Position(5, 5).move(d));
    }

    @Test
    @DisplayName("move never mutates the original (immutable)")
    void moveReturnsNewInstance() {
        Position p = new Position(2, 2);
        Position q = p.move(Direction.RIGHT);
        assertNotSame(p, q);
        assertEquals(new Position(2, 2), p);
    }

    @Test
    @DisplayName("move(null) is rejected")
    void moveNullRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Position(1, 1).move(null));
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    @DisplayName("a step and its opposite return to the start")
    void stepAndBackIsIdentity(Direction d) {
        Direction opposite = switch (d) {
            case UP -> Direction.DOWN;
            case DOWN -> Direction.UP;
            case LEFT -> Direction.RIGHT;
            case RIGHT -> Direction.LEFT;
        };
        Position start = new Position(4, 4);
        assertEquals(start, start.move(d).move(opposite));
    }

    @Test
    @DisplayName("the four neighbours are distinct and each is exactly 1 away")
    void fourNeighbours() {
        Position p = new Position(4, 4);
        java.util.Set<Position> seen = new java.util.HashSet<>();
        for (Direction d : Direction.values()) {
            Position n = p.move(d);
            assertEquals(1, p.manhattanDistance(n));
            seen.add(n);
        }
        assertEquals(4, seen.size());
    }

    @Test
    @DisplayName("negative coordinates are representable (bounds are the maze's job)")
    void negativeCoordinates() {
        assertEquals(new Position(-1, 0), new Position(0, 0).move(Direction.LEFT));
    }

    @ParameterizedTest
    @CsvSource({"0,0,0,0,0", "0,0,3,4,7", "3,4,0,0,7", "5,5,5,9,4", "-2,-3,2,3,10"})
    @DisplayName("Manhattan distance is |dx| + |dy| and symmetric")
    void manhattan(int x1, int y1, int x2, int y2, int expected) {
        assertEquals(expected, new Position(x1, y1).manhattanDistance(new Position(x2, y2)));
        assertEquals(expected, new Position(x2, y2).manhattanDistance(new Position(x1, y1)));
    }

    @Test
    @DisplayName("manhattanDistance(null) is rejected")
    void manhattanNullRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Position(1, 1).manhattanDistance(null));
    }

    @ParameterizedTest
    @CsvSource({"1,0,0", "2,1,90", "1,2,180", "0,1,270", "2,0,45", "2,2,135", "0,2,225", "0,0,315"})
    @DisplayName("bearing from (1,1): 0 = North, 90 = East, 180 = South, 270 = West")
    void bearingToEightWindPoints(int tx, int ty, double expected) {
        assertEquals(expected, new Position(1, 1).bearingTo(new Position(tx, ty)), EPS);
    }

    @Test
    @DisplayName("bearing to the same cell is 0 and bearing is always in [0, 360)")
    void bearingRange() {
        assertEquals(0.0, new Position(3, 3).bearingTo(new Position(3, 3)), EPS);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -5; dy <= 5; dy++) {
                double b = new Position(10, 10).bearingTo(new Position(10 + dx, 10 + dy));
                assertTrue(b >= 0.0 && b < 360.0, "bearing out of range: " + b);
            }
        }
    }

    @Test
    @DisplayName("bearingTo(null) is rejected")
    void bearingNullRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Position(1, 1).bearingTo(null));
    }

    @Test
    @DisplayName("toMap gives {x, y} in that order")
    void toMapShape() {
        Map<String, Object> m = new Position(7, 9).toMap();
        assertEquals("{x=7, y=9}", m.toString());
        assertEquals(java.util.List.of("x", "y"), new java.util.ArrayList<>(m.keySet()));
        assertEquals(7, m.get("x"));
        assertEquals(9, m.get("y"));
    }

    @Test
    @DisplayName("toMap returns a fresh map each time, so callers cannot corrupt the position")
    void toMapIsACopy() {
        Position p = new Position(1, 2);
        Map<String, Object> m = p.toMap();
        m.put("x", 99);
        assertEquals(1, p.getX());
        assertEquals(1, p.toMap().get("x"));
        assertNotSame(p.toMap(), p.toMap());
        assertTrue(p.toMap() instanceof LinkedHashMap);
    }

    @Test
    @DisplayName("equals and hashCode follow the coordinates")
    void equalsAndHashCode() {
        Position a = new Position(2, 3);
        assertEquals(a, new Position(2, 3));
        assertEquals(a.hashCode(), new Position(2, 3).hashCode());
        assertEquals(a, a);
        assertNotEquals(a, new Position(3, 2));
        assertNotEquals(a, new Position(2, 4));
        assertFalse(a.equals(null));
        assertFalse(a.equals("(2,3)"));
    }

    @Test
    @DisplayName("works as a HashSet / HashMap key")
    void usableAsKey() {
        java.util.Set<Position> set = new java.util.HashSet<>();
        set.add(new Position(1, 1));
        assertTrue(set.contains(new Position(1, 1)));
        assertFalse(set.contains(new Position(1, 2)));
    }

    @ParameterizedTest
    @EnumSource(Direction.class)
    @DisplayName("directionTo names the direction of a one-step move to a neighbour")
    void directionToNeighbour(Direction d) {
        Position from = new Position(4, 4);
        assertEquals(java.util.Optional.of(d), from.directionTo(from.move(d)));
    }

    @Test
    @DisplayName("directionTo is empty for the same cell, a diagonal, a far cell, and null is rejected")
    void directionToNonNeighbour() {
        Position from = new Position(4, 4);
        assertTrue(from.directionTo(from).isEmpty());
        assertTrue(from.directionTo(new Position(5, 5)).isEmpty());
        assertTrue(from.directionTo(new Position(4, 6)).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> from.directionTo(null));
    }

    @Test
    @DisplayName("toString is (x,y)")
    void toStringFormat() {
        assertEquals("(3,4)", new Position(3, 4).toString());
    }
}
