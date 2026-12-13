package com.alexu.cse223.labyrinth;

import com.alexu.cse223.labyrinth.domain.model.Cell;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared, deterministic maze fixtures. Every factory returns a FRESH maze, because cells are mutable
 * (loophole links, v2 terrain changes) and tests must never share state.
 *
 * <p>Coordinates are (x, y) with (0, 0) at the top-left; every fixture has a solid WALL border.
 */
public final class TestMazes {

    /** Entrance of the 10x10 fixtures. */
    public static final Position ENTRANCE = new Position(1, 1);
    /** Exit of the 10x10 fixtures. */
    public static final Position EXIT = new Position(8, 8);

    private TestMazes() {
    }

    // ------------------------------------------------------------------ building blocks

    /**
     * Builds a grid whose border is WALL and whose interior is FLOOR (no entrance, no exit).
     *
     * @param w width in cells
     * @param h height in cells
     * @return a fresh {@code grid[y][x]}
     */
    public static Cell[][] arenaGrid(int w, int h) {
        Cell[][] g = new Cell[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean border = x == 0 || y == 0 || x == w - 1 || y == h - 1;
                g[y][x] = new Cell(border ? CellType.WALL : CellType.FLOOR, new Position(x, y));
            }
        }
        return g;
    }

    /**
     * Replaces one cell of a grid with a fresh cell of the given type.
     *
     * @param g grid to edit
     * @param x column
     * @param y row
     * @param t new terrain
     */
    public static void put(Cell[][] g, int x, int y, CellType t) {
        g[y][x] = new Cell(t, new Position(x, y));
    }

    /**
     * Links two LOOPHOLE cells to each other (the cells must already be LOOPHOLE).
     *
     * @param g  grid to edit
     * @param x1 first column
     * @param y1 first row
     * @param x2 second column
     * @param y2 second row
     */
    public static void pair(Cell[][] g, int x1, int y1, int x2, int y2) {
        g[y1][x1].setPairedLoophole(g[y2][x2]);
        g[y2][x2].setPairedLoophole(g[y1][x1]);
    }

    /**
     * Wraps a grid in a Maze exactly as given: no validation, explicit metadata.
     *
     * @param id       maze id
     * @param w        declared width
     * @param h        declared height
     * @param g        grid
     * @param entrance entrance coordinate, may be null
     * @param exits    exit coordinates
     * @param pairs    loophole pairs
     * @return the maze, not validated
     */
    public static Maze raw(String id, int w, int h, Cell[][] g, Position entrance,
                           List<Position> exits, List<Position[]> pairs) {
        return new Maze(id, "Test " + id, "TEST", w, h, g, entrance, exits, pairs);
    }

    /**
     * Wraps a grid in a Maze, discovering the first ENTRANCE, every EXIT and every linked loophole pair.
     * Not validated, so invalid grids can be built on purpose.
     *
     * @param id maze id
     * @param g  grid
     * @return the maze, not validated
     */
    public static Maze fromGrid(String id, Cell[][] g) {
        int h = g.length;
        int w = g[0].length;
        Position entrance = null;
        List<Position> exits = new ArrayList<>();
        List<Position[]> pairs = new ArrayList<>();
        for (int y = 0; y < h; y++) {
            int rowLength = g[y] == null ? 0 : g[y].length;     // tolerate ragged grids built on purpose
            for (int x = 0; x < Math.min(w, rowLength); x++) {
                Cell c = g[y][x];
                if (c == null) {
                    continue;
                }
                if (c.getType() == CellType.ENTRANCE && entrance == null) {
                    entrance = c.getPosition();
                } else if (c.getType() == CellType.EXIT) {
                    exits.add(c.getPosition());
                }
                Cell partner = c.getPairedLoophole();
                if (partner != null && isBefore(c.getPosition(), partner.getPosition())) {
                    pairs.add(new Position[] {c.getPosition(), partner.getPosition()});
                }
            }
        }
        return raw(id, w, h, g, entrance, exits, pairs);
    }

    /**
     * Draws a maze as text, one string per row: {@code #} WALL, {@code .} FLOOR, {@code S} ENTRANCE, {@code X} EXIT.
     * Not validated, so dead ends and sealed pockets can be built on purpose.
     *
     * @param id   maze id
     * @param rows equal-length rows, top row first
     * @return the maze
     */
    public static Maze fromRows(String id, String... rows) {
        Cell[][] g = new Cell[rows.length][rows[0].length()];
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                CellType t = switch (rows[y].charAt(x)) {
                    case '#' -> CellType.WALL;
                    case 'S' -> CellType.ENTRANCE;
                    case 'X' -> CellType.EXIT;
                    default -> CellType.FLOOR;
                };
                put(g, x, y, t);
            }
        }
        return fromGrid(id, g);
    }

    private static boolean isBefore(Position a, Position b) {
        return a.getY() < b.getY() || (a.getY() == b.getY() && a.getX() < b.getX());
    }

    private static Cell[][] arena10() {
        Cell[][] g = arenaGrid(10, 10);
        put(g, 1, 1, CellType.ENTRANCE);
        put(g, 8, 8, CellType.EXIT);
        return g;
    }

    /** Fills the column x with WALL for y = 1..h-2. */
    private static void wallColumn(Cell[][] g, int x) {
        for (int y = 1; y < g.length - 1; y++) {
            put(g, x, y, CellType.WALL);
        }
    }

    // ------------------------------------------------------------------ 10x10 fixtures

    /** @return open 10x10 arena: entrance (1,1), exit (8,8), nothing else */
    public static Maze arena() {
        return fromGrid("arena", arena10());
    }

    /** @return the arena with a WELL at (2,1), directly right of the entrance */
    public static Maze arenaWithWell() {
        Cell[][] g = arena10();
        put(g, 2, 1, CellType.WELL);
        return fromGrid("well", g);
    }

    /** @return the arena with one LOOPHOLE pair: (3,3) and (6,6) */
    public static Maze arenaWithLoopholes() {
        Cell[][] g = arena10();
        put(g, 3, 3, CellType.LOOPHOLE);
        put(g, 6, 6, CellType.LOOPHOLE);
        pair(g, 3, 3, 6, 6);
        return fromGrid("loopholes", g);
    }

    /** @return the arena with two exits: (8,8) and (1,8) */
    public static Maze arenaTwoExits() {
        Cell[][] g = arena10();
        put(g, 1, 8, CellType.EXIT);
        return fromGrid("two-exits", g);
    }

    /** @return the arena with a CRACKED_WALL at (2,2) (solid for the hero) */
    public static Maze arenaWithCrackedWall() {
        Cell[][] g = arena10();
        put(g, 2, 2, CellType.CRACKED_WALL);
        return fromGrid("cracked", g);
    }

    /** @return the arena with RUBBLE at (4,3), made through the legal FLOOR to RUBBLE transition */
    public static Maze arenaWithRubble() {
        Maze m = arena();
        m.setCellType(new Position(4, 3), CellType.RUBBLE);
        return m;
    }

    /** @return INVALID: a full WALL column at x=5 seals the exit away from the entrance */
    public static Maze walledOff() {
        Cell[][] g = arena10();
        wallColumn(g, 5);
        return fromGrid("walled-off", g);
    }

    /** @return valid: the same sealing wall, but a LOOPHOLE pair (3,3) and (7,3) bridges it */
    public static Maze loopholeBridge() {
        Cell[][] g = arena10();
        wallColumn(g, 5);
        put(g, 3, 3, CellType.LOOPHOLE);
        put(g, 7, 3, CellType.LOOPHOLE);
        pair(g, 3, 3, 7, 3);
        return fromGrid("bridge", g);
    }

    /** @return valid: the wall column at x=5 has one gap, (5,4), and it is a WELL (the only way through) */
    public static Maze wellGate() {
        Cell[][] g = arena10();
        wallColumn(g, 5);
        put(g, 5, 4, CellType.WELL);
        return fromGrid("well-gate", g);
    }

    /** @return INVALID: the only gap in the wall column is a CRACKED_WALL at (5,4), solid for the hero */
    public static Maze crackedGate() {
        Cell[][] g = arena10();
        wallColumn(g, 5);
        put(g, 5, 4, CellType.CRACKED_WALL);
        return fromGrid("cracked-gate", g);
    }

    // ------------------------------------------------------------------ 8x8 compass fixtures

    /**
     * 8x8. Entrance (1,1) sits in a one-wide pocket: WALL at (2,1)..(2,5), gap at (2,6). Exit (3,1) is
     * right next to the wall, so the straight-line bearing is East but the only way there starts South.
     *
     * @return the pocket maze
     */
    public static Maze wallBetween() {
        Cell[][] g = arenaGrid(8, 8);
        put(g, 1, 1, CellType.ENTRANCE);
        put(g, 3, 1, CellType.EXIT);
        for (int y = 1; y <= 5; y++) {
            put(g, 2, y, CellType.WALL);
        }
        return fromGrid("wall-between", g);
    }

    /**
     * 8x8. Entrance (4,3). Exit A (4,1) is 2 cells away in a straight line but walled in: the walk there
     * is 6 steps starting East. Exit B (4,6) is 3 cells away and 3 steps South. Nearest by distance is A,
     * nearest by path is B.
     *
     * @return the trap maze
     */
    public static Maze shortcutTrap() {
        Cell[][] g = arenaGrid(8, 8);
        put(g, 4, 3, CellType.ENTRANCE);
        put(g, 4, 1, CellType.EXIT);
        put(g, 4, 6, CellType.EXIT);
        put(g, 3, 1, CellType.WALL);
        put(g, 3, 2, CellType.WALL);
        put(g, 4, 2, CellType.WALL);
        put(g, 5, 2, CellType.WALL);
        return fromGrid("shortcut-trap", g);
    }
}
