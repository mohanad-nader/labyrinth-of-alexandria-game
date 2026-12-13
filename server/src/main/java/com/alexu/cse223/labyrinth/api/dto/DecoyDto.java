package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.Decoy;

/** Active decoy on the board (Adham's special ability). */
public class DecoyDto {
    private final PositionDto position;
    private final int turnsLeft;

    public DecoyDto(PositionDto position, int turnsLeft) {
        this.position = position;
        this.turnsLeft = turnsLeft;
    }

    public static DecoyDto fromDomain(Decoy d) {
        return new DecoyDto(PositionDto.fromDomain(d.getPosition()), d.getTurnsLeft());
    }

    public PositionDto getPosition() { return position; }

    public int getTurnsLeft() { return turnsLeft; }
}
