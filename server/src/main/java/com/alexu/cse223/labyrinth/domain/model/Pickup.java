package com.alexu.cse223.labyrinth.domain.model;

/**
 * v2: a collectible lying on a FLOOR cell.
 *
 * @param kind     what it grants
 * @param position where it lies
 */
public record Pickup(PickupKind kind, Position position) {

    /** @return what the pickup grants */
    public PickupKind getKind() { return kind; }

    /** @return the cell it lies on */
    public Position getPosition() { return position; }
}
