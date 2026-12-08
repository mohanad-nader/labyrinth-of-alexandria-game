package com.alexu.cse223.labyrinth.api.dto;

/** Request payload for {@code POST /api/games/{id}/moves}. */
public class MoveRequest {

    private String direction;

    /** Creates an empty request for JSON binding. */
    public MoveRequest() {
    }

    /**
     * Creates a move request.
     *
     * @param direction {@code UP}, {@code DOWN}, {@code LEFT} or {@code RIGHT}
     */
    public MoveRequest(String direction) {
        this.direction = direction;
    }

    /** @return direction name */
    public String getDirection() { return direction; }

    /** @param direction direction name */
    public void setDirection(String direction) { this.direction = direction; }
}
