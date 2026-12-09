package com.alexu.cse223.labyrinth.domain.model;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestMazes;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MazeTest {

    private static Position p(int x, int y) {
        return new Position(x, y);
    }

    private static Maze sized(int w, int h) {
        Cell[][] g = TestMazes.arenaGrid(w, h);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        TestMazes.put(g, w - 2, h - 2, CellType.EXIT);
        return TestMazes.fromGrid("sized", g);
    }

    private static String message(Maze m) {
        return assertThrows(IllegalStateException.class, m::validate).getMessage();
    }

    // ------------------------------------------------------------------ accessors and bounds

    @Test
    @DisplayName("accessors expose the metadata the maze was built with")
    void accessors() {
        Maze m = TestMazes.arena();
        assertEquals("arena", m.getId());
        assertEquals("Test arena", m.getName());
        assertEquals("TEST", m.getSourceFormat());
        assertEquals(10, m.getWidth());
        assertEquals(10, m.getHeight());
        assertEquals(TestMazes.ENTRANCE, m.getEntrance());
        assertEquals(List.of(TestMazes.EXIT), m.getExits());
        assertTrue(m.getLoopholePairs().isEmpty());
    }

    @Test
    @DisplayName("exit and loophole-pair lists cannot be modified from outside")
    void listsAreUnmodifiable() {
        Maze m = TestMazes.arenaWithLoopholes();
        assertThrows(UnsupportedOperationException.class, () -> m.getExits().add(p(2, 2)));
        assertThrows(UnsupportedOperationException.class, () -> m.getLoopholePairs().clear());
    }

    @Test
    @DisplayName("null exit and pair lists become empty lists")
    void nullListsBecomeEmpty() {
        Maze m = TestMazes.raw("n", 10, 10, TestMazes.arenaGrid(10, 10), null, null, null);
        assertTrue(m.getExits().isEmpty());
        assertTrue(m.getLoopholePairs().isEmpty());
    }

    @Test
    @DisplayName("isInBounds is true on all four edges and false one step outside (and for null)")
    void inBounds() {
        Maze m = TestMazes.arena();
        assertTrue(m.isInBounds(p(0, 0)));
        assertTrue(m.isInBounds(p(9, 9)));
        assertTrue(m.isInBounds(p(0, 9)));
        assertTrue(m.isInBounds(p(9, 0)));
        assertFalse(m.isInBounds(p(-1, 0)));
        assertFalse(m.isInBounds(p(0, -1)));
        assertFalse(m.isInBounds(p(10, 0)));
        assertFalse(m.isInBounds(p(0, 10)));
        assertFalse(m.isInBounds(null));
    }

    @Test
    @DisplayName("getCell returns the right terrain and rejects out-of-bounds or null")
    void getCell() {
        Maze m = TestMazes.arena();
        assertEquals(CellType.WALL, m.getCell(p(0, 0)).getType());
        assertEquals(CellType.ENTRANCE, m.getCell(p(1, 1)).getType());
        assertEquals(CellType.FLOOR, m.getCell(p(4, 4)).getType());
        assertEquals(CellType.EXIT, m.getCell(p(8, 8)).getType());
        assertEquals(p(4, 4), m.getCell(p(4, 4)).getPosition());
        assertThrows(IllegalArgumentException.class, () -> m.getCell(p(10, 0)));
        assertThrows(IllegalArgumentException.class, () -> m.getCell(p(-1, 3)));
        assertThrows(IllegalArgumentException.class, () -> m.getCell(null));
    }

    // ------------------------------------------------------------------ validate(): accepted

    @Test
    @DisplayName("validate accepts every valid fixture")
    void validFixtures() {
        assertDoesNotThrow(() -> TestMazes.arena().validate());
        assertDoesNotThrow(() -> TestMazes.arenaWithWell().validate());
        assertDoesNotThrow(() -> TestMazes.arenaWithLoopholes().validate());
        assertDoesNotThrow(() -> TestMazes.arenaTwoExits().validate());
        assertDoesNotThrow(() -> TestMazes.arenaWithCrackedWall().validate());
        assertDoesNotThrow(() -> TestMazes.arenaWithRubble().validate());
        assertDoesNotThrow(() -> TestMazes.wallBetween().validate());
        assertDoesNotThrow(() -> TestMazes.shortcutTrap().validate());
    }

    @Test
    @DisplayName("the size limits 8 and 40 are inclusive")
    void sizeBoundariesAccepted() {
        assertDoesNotThrow(() -> sized(8, 8).validate());
        assertDoesNotThrow(() -> sized(40, 40).validate());
        assertDoesNotThrow(() -> sized(8, 40).validate());
        assertDoesNotThrow(() -> sized(40, 8).validate());
    }

    @Test
    @DisplayName("an exit behind a WELL still counts as reachable (the hero may enter wells)")
    void exitBehindWellIsReachable() {
        assertDoesNotThrow(() -> TestMazes.wellGate().validate());
    }

    @Test
    @DisplayName("an exit reachable only through a loophole pair is reachable")
    void loopholeBridgesAWall() {
        assertDoesNotThrow(() -> TestMazes.loopholeBridge().validate());
    }

    // ------------------------------------------------------------------ validate(): rejected

    @Test
    @DisplayName("sizes just outside 8..40 are rejected, in either dimension")
    void sizeOutOfRange() {
        for (int[] wh : new int[][] {{7, 8}, {8, 7}, {41, 10}, {10, 41}, {7, 7}, {41, 41}}) {
            String msg = message(sized(wh[0], wh[1]));
            assertTrue(msg.contains("between 8 and 40"), wh[0] + "x" + wh[1] + ": " + msg);
        }
    }

    @Test
    @DisplayName("no ENTRANCE is rejected")
    void noEntrance() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 8, 8, CellType.EXIT);
        assertTrue(message(TestMazes.fromGrid("x", g)).contains("exactly 1 ENTRANCE"));
    }

    @Test
    @DisplayName("two ENTRANCE cells are rejected")
    void twoEntrances() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        TestMazes.put(g, 2, 2, CellType.ENTRANCE);
        TestMazes.put(g, 8, 8, CellType.EXIT);
        assertTrue(message(TestMazes.fromGrid("x", g)).contains("exactly 1 ENTRANCE"));
    }

    @Test
    @DisplayName("a maze whose entrance coordinate was not supplied is rejected even if the grid has one")
    void entranceCoordinateMissing() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        TestMazes.put(g, 8, 8, CellType.EXIT);
        Maze m = TestMazes.raw("x", 10, 10, g, null, List.of(p(8, 8)), List.of());
        assertTrue(message(m).contains("ENTRANCE"));
    }

    @Test
    @DisplayName("no EXIT is rejected")
    void noExit() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        assertTrue(message(TestMazes.fromGrid("x", g)).contains("at least 1 EXIT"));
    }

    @Test
    @DisplayName("an exit sealed off by a wall is rejected as unreachable")
    void sealedExit() {
        assertTrue(message(TestMazes.walledOff()).contains("not reachable"));
    }

    @Test
    @DisplayName("every exit must be reachable: one reachable and one sealed exit is still rejected")
    void oneSealedExitAmongTwo() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        TestMazes.put(g, 3, 3, CellType.EXIT);
        for (int y = 1; y <= 8; y++) {
            TestMazes.put(g, 5, y, CellType.WALL);
        }
        TestMazes.put(g, 8, 8, CellType.EXIT);
        assertTrue(message(TestMazes.fromGrid("x", g)).contains("not reachable"));
    }

    @Test
    @DisplayName("a CRACKED_WALL is solid, so an exit behind only a cracked wall is rejected until it is broken")
    void crackedWallBlocksReachability() {
        Maze m = TestMazes.crackedGate();
        assertTrue(message(m).contains("not reachable"));
        m.setCellType(p(5, 4), CellType.FLOOR);
        assertDoesNotThrow(m::validate);
    }

    @Test
    @DisplayName("an unpaired LOOPHOLE is rejected")
    void unpairedLoophole() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        TestMazes.put(g, 8, 8, CellType.EXIT);
        TestMazes.put(g, 3, 3, CellType.LOOPHOLE);
        assertTrue(message(TestMazes.fromGrid("x", g)).contains("LOOPHOLE"));
    }

    @Test
    @DisplayName("loopholes must pair symmetrically: A to B and C to A is rejected")
    void asymmetricLoopholes() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        TestMazes.put(g, 8, 8, CellType.EXIT);
        TestMazes.put(g, 3, 3, CellType.LOOPHOLE);
        TestMazes.put(g, 6, 6, CellType.LOOPHOLE);
        TestMazes.put(g, 3, 6, CellType.LOOPHOLE);
        TestMazes.pair(g, 3, 3, 6, 6);
        g[6][3].setPairedLoophole(g[3][3]);
        assertTrue(message(TestMazes.fromGrid("x", g)).contains("LOOPHOLE"));
    }

    @Test
    @DisplayName("structural defects in the grid are rejected: null cell, short row, wrong row count, null grid")
    void malformedGrids() {
        Cell[][] nullCell = TestMazes.arenaGrid(10, 10);
        TestMazes.put(nullCell, 1, 1, CellType.ENTRANCE);
        TestMazes.put(nullCell, 8, 8, CellType.EXIT);
        nullCell[3][3] = null;
        assertTrue(message(TestMazes.fromGrid("a", nullCell)).contains("Null cell"));

        Cell[][] shortRow = TestMazes.arenaGrid(10, 10);
        TestMazes.put(shortRow, 1, 1, CellType.ENTRANCE);
        TestMazes.put(shortRow, 8, 8, CellType.EXIT);
        shortRow[2] = new Cell[5];
        assertTrue(message(TestMazes.fromGrid("b", shortRow)).contains("Row 2"));

        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        TestMazes.put(g, 8, 8, CellType.EXIT);
        Maze wrongCount = TestMazes.raw("c", 10, 11, g, p(1, 1), List.of(p(8, 8)), List.of());
        assertTrue(message(wrongCount).contains("row count"));

        Maze noGrid = TestMazes.raw("d", 10, 10, null, p(1, 1), List.of(p(8, 8)), List.of());
        assertTrue(message(noGrid).contains("row count"));
    }

    // ------------------------------------------------------------------ neighbours

    @Test
    @DisplayName("a corner cell has exactly two open neighbours, in UP, DOWN, LEFT, RIGHT order")
    void cornerNeighbours() {
        Maze m = TestMazes.arena();
        assertEquals(List.of(p(1, 2), p(2, 1)), m.getWalkableNeighboursForEnemy(p(1, 1)));
        assertEquals(List.of(p(1, 2), p(2, 1)), m.getWalkableNeighboursForHero(p(1, 1)));
    }

    @Test
    @DisplayName("an interior cell has four open neighbours")
    void interiorNeighbours() {
        assertEquals(4, TestMazes.arena().getWalkableNeighboursForEnemy(p(4, 4)).size());
    }

    @Test
    @DisplayName("the hero may step into a well, an enemy may not")
    void wellNeighbours() {
        Maze m = TestMazes.arenaWithWell();
        assertTrue(m.getWalkableNeighboursForHero(p(1, 1)).contains(p(2, 1)));
        assertFalse(m.getWalkableNeighboursForEnemy(p(1, 1)).contains(p(2, 1)));
    }

    @Test
    @DisplayName("the hero may step onto a loophole, an enemy may not")
    void loopholeNeighbours() {
        Maze m = TestMazes.arenaWithLoopholes();
        assertTrue(m.getWalkableNeighboursForHero(p(3, 2)).contains(p(3, 3)));
        assertFalse(m.getWalkableNeighboursForEnemy(p(3, 2)).contains(p(3, 3)));
    }

    @Test
    @DisplayName("cracked walls and rubble block both the hero and enemies")
    void solidV2Terrain() {
        Maze cracked = TestMazes.arenaWithCrackedWall();
        assertFalse(cracked.getWalkableNeighboursForHero(p(2, 1)).contains(p(2, 2)));
        assertFalse(cracked.getWalkableNeighboursForEnemy(p(2, 1)).contains(p(2, 2)));
        Maze rubble = TestMazes.arenaWithRubble();
        assertFalse(rubble.getWalkableNeighboursForHero(p(4, 2)).contains(p(4, 3)));
        assertFalse(rubble.getWalkableNeighboursForEnemy(p(4, 2)).contains(p(4, 3)));
    }

    // ------------------------------------------------------------------ BFS paths

    private static void assertValidPath(Position from, List<Position> path, Position to) {
        assertFalse(path.isEmpty());
        assertEquals(to, path.get(path.size() - 1), "path must end at the target");
        assertFalse(path.contains(from), "path must not include the start");
        assertEquals(1, from.manhattanDistance(path.get(0)), "first step must be adjacent to the start");
        for (int i = 1; i < path.size(); i++) {
            assertEquals(1, path.get(i - 1).manhattanDistance(path.get(i)), "step " + i + " must be adjacent");
        }
    }

    @Test
    @DisplayName("enemy shortest path across the open arena has the Manhattan length and valid steps")
    void enemyPathInOpenArena() {
        Maze m = TestMazes.arena();
        List<Position> path = m.findShortestPathForEnemy(p(1, 1), p(8, 8));
        assertEquals(14, path.size());
        assertValidPath(p(1, 1), path, p(8, 8));
    }

    @Test
    @DisplayName("hero shortest path across the open arena has the Manhattan length")
    void heroPathInOpenArena() {
        List<Position> path = TestMazes.arena().findShortestPathForHero(p(1, 1), p(8, 8));
        assertEquals(14, path.size());
        assertValidPath(p(1, 1), path, p(8, 8));
    }

    @Test
    @DisplayName("an adjacent target is a one-step path")
    void adjacentTarget() {
        assertEquals(List.of(p(2, 1)), TestMazes.arena().findShortestPathForEnemy(p(1, 1), p(2, 1)));
    }

    @Test
    @DisplayName("same cell, null, out-of-bounds and unreachable targets give an empty path")
    void emptyPathCases() {
        Maze m = TestMazes.arena();
        assertTrue(m.findShortestPathForEnemy(p(1, 1), p(1, 1)).isEmpty());
        assertTrue(m.findShortestPathForEnemy(null, p(2, 2)).isEmpty());
        assertTrue(m.findShortestPathForEnemy(p(1, 1), null).isEmpty());
        assertTrue(m.findShortestPathForEnemy(p(1, 1), p(20, 20)).isEmpty());
        assertTrue(m.findShortestPathForEnemy(p(-1, 1), p(2, 2)).isEmpty());
        assertTrue(m.findShortestPathForHero(p(1, 1), p(1, 1)).isEmpty());
        assertTrue(TestMazes.walledOff().findShortestPathForEnemy(p(1, 1), p(8, 8)).isEmpty());
        assertTrue(TestMazes.walledOff().findShortestPathForHero(p(1, 1), p(8, 8)).isEmpty());
        assertTrue(m.findShortestPathForHero(p(1, 1), p(0, 0)).isEmpty(), "a wall cell is not a valid hero target");
    }

    @Test
    @DisplayName("enemy paths detour around a well, and a well cell itself is never reachable for an enemy")
    void enemyAvoidsWell() {
        Maze m = TestMazes.arenaWithWell();
        List<Position> path = m.findShortestPathForEnemy(p(1, 1), p(3, 1));
        assertEquals(4, path.size());
        assertFalse(path.contains(p(2, 1)));
        assertTrue(m.findShortestPathForEnemy(p(1, 1), p(2, 1)).isEmpty());
    }

    @Test
    @DisplayName("hero paths prefer the longer well-free route when one exists")
    void heroPrefersSafeRoute() {
        List<Position> path = TestMazes.arenaWithWell().findShortestPathForHero(p(1, 1), p(3, 1));
        assertEquals(4, path.size());
        assertFalse(path.contains(p(2, 1)));
    }

    @Test
    @DisplayName("hero path falls back through the well when it is the only way")
    void heroFallsBackThroughWell() {
        Maze m = TestMazes.wellGate();
        List<Position> path = m.findShortestPathForHero(p(1, 1), p(8, 8));
        assertValidPath(p(1, 1), path, p(8, 8));
        assertTrue(path.contains(p(5, 4)), "the only route crosses the well");
        assertTrue(m.findShortestPathForEnemy(p(1, 1), p(8, 8)).isEmpty(), "enemies cannot cross a well");
    }

    @Test
    @DisplayName("paths never pass through cracked walls or rubble")
    void pathsAvoidSolidV2Terrain() {
        List<Position> cracked = TestMazes.arenaWithCrackedWall().findShortestPathForHero(p(2, 1), p(2, 3));
        assertFalse(cracked.contains(p(2, 2)));
        List<Position> rubble = TestMazes.arenaWithRubble().findShortestPathForEnemy(p(4, 2), p(4, 4));
        assertFalse(rubble.contains(p(4, 3)));
        assertEquals(4, rubble.size());
    }

    // ------------------------------------------------------------------ floor positions

    @Test
    @DisplayName("getFloorPositions lists only FLOOR cells, in row-major order")
    void floorPositions() {
        List<Position> floors = TestMazes.arena().getFloorPositions();
        assertEquals(62, floors.size(), "8x8 interior minus entrance and exit");
        assertEquals(p(2, 1), floors.get(0), "(1,1) is the entrance, so row 1 starts at x=2");
        assertEquals(p(3, 1), floors.get(1));
        assertTrue(floors.contains(p(1, 2)));
        assertFalse(floors.contains(TestMazes.ENTRANCE));
        assertFalse(floors.contains(TestMazes.EXIT));
        assertEquals(61, TestMazes.arenaWithWell().getFloorPositions().size());
    }

    @Test
    @DisplayName("getFloorPositions returns a new list each time")
    void floorPositionsAreACopy() {
        Maze m = TestMazes.arena();
        List<Position> a = m.getFloorPositions();
        a.clear();
        assertEquals(62, m.getFloorPositions().size());
    }

    // ------------------------------------------------------------------ v2 terrain

    @Test
    @DisplayName("setCellType changes terrain and everything derived from it")
    void setCellTypeEffects() {
        Maze m = TestMazes.arena();
        m.setCellType(p(4, 3), CellType.RUBBLE);
        assertEquals(CellType.RUBBLE, m.getCell(p(4, 3)).getType());
        assertFalse(m.getFloorPositions().contains(p(4, 3)));
        assertFalse(m.getWalkableNeighboursForHero(p(4, 2)).contains(p(4, 3)));
        m.setCellType(p(4, 3), CellType.FLOOR);
        assertTrue(m.getFloorPositions().contains(p(4, 3)));
        assertTrue(m.getWalkableNeighboursForHero(p(4, 2)).contains(p(4, 3)));
    }

    @Test
    @DisplayName("setCellType rejects illegal transitions, out-of-bounds and null")
    void setCellTypeRejections() {
        Maze m = TestMazes.arena();
        assertThrows(IllegalStateException.class, () -> m.setCellType(p(4, 3), CellType.WALL));
        assertThrows(IllegalStateException.class, () -> m.setCellType(p(1, 1), CellType.RUBBLE));
        assertEquals(CellType.FLOOR, m.getCell(p(4, 3)).getType());
        assertThrows(IllegalArgumentException.class, () -> m.setCellType(p(50, 50), CellType.RUBBLE));
        assertThrows(IllegalArgumentException.class, () -> m.setCellType(null, CellType.RUBBLE));
    }

    // ------------------------------------------------------------------ deepCopy

    @Test
    @DisplayName("deepCopy has the same metadata and the same terrain, in new Cell objects")
    void deepCopyEqualButDistinct() {
        Maze m = TestMazes.arenaWithLoopholes();
        Maze c = m.deepCopy();
        assertNotSame(m, c);
        assertEquals(m.getId(), c.getId());
        assertEquals(m.getName(), c.getName());
        assertEquals(m.getSourceFormat(), c.getSourceFormat());
        assertEquals(m.getWidth(), c.getWidth());
        assertEquals(m.getHeight(), c.getHeight());
        assertEquals(m.getEntrance(), c.getEntrance());
        assertEquals(m.getExits(), c.getExits());
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < m.getWidth(); x++) {
                assertNotSame(m.getCell(p(x, y)), c.getCell(p(x, y)));
                assertEquals(m.getCell(p(x, y)).getType(), c.getCell(p(x, y)).getType());
            }
        }
        assertDoesNotThrow(c::validate);
    }

    @Test
    @DisplayName("changing the copy never changes the original, and the other way round")
    void deepCopyIsIsolated() {
        Maze m = TestMazes.arena();
        Maze c = m.deepCopy();
        c.setCellType(p(4, 3), CellType.RUBBLE);
        assertEquals(CellType.FLOOR, m.getCell(p(4, 3)).getType());
        m.setCellType(p(6, 6), CellType.RUBBLE);
        assertEquals(CellType.FLOOR, c.getCell(p(6, 6)).getType());
    }

    @Test
    @DisplayName("loopholes in the copy point at the copy's own cells, never at the original's")
    void deepCopyRelinksLoopholes() {
        Maze m = TestMazes.arenaWithLoopholes();
        Maze c = m.deepCopy();
        Cell a = c.getCell(p(3, 3));
        Cell b = c.getCell(p(6, 6));
        assertSame(b, a.getPairedLoophole());
        assertSame(a, b.getPairedLoophole());
        assertNotSame(m.getCell(p(6, 6)), a.getPairedLoophole());
        assertSame(m.getCell(p(6, 6)), m.getCell(p(3, 3)).getPairedLoophole());
    }

    @Test
    @DisplayName("the copy's loophole-pair list holds new arrays with the same coordinates")
    void deepCopyPairArrays() {
        Maze m = TestMazes.arenaWithLoopholes();
        Maze c = m.deepCopy();
        assertEquals(1, c.getLoopholePairs().size());
        Position[] orig = m.getLoopholePairs().get(0);
        Position[] copy = c.getLoopholePairs().get(0);
        assertNotSame(orig, copy);
        assertEquals(orig[0], copy[0]);
        assertEquals(orig[1], copy[1]);
    }

    @Test
    @DisplayName("deepCopy keeps v2 terrain changes and can itself be copied")
    void deepCopyKeepsTerrain() {
        Maze m = TestMazes.arenaWithRubble();
        Maze c = m.deepCopy().deepCopy();
        assertEquals(CellType.RUBBLE, c.getCell(p(4, 3)).getType());
        List<Position> all = new ArrayList<>(c.getFloorPositions());
        assertFalse(all.contains(p(4, 3)));
    }
}
