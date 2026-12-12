package com.alexu.cse223.labyrinth.domain.model;

/**
 * Enumerates every terrain type a labyrinth cell can represent.
 */
public enum CellType {
    WALL,
    FLOOR,
    ENTRANCE,
    EXIT,
    WELL,
    LOOPHOLE,
    /** v2: breakable shortcut wall. Not walkable until broken with a pickaxe charge. */
    CRACKED_WALL,
    /** v2: cave-in debris. Not walkable until cleared by STRIKE (free). */
    RUBBLE
}