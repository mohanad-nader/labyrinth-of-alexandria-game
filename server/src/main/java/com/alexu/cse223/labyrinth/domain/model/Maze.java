package com.alexu.cse223.labyrinth.domain.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Rectangular grid representing a catacomb level.
 * Valid mazes must satisfy {@code 8 <= width, height <= 40}, contain exactly one ENTRANCE,
 * at least one EXIT, symmetric LOOPHOLE pairs, and reachability from ENTRANCE to every EXIT
 * through non-wall cells.
 */
public class Maze {
    public static final int MIN_DIMENSION = 8;
    public static final int MAX_DIMENSION = 40;

    private final String id;
    private final String name;
    private final String sourceFormat;
    private final int width;
    private final int height;
    private final Cell[][] grid;
    private final Position entrance;
    private final List<Position> exits;
    private final List<Position[]> loopholePairs;

    /**
     * Constructs a Maze instance (typically assembled via {@code MazeBuilder}).
     *
     * @param id            unique identifier used to load the maze by API
     * @param name          human-readable display title
     * @param sourceFormat  format label such as "JSON" or "LEGACY_TXT"
     * @param width         grid column count
     * @param height        grid row count
     * @param grid          2D array indexed as {@code grid[y][x]}
     * @param entrance      coordinate of the single ENTRANCE tile
     * @param exits         list of EXIT tile coordinates
     * @param loopholePairs list of 2-element arrays pairing loophole positions
     */
    public Maze(String id, String name, String sourceFormat, int width, int height,
                Cell[][] grid, Position entrance, List<Position> exits,
                List<Position[]> loopholePairs) {
        this.id = id;
        this.name = name;
        this.sourceFormat = sourceFormat;
        this.width = width;
        this.height = height;
        this.grid = grid;
        this.entrance = entrance;
        this.exits = exits == null ? List.of() : List.copyOf(exits);
        this.loopholePairs = loopholePairs == null ? List.of() : List.copyOf(loopholePairs);
    }

    /**
     * Returns the cell at the specified coordinate.
     *
     * @param pos target grid coordinate
     * @return the {@link Cell} at {@code pos}
     * @throws IllegalArgumentException if {@code pos} is null or outside grid bounds
     */
    public Cell getCell(Position pos) {
        if (pos == null || !isInBounds(pos)) {
            throw new IllegalArgumentException("Position out of bounds: " + pos);
        }
        return grid[pos.getY()][pos.getX()];
    }

    /**
     * Checks whether a coordinate lies within {@code [0, width) x [0, height)}.
     *
     * @param pos coordinate to test
     * @return true if inside the maze grid, false otherwise (including null)
     */
    public boolean isInBounds(Position pos) {
        if (pos == null) {
            return false;
        }
        return pos.getX() >= 0 && pos.getX() < width
                && pos.getY() >= 0 && pos.getY() < height;
    }

    /**
     * Returns adjacent positions an enemy guardian may legally move into.
     * Excludes WALL, WELL, and LOOPHOLE cells.
     *
     * @param pos current enemy coordinate
     * @return mutable list of valid adjacent positions
     */
    public List<Position> getWalkableNeighboursForEnemy(Position pos) {
        List<Position> result = new ArrayList<>();
        for (Direction d : Direction.values()) {
            Position next = pos.move(d);
            if (isInBounds(next) && getCell(next).isWalkableByEnemy()) {
                result.add(next);
            }
        }
        return result;
    }

    /**
     * Returns adjacent positions the hero may legally step into (all non-WALL cells).
     *
     * @param pos current hero coordinate
     * @return mutable list of valid adjacent positions
     */
    public List<Position> getWalkableNeighboursForHero(Position pos) {
        List<Position> result = new ArrayList<>();
        for (Direction d : Direction.values()) {
            Position next = pos.move(d);
            if (isInBounds(next) && getCell(next).isWalkableByHero()) {
                result.add(next);
            }
        }
        return result;
    }

    /**
     * Computes the shortest path for an enemy using Breadth-First Search (BFS),
     * traversing only enemy-walkable cells (excluding WALL, WELL, LOOPHOLE).
     *
     * @param from starting coordinate
     * @param to   target coordinate
     * @return ordered path excluding {@code from} and including {@code to}, or empty list if unreachable
     */
    public List<Position> findShortestPathForEnemy(Position from, Position to) {
        return bfsShortestPath(from, to, true, false);
    }

    /**
     * Computes the shortest path for the hero using BFS, preferring paths that avoid WELLs.
     * Falls back to any non-WALL cell if all paths cross a hazard.
     *
     * @param from starting coordinate
     * @param to   target coordinate
     * @return ordered path excluding {@code from} and including {@code to}, or empty list if unreachable
     */
    public List<Position> findShortestPathForHero(Position from, Position to) {
        List<Position> safePath = bfsShortestPath(from, to, false, true);
        if (!safePath.isEmpty()) {
            return safePath;
        }
        return bfsShortestPath(from, to, false, false);
    }

    private List<Position> bfsShortestPath(Position from, Position to,
                                           boolean enemyMode, boolean avoidWells) {
        if (from == null || to == null || !isInBounds(from) || !isInBounds(to) || from.equals(to)) {
            return Collections.emptyList();
        }

        Queue<Position> queue = new ArrayDeque<>();
        Map<Position, Position> parent = new HashMap<>();
        Set<Position> visited = new HashSet<>();

        queue.add(from);
        visited.add(from);

        while (!queue.isEmpty()) {
            Position current = queue.poll();
            List<Position> neighbours = enemyMode
                    ? getWalkableNeighboursForEnemy(current)
                    : getWalkableNeighboursForHero(current);

            for (Position next : neighbours) {
                if (avoidWells && getCell(next).getType() == CellType.WELL) {
                    continue;
                }
                if (visited.contains(next)) {
                    continue;
                }
                visited.add(next);
                parent.put(next, current);
                if (next.equals(to)) {
                    return reconstructPath(from, to, parent);
                }
                queue.add(next);
            }
        }
        return Collections.emptyList();
    }

    private List<Position> reconstructPath(Position from, Position to, Map<Position, Position> parent) {
        List<Position> path = new ArrayList<>();
        Position step = to;
        while (step != null && !step.equals(from)) {
            path.add(step);
            step = parent.get(step);
        }
        Collections.reverse(path);
        return path;
    }

    /**
     * Validates structural invariants of this maze:
     * dimensions within [8, 40], exactly one ENTRANCE, at least one EXIT,
     * every LOOPHOLE paired symmetrically, and every EXIT reachable from ENTRANCE
     * through non-WALL cells.
     *
     * @throws IllegalStateException if any normative rule is violated
     */
    public void validate() {
        if (width < MIN_DIMENSION || width > MAX_DIMENSION
                || height < MIN_DIMENSION || height > MAX_DIMENSION) {
            throw new IllegalStateException(
                    "Maze dimensions must be between 8 and 40, got " + width + "x" + height);
        }
        if (grid == null || grid.length != height) {
            throw new IllegalStateException("Grid row count does not match height " + height);
        }

        int entranceCount = 0;
        int exitCount = 0;

        for (int y = 0; y < height; y++) {
            if (grid[y] == null || grid[y].length != width) {
                throw new IllegalStateException("Row " + y + " length does not match width " + width);
            }
            for (int x = 0; x < width; x++) {
                Cell cell = grid[y][x];
                if (cell == null) {
                    throw new IllegalStateException("Null cell at (" + x + "," + y + ")");
                }
                if (cell.getType() == CellType.ENTRANCE) {
                    entranceCount++;
                } else if (cell.getType() == CellType.EXIT) {
                    exitCount++;
                } else if (cell.getType() == CellType.LOOPHOLE) {
                    Cell partner = cell.getPairedLoophole();
                    if (partner == null || partner.getPairedLoophole() != cell) {
                        throw new IllegalStateException(
                                "Unpaired or asymmetric LOOPHOLE at (" + x + "," + y + ")");
                    }
                }
            }
        }

        if (entranceCount != 1 || entrance == null) {
            throw new IllegalStateException("Maze must contain exactly 1 ENTRANCE, found " + entranceCount);
        }
        if (exitCount < 1 || exits.isEmpty()) {
            throw new IllegalStateException("Maze must contain at least 1 EXIT");
        }

        // BFS from entrance across all non-WALL cells (plus loophole teleports)
        Set<Position> reachable = new HashSet<>();
        Queue<Position> queue = new ArrayDeque<>();
        reachable.add(entrance);
        queue.add(entrance);

        while (!queue.isEmpty()) {
            Position current = queue.poll();
            for (Position next : getWalkableNeighboursForHero(current)) {
                if (reachable.add(next)) {
                    queue.add(next);
                }
            }
            Cell currentCell = getCell(current);
            if (currentCell.getType() == CellType.LOOPHOLE && currentCell.getPairedLoophole() != null) {
                Position teleportTarget = currentCell.getPairedLoophole().getPosition();
                if (reachable.add(teleportTarget)) {
                    queue.add(teleportTarget);
                }
            }
        }

        for (Position exit : exits) {
            if (!reachable.contains(exit)) {
                throw new IllegalStateException(
                        "EXIT at " + exit + " is not reachable from ENTRANCE " + entrance);
            }
        }
    }

    /**
     * Collects every {@link CellType#FLOOR} coordinate in the grid.
     * Used for enemy placement and random gem spawning.
     *
     * @return a new mutable list of FLOOR positions in row-major order
     */
    public List<Position> getFloorPositions() {
        List<Position> floors = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (grid[y][x].getType() == CellType.FLOOR) {
                    floors.add(grid[y][x].getPosition());
                }
            }
        }
        return floors;
    }

    /**
     * v2: changes the terrain of one cell, delegating the legality check to
     * {@link Cell#setType(CellType)}. No floor list is cached, so nothing else needs invalidating.
     *
     * @param pos target coordinate
     * @param type the new terrain type
     * @throws IllegalArgumentException if {@code pos} is null or out of bounds
     * @throws IllegalStateException    if the transition is not one of the four legal ones
     */
    public void setCellType(Position pos, CellType type) {
        getCell(pos).setType(type);
    }

    /**
     * Prototype: builds an independent copy of this maze (new {@link Cell} objects, loophole
     * pairs re-linked) so a session may mutate terrain without touching the shared catalogue maze.
     *
     * @return a deep copy that shares no mutable state with this maze
     */
    public Maze deepCopy() {
        Cell[][] copy = new Cell[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Cell original = grid[y][x];
                copy[y][x] = new Cell(original.getType(), original.getPosition());
            }
        }
        // Re-link loophole partners by coordinate, so the copy never points into the original grid.
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Cell partner = grid[y][x].getPairedLoophole();
                if (partner != null) {
                    Position p = partner.getPosition();
                    copy[y][x].setPairedLoophole(copy[p.getY()][p.getX()]);
                }
            }
        }
        List<Position[]> copiedPairs = new ArrayList<>();
        for (Position[] pair : loopholePairs) {
            copiedPairs.add(new Position[] { pair[0], pair[1] });
        }
        return new Maze(id, name, sourceFormat, width, height, copy, entrance, exits, copiedPairs);
    }

    /** @return unique maze identifier */
    public String getId() { return id; }

    /** @return human-readable maze title */
    public String getName() { return name; }

    /** @return origin format label ("JSON" or "LEGACY_TXT") */
    public String getSourceFormat() { return sourceFormat; }

    /** @return column count */
    public int getWidth() { return width; }

    /** @return row count */
    public int getHeight() { return height; }

    /** @return entrance coordinate */
    public Position getEntrance() { return entrance; }

    /** @return unmodifiable list of exit coordinates */
    public List<Position> getExits() { return exits; }

    /** @return unmodifiable list of loophole coordinate pairs */
    public List<Position[]> getLoopholePairs() { return loopholePairs; }
}