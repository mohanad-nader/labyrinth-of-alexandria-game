package com.alexu.cse223.labyrinth.domain.model;

/**
 * Represents a single tile inside the labyrinth grid.
 * Loophole tiles store a reference to their paired destination loophole cell.
 */
public class Cell {
    private CellType type;                 // v2: mutable only through setType (pickaxe / cave-in)
    private final Position position;
    private Cell pairedLoophole;

    /**
     * Constructs a cell of the given terrain type at a fixed position.
     *
     * @param type     non-null terrain type
     * @param position non-null grid coordinate
     * @throws IllegalArgumentException if type or position is null
     */
    public Cell(CellType type, Position position) {
        if (type == null || position == null) {
            throw new IllegalArgumentException("Cell type and position must not be null");
        }
        this.type = type;
        this.position = position;
    }

    /**
     * Indicates whether the hero may step into this cell.
     * The hero can enter every cell except {@link CellType#WALL}
     * (and the v2 solid types CRACKED_WALL and RUBBLE).
     *
     * @return true if walkable by the hero, false if the cell is solid
     */
    public boolean isWalkableByHero() {
        return type != CellType.WALL && type != CellType.CRACKED_WALL && type != CellType.RUBBLE;
    }

    /**
     * v2: the only legal terrain transitions in the game.
     * WALL to CRACKED_WALL (placement), CRACKED_WALL to FLOOR (pickaxe),
     * FLOOR to RUBBLE (cave-in), RUBBLE to FLOOR (strike).
     *
     * @param next the new terrain type
     * @throws IllegalStateException if the transition is not one of the four above
     */
    public void setType(CellType next) {
        boolean ok = (type == CellType.WALL && next == CellType.CRACKED_WALL)
                || (type == CellType.CRACKED_WALL && next == CellType.FLOOR)
                || (type == CellType.FLOOR && next == CellType.RUBBLE)
                || (type == CellType.RUBBLE && next == CellType.FLOOR);
        if (!ok) {
            throw new IllegalStateException("Illegal terrain change " + type + " -> " + next + " at " + position);
        }
        this.type = next;
    }

    /**
     * Breaks a solid or cracked wall into FLOOR (used by Omar's special ability).
     *
     * @throws IllegalStateException if this cell is not WALL or CRACKED_WALL
     */
    public void breakToFloor() {
        if (type != CellType.WALL && type != CellType.CRACKED_WALL) {
            throw new IllegalStateException("Cannot break " + type + " at " + position);
        }
        this.type = CellType.FLOOR;
    }

    /**
     * Resets cell terrain directly for tutorial wave transitions.
     *
     * @param next new terrain type, non-null
     */
    public void resetType(CellType next) {
        if (next == null) {
            throw new IllegalArgumentException("CellType must not be null");
        }
        this.type = next;
    }

    /**
     * Indicates whether an enemy guardian may move into this cell.
     * Spec constraint: enemies never enter WALL, WELL, or LOOPHOLE cells.
     *
     * @return true only for FLOOR, ENTRANCE, or EXIT
     */
    public boolean isWalkableByEnemy() {
        return type == CellType.FLOOR
                || type == CellType.ENTRANCE
                || type == CellType.EXIT;
    }

    /**
     * Returns the terrain type of this cell.
     *
     * @return non-null {@link CellType}
     */
    public CellType getType() {
        return type;
    }

    /**
     * Returns the coordinate of this cell.
     *
     * @return immutable {@link Position}
     */
    public Position getPosition() {
        return position;
    }

    /**
     * Links this loophole cell to its teleport partner.
     *
     * @param pair destination loophole cell, must be of type LOOPHOLE and distinct from this cell
     * @throws IllegalStateException    if this cell is not a LOOPHOLE
     * @throws IllegalArgumentException if pair is null, not a LOOPHOLE, or points to itself
     */
    public void setPairedLoophole(Cell pair) {
        if (this.type != CellType.LOOPHOLE) {
            throw new IllegalStateException("Only LOOPHOLE cells can have a paired loophole");
        }
        if (pair == null || pair.getType() != CellType.LOOPHOLE || pair == this) {
            throw new IllegalArgumentException("Paired cell must be a distinct LOOPHOLE cell");
        }
        this.pairedLoophole = pair;
    }

    /**
     * Returns the partner cell this loophole teleports the hero to, or null if not a loophole.
     *
     * @return paired {@link Cell} or null
     */
    public Cell getPairedLoophole() {
        return pairedLoophole;
    }
}