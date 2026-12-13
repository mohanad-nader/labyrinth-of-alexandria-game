package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.Hazard;

/**
 * A pending cave-in on one cell.
 *
 * @param kind      hazard kind, currently always {@code CAVE_IN}
 * @param position  threatened cell
 * @param turnsLeft    turns until it strikes
 * @param warningTurns full warning length, so a client can show how close the strike is
 */
public record HazardDto(String kind, PositionDto position, int turnsLeft, int warningTurns) {

    /**
     * Maps a domain hazard.
     *
     * @param hazard domain hazard
     * @return API hazard
     */
    public static HazardDto fromDomain(Hazard hazard) {
        return new HazardDto("CAVE_IN", PositionDto.fromDomain(hazard.getPosition()),
            hazard.getTurnsLeft(), hazard.getWarningTurns());
    }
}
