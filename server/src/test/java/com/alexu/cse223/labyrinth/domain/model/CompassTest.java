package com.alexu.cse223.labyrinth.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestMazes;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CompassTest {

    private static final double EPS = 1e-9;

    private static Position p(int x, int y) {
        return new Position(x, y);
    }

    // ------------------------------------------------------------------ path-aware bearing

    @Test
    @DisplayName("the arrow aims at the first step of the walk, not through the wall: exit is East, arrow says South")
    void pathAwareAroundWall() {
        Maze m = TestMazes.wallBetween();
        assertEquals(90.0, p(1, 1).bearingTo(p(3, 1)), EPS, "the straight-line bearing would be East");
        assertEquals(180.0, Compass.computeNearestExitBearing(m, p(1, 1)), EPS);
    }

    @Test
    @DisplayName("the arrow turns as the hero walks round the wall: South, then East at the gap, then North")
    void arrowFollowsTheRoute() {
        Maze m = TestMazes.wallBetween();
        assertEquals(180.0, Compass.computeNearestExitBearing(m, p(1, 3)), EPS);
        assertEquals(90.0, Compass.computeNearestExitBearing(m, p(1, 6)), EPS, "at the gap row the way is East");
        assertEquals(0.0, Compass.computeNearestExitBearing(m, p(3, 6)), EPS, "past the gap the way is North");
        assertEquals(0.0, Compass.computeNearestExitBearing(m, p(3, 3)), EPS);
    }

    @Test
    @DisplayName("in an open arena the first step of a shortest path is East or South (towards the far exit)")
    void openArena() {
        double b = Compass.computeNearestExitBearing(TestMazes.arena(), p(1, 1));
        assertTrue(b == 90.0 || b == 180.0, "unexpected bearing " + b);
    }

    @Test
    @DisplayName("a straight run gives the straight bearing: exit directly South")
    void straightLine() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        TestMazes.put(g, 4, 8, CellType.EXIT);
        assertEquals(180.0, Compass.computeNearestExitBearing(TestMazes.fromGrid("s", g), p(4, 2)), EPS);
    }

    @Test
    @DisplayName("the arrow never points into a well when a safe first step exists")
    void avoidsWells() {
        assertEquals(180.0, Compass.computeNearestExitBearing(TestMazes.arenaWithWell(), p(1, 1)), EPS);
    }

    @Test
    @DisplayName("standing on the exit gives bearing 0")
    void onExit() {
        assertEquals(0.0, Compass.computeNearestExitBearing(TestMazes.arena(), TestMazes.EXIT), EPS);
    }

    // ------------------------------------------------------------------ nearest exit

    @Test
    @DisplayName("with two exits the one with the shorter walk wins, even if the other is closer as the crow flies")
    void shorterWalkBeatsShorterDistance() {
        Maze m = TestMazes.shortcutTrap();
        assertTrue(p(4, 3).manhattanDistance(p(4, 1)) < p(4, 3).manhattanDistance(p(4, 6)));
        assertEquals(180.0, Compass.computeNearestExitBearing(m, p(4, 3)), EPS, "must head for the south exit");
    }

    @Test
    @DisplayName("with two open exits the arrow points to the nearer one")
    void nearerOfTwoExits() {
        Maze m = TestMazes.arenaTwoExits();
        assertEquals(180.0, Compass.computeNearestExitBearing(m, p(1, 6)), EPS, "exit (1,8) is 2 steps South");
        assertEquals(90.0, Compass.computeNearestExitBearing(m, p(7, 8)), EPS, "exit (8,8) is 1 step East");
    }

    @Test
    @DisplayName("standing on any one of several exits gives bearing 0")
    void onEitherExit() {
        Maze m = TestMazes.arenaTwoExits();
        assertEquals(0.0, Compass.computeNearestExitBearing(m, p(8, 8)), EPS);
        assertEquals(0.0, Compass.computeNearestExitBearing(m, p(1, 8)), EPS);
    }

    // ------------------------------------------------------------------ unreachable exits

    @Test
    @DisplayName("when the only exit is sealed off, the arrow falls back to the straight-line bearing (South-East)")
    void unreachableFallsBackToStraightLine() {
        assertEquals(135.0, Compass.computeNearestExitBearing(TestMazes.walledOff(), p(1, 1)), EPS);
    }

    @Test
    @DisplayName("an unreachable exit is ignored in favour of a reachable one, even if it is closer")
    void unreachableExitIgnoredWhenAnotherIsReachable() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        for (int y = 1; y <= 8; y++) {
            TestMazes.put(g, 5, y, CellType.WALL);
        }
        TestMazes.put(g, 6, 1, CellType.EXIT);
        TestMazes.put(g, 3, 6, CellType.EXIT);
        Maze m = TestMazes.fromGrid("two", g);
        assertEquals(3, p(3, 1).manhattanDistance(p(6, 1)));
        assertEquals(180.0, Compass.computeNearestExitBearing(m, p(3, 1)), EPS, "straight down column 3");
    }

    @Test
    @DisplayName("with several sealed exits the fallback aims at the nearest one by distance")
    void fallbackPicksNearestSealedExit() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        for (int y = 1; y <= 8; y++) {
            TestMazes.put(g, 5, y, CellType.WALL);
        }
        TestMazes.put(g, 6, 1, CellType.EXIT);
        TestMazes.put(g, 8, 8, CellType.EXIT);
        assertEquals(90.0, Compass.computeNearestExitBearing(TestMazes.fromGrid("sealed", g), p(1, 1)), EPS);
    }

    @Test
    @DisplayName("an exit behind a cracked wall counts as unreachable until the wall is broken")
    void crackedWallGate() {
        Maze m = TestMazes.crackedGate();
        assertEquals(135.0, Compass.computeNearestExitBearing(m, p(1, 1)), EPS, "fallback while sealed");
        m.setCellType(p(5, 4), CellType.FLOOR);
        double b = Compass.computeNearestExitBearing(m, p(1, 1));
        assertTrue(b == 90.0 || b == 180.0, "now a real path exists, got " + b);
    }

    // ------------------------------------------------------------------ degenerate input

    @Test
    @DisplayName("null maze, null hero or a maze with no exits give bearing 0")
    void degenerateInputs() {
        assertEquals(0.0, Compass.computeNearestExitBearing(null, p(1, 1)), EPS);
        assertEquals(0.0, Compass.computeNearestExitBearing(TestMazes.arena(), null), EPS);
        Maze noExits = TestMazes.raw("n", 10, 10, TestMazes.arenaGrid(10, 10), p(1, 1), List.of(), List.of());
        assertEquals(0.0, Compass.computeNearestExitBearing(noExits, p(2, 2)), EPS);
    }

    @Test
    @DisplayName("the bearing is always in [0, 360) for every hero cell of every fixture")
    void alwaysInRange() {
        for (Maze m : List.of(TestMazes.arena(), TestMazes.arenaWithWell(), TestMazes.arenaWithLoopholes(),
                              TestMazes.wallBetween(), TestMazes.shortcutTrap(), TestMazes.walledOff())) {
            for (int y = 1; y < m.getHeight() - 1; y++) {
                for (int x = 1; x < m.getWidth() - 1; x++) {
                    double b = Compass.computeNearestExitBearing(m, p(x, y));
                    assertTrue(b >= 0.0 && b < 360.0, m.getId() + " " + p(x, y) + " -> " + b);
                }
            }
        }
    }

    // ------------------------------------------------------------------ cardinal labels

    @ParameterizedTest
    @CsvSource({"0,N", "45,NE", "90,E", "135,SE", "180,S", "225,SW", "270,W", "315,NW"})
    @DisplayName("each of the 8 wind points maps to its label")
    void windPoints(double bearing, String label) {
        assertEquals(label, Compass.bearingToCardinal(bearing));
    }

    @ParameterizedTest
    @CsvSource({
        "22.4,N", "22.5,NE", "67.4,NE", "67.5,E", "112.4,E", "112.5,SE",
        "337.4,NW", "337.5,N", "359.9,N", "202.4,S", "202.5,SW"})
    @DisplayName("sector boundaries: each label covers 45 degrees centred on its direction")
    void sectorBoundaries(double bearing, String label) {
        assertEquals(label, Compass.bearingToCardinal(bearing));
    }

    @ParameterizedTest
    @CsvSource({"360,N", "405,NE", "720,N", "-45,NW", "-90,W", "-360,N"})
    @DisplayName("bearings outside [0, 360) are normalised first")
    void normalisation(double bearing, String label) {
        assertEquals(label, Compass.bearingToCardinal(bearing));
    }
}
