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

    // ------------------------------------------------------------------ absolute, direct bearing

    @Test
    @DisplayName("the needle points straight at the exit through the wall, ignoring the detour a walker would need")
    void pointsThroughWallsNotAroundThem() {
        Maze m = TestMazes.wallBetween();
        assertEquals(90.0, p(1, 1).bearingTo(p(3, 1)), EPS, "the straight-line bearing is East");
        assertEquals(90.0, Compass.computeNearestExitBearing(m, p(1, 1)), EPS);
    }

    @Test
    @DisplayName("the needle always matches the true bearing to the exit, never a path's first step")
    void matchesTrueBearingEverywhere() {
        Maze m = TestMazes.wallBetween();
        Position exit = p(3, 1);
        // a walker would have to go South first to get around the dividing wall, but the needle
        // never reflects that detour: it always equals the plain, unobstructed bearing to the exit.
        assertEquals(p(1, 3).bearingTo(exit), Compass.computeNearestExitBearing(m, p(1, 3)), EPS);
        assertEquals(p(1, 6).bearingTo(exit), Compass.computeNearestExitBearing(m, p(1, 6)), EPS);
        assertEquals(p(3, 6).bearingTo(exit), Compass.computeNearestExitBearing(m, p(3, 6)), EPS);
        assertEquals(p(3, 3).bearingTo(exit), Compass.computeNearestExitBearing(m, p(3, 3)), EPS);
    }

    @Test
    @DisplayName("in an open arena the bearing is the true South-East line to the far exit")
    void openArena() {
        assertEquals(135.0, Compass.computeNearestExitBearing(TestMazes.arena(), p(1, 1)), EPS);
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
    @DisplayName("a hazard between the hero and the exit does not bend the needle: it still points straight at the exit")
    void ignoresHazardsBetween() {
        assertEquals(135.0, Compass.computeNearestExitBearing(TestMazes.arenaWithWell(), p(1, 1)), EPS);
    }

    @Test
    @DisplayName("standing on the exit gives bearing 0")
    void onExit() {
        assertEquals(0.0, Compass.computeNearestExitBearing(TestMazes.arena(), TestMazes.EXIT), EPS);
    }

    // ------------------------------------------------------------------ nearest exit by straight-line distance

    @Test
    @DisplayName("the exit nearer in a straight line wins, even if the walk to it is longer")
    void nearerByDistanceWinsOverShorterWalk() {
        Maze m = TestMazes.shortcutTrap();
        assertTrue(p(4, 3).manhattanDistance(p(4, 1)) < p(4, 3).manhattanDistance(p(4, 6)));
        assertEquals(0.0, Compass.computeNearestExitBearing(m, p(4, 3)), EPS, "must point North, straight at the nearer exit");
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

    // ------------------------------------------------------------------ walls never change which exit is nearest

    @Test
    @DisplayName("a wall sealing off the only exit still gets the true bearing to it: South-East")
    void sealedExitStillGetsTrueBearing() {
        assertEquals(135.0, Compass.computeNearestExitBearing(TestMazes.walledOff(), p(1, 1)), EPS);
    }

    @Test
    @DisplayName("the nearer exit wins by straight-line distance even with a wall between hero and exit")
    void nearerExitWinsDespiteWallBetween() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        for (int y = 1; y <= 8; y++) {
            TestMazes.put(g, 5, y, CellType.WALL);
        }
        TestMazes.put(g, 6, 1, CellType.EXIT);
        TestMazes.put(g, 3, 6, CellType.EXIT);
        Maze m = TestMazes.fromGrid("two", g);
        assertEquals(3, p(3, 1).manhattanDistance(p(6, 1)));
        assertEquals(90.0, Compass.computeNearestExitBearing(m, p(3, 1)), EPS, "straight East at the nearer exit");
    }

    @Test
    @DisplayName("with several walled-off exits the needle still aims at the nearest one by distance")
    void nearestSealedExitByDistance() {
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
    @DisplayName("breaking a cracked wall never moves the exit, so the needle already pointed straight at it")
    void crackedWallNeverAffectsTheBearing() {
        Maze m = TestMazes.crackedGate();
        double before = Compass.computeNearestExitBearing(m, p(1, 1));
        assertEquals(135.0, before, EPS);
        m.setCellType(p(5, 4), CellType.FLOOR);
        double after = Compass.computeNearestExitBearing(m, p(1, 1));
        assertEquals(before, after, EPS, "the exit did not move, so the true bearing is unchanged");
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
