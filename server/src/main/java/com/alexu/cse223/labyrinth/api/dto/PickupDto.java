package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.Pickup;

/**
 * An item lying on the board.
 *
 * @param kind     {@code PICKAXE} or {@code ANKH}
 * @param position where it lies
 */
public record PickupDto(String kind, PositionDto position) {

    /**
     * Maps a domain pickup.
     *
     * @param pickup domain pickup
     * @return API pickup
     */
    public static PickupDto fromDomain(Pickup pickup) {
        return new PickupDto(pickup.kind().name(), PositionDto.fromDomain(pickup.position()));
    }
}
