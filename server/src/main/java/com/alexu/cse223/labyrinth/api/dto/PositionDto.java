package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.Position;

/** API coordinate. */
public class PositionDto {

    private final int x;
    private final int y;

    /**
     * Creates a coordinate.
     *
     * @param x column
     * @param y row
     */
    public PositionDto(int x, int y) {
        this.x = x;
        this.y = y;
    }

    /**
     * Maps a domain position.
     *
     * @param position domain coordinate
     * @return API coordinate
     */
    public static PositionDto fromDomain(Position position) {
        return new PositionDto(position.getX(), position.getY());
    }

    /** @return column */
    public int getX() { return x; }

    /** @return row */
    public int getY() { return y; }
}
