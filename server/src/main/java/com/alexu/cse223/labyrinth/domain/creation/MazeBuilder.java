package com.alexu.cse223.labyrinth.domain.creation;

import com.alexu.cse223.labyrinth.domain.model.Cell;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.ArrayList;
import java.util.List;

/**
 * GoF Builder: constructs and validates a {@link Maze} from dimensions, terrain cells,
 * entrance/exit coordinates, and symmetric loophole pairs.
 */
public class MazeBuilder {

    private String id;
    private String name;
    private String sourceFormat = "JSON";
    private int width;
    private int height;
    private Cell[][] grid;
    private Position entrance;
    private final List<Position> exits = new ArrayList<>();
    private final List<Position[]> loopholePairs = new ArrayList<>();

    /**
     * Sets the unique maze identifier.
     *
     * @param id maze ID
     * @return this builder
     */
    public MazeBuilder id(String id) {
        this.id = id;
        return this;
    }

    /**
     * Sets the human-readable maze name.
     *
     * @param name display title
     * @return this builder
     */
    public MazeBuilder name(String name) {
        this.name = name;
        return this;
    }

    /**
     * Sets the origin format label (e.g. {@code "JSON"} or {@code "LEGACY_TXT"}).
     *
     * @param sourceFormat format label
     * @return this builder
     */
    public MazeBuilder sourceFormat(String sourceFormat) {
        this.sourceFormat = sourceFormat;
        return this;
    }

    /**
     * Allocates an empty {@code height x width} grid filled with {@link CellType#FLOOR}.
     *
     * @param width  column count
     * @param height row count
     * @return this builder
     * @throws IllegalArgumentException if dimensions are non-positive
     */
    public MazeBuilder dimensions(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Dimensions must be positive: " + width + "x" + height);
        }
        this.width = width;
        this.height = height;
        this.grid = new Cell[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                this.grid[y][x] = new Cell(CellType.FLOOR, new Position(x, y));
            }
        }
        return this;
    }

    /**
     * Sets one cell's terrain type on an allocated grid.
     *
     * @param x    column index
     * @param y    row index
     * @param type terrain type
     * @return this builder
     * @throws IllegalStateException    if dimensions/grid were not initialized yet
     * @throws IllegalArgumentException if coordinates are out of bounds or {@code type} is null
     */
    public MazeBuilder cell(int x, int y, CellType type) {
        if (grid == null) {
            throw new IllegalStateException("Call dimensions() or grid() before setting cells");
        }
        if (x < 0 || x >= width || y < 0 || y >= height) {
            throw new IllegalArgumentException("Cell coordinate out of bounds: (" + x + "," + y + ")");
        }
        if (type == null) {
            throw new IllegalArgumentException("CellType must not be null");
        }
        Position pos = new Position(x, y);
        grid[y][x] = new Cell(type, pos);
        return this;
    }

    /**
     * Populates the grid from a 2D array of {@link CellType}s indexed {@code [y][x]}.
     *
     * @param types non-empty rectangular terrain matrix
     * @return this builder
     * @throws IllegalArgumentException if {@code types} is null, empty, or ragged
     */
    public MazeBuilder grid(CellType[][] types) {
        if (types == null || types.length == 0 || types[0] == null || types[0].length == 0) {
            throw new IllegalArgumentException("Terrain grid must be non-empty");
        }
        this.height = types.length;
        this.width = types[0].length;
        this.grid = new Cell[height][width];
        for (int y = 0; y < height; y++) {
            if (types[y] == null || types[y].length != width) {
                throw new IllegalArgumentException("Row " + y + " length does not match width " + width);
            }
            for (int x = 0; x < width; x++) {
                this.grid[y][x] = new Cell(types[y][x], new Position(x, y));
            }
        }
        return this;
    }

    /**
     * Sets an explicit entrance coordinate (discovered automatically from the grid if omitted).
     *
     * @param entrance entrance coordinate
     * @return this builder
     */
    public MazeBuilder entrance(Position entrance) {
        this.entrance = entrance;
        return this;
    }

    /**
     * Registers an explicit exit coordinate (discovered automatically from the grid if omitted).
     *
     * @param exit exit coordinate
     * @return this builder
     */
    public MazeBuilder addExit(Position exit) {
        if (exit != null) {
            this.exits.add(exit);
        }
        return this;
    }

    /**
     * Registers a symmetric loophole pair to be linked during {@link #build()}.
     *
     * @param a first loophole coordinate
     * @param b second loophole coordinate
     * @return this builder
     * @throws IllegalArgumentException if either coordinate is null
     */
    public MazeBuilder addLoopholePair(Position a, Position b) {
        if (a == null || b == null) {
            throw new IllegalArgumentException("Loophole coordinates must not be null");
        }
        this.loopholePairs.add(new Position[] { a, b });
        return this;
    }

    /**
     * Assembles the {@link Maze}, links loophole pairs, auto-discovers entrance and exits when
     * omitted, and enforces all structural invariants via {@link Maze#validate()}.
     *
     * @return validated {@link Maze}
     * @throws IllegalStateException if the maze violates any structural rule
     */
    public Maze build() {
        if (id == null || id.isBlank()) {
            throw new IllegalStateException("Maze id is required");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalStateException("Maze name is required");
        }
        if (grid == null) {
            throw new IllegalStateException("Maze grid is required");
        }

        Position resolvedEntrance = entrance;
        List<Position> resolvedExits = new ArrayList<>(exits);
        boolean discoverExits = resolvedExits.isEmpty();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Cell cell = grid[y][x];
                if (cell.getType() == CellType.ENTRANCE && resolvedEntrance == null) {
                    resolvedEntrance = cell.getPosition();
                } else if (discoverExits && cell.getType() == CellType.EXIT) {
                    resolvedExits.add(cell.getPosition());
                }
            }
        }

        for (Position[] pair : loopholePairs) {
            Position a = pair[0];
            Position b = pair[1];
            if (!inBounds(a) || !inBounds(b)) {
                throw new IllegalStateException("Loophole pair out of bounds: " + a + " <-> " + b);
            }
            Cell cellA = grid[a.getY()][a.getX()];
            Cell cellB = grid[b.getY()][b.getX()];
            try {
                cellA.setPairedLoophole(cellB);
                cellB.setPairedLoophole(cellA);
            } catch (IllegalArgumentException | IllegalStateException ex) {
                throw new IllegalStateException("Invalid loophole pair " + a + " <-> " + b + ": " + ex.getMessage(), ex);
            }
        }

        Maze maze = new Maze(id, name, sourceFormat, width, height, grid, resolvedEntrance, resolvedExits, loopholePairs);
        maze.validate();
        return maze;
    }

    private boolean inBounds(Position p) {
        return p.getX() >= 0 && p.getX() < width && p.getY() >= 0 && p.getY() < height;
    }
}
