package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.Obstacle;

/** Temporary obstacle on the board (Ziad's special ability). */
public class ObstacleDto {
    private final PositionDto position;
    private final int turnsLeft;

    public ObstacleDto(PositionDto position, int turnsLeft) {
        this.position = position;
        this.turnsLeft = turnsLeft;
    }

    public static ObstacleDto fromDomain(Obstacle o) {
        return new ObstacleDto(PositionDto.fromDomain(o.getPosition()), o.getTurnsLeft());
    }

    public PositionDto getPosition() { return position; }

    public int getTurnsLeft() { return turnsLeft; }
}
