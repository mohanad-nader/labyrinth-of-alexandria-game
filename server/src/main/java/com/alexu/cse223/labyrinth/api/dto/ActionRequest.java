package com.alexu.cse223.labyrinth.api.dto;

/** Request payload for {@code POST /api/games/{id}/actions}. */
public class ActionRequest {

    private String type;
    private String direction;

    /** Creates an empty request for JSON binding. */
    public ActionRequest() {
    }

    /**
     * Creates an action request.
     *
     * @param type      action name, e.g. {@code DASH}
     * @param direction direction for MOVE and DASH, otherwise {@code null}
     */
    public ActionRequest(String type, String direction) {
        this.type = type;
        this.direction = direction;
    }

    /** @return action name */
    public String getType() { return type; }

    /** @param type action name */
    public void setType(String type) { this.type = type; }

    /** @return direction name, may be {@code null} */
    public String getDirection() { return direction; }

    /** @param direction direction name */
    public void setDirection(String direction) { this.direction = direction; }
}
