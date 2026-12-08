package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.Gem;

/** Active gem snapshot for API responses. */
public class GemDto {

    private final PositionDto position;

    /**
     * Creates a gem payload.
     *
     * @param position gem position
     */
    public GemDto(PositionDto position) {
        this.position = position;
    }

    /**
     * Maps a domain gem.
     *
     * @param gem domain gem
     * @return gem payload
     */
    public static GemDto fromDomain(Gem gem) {
        return new GemDto(PositionDto.fromDomain(gem.getPosition()));
    }

    /** @return gem position */
    public PositionDto getPosition() { return position; }
}
