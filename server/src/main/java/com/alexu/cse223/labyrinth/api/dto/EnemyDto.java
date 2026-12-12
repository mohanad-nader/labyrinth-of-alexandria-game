package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.Enemy;

/** Enemy snapshot for API responses. */
public class EnemyDto {

    private final String id;
    private final PositionDto position;
    private final int staggered;

    /**
     * Creates an enemy payload.
     *
     * @param id        enemy ID
     * @param position  enemy position
     * @param staggered turns the enemy will still skip
     */
    public EnemyDto(String id, PositionDto position, int staggered) {
        this.id = id;
        this.position = position;
        this.staggered = staggered;
    }

    /**
     * Maps a domain enemy.
     *
     * @param enemy domain enemy
     * @return enemy payload
     */
    public static EnemyDto fromDomain(Enemy enemy) {
        return new EnemyDto(enemy.getId(), PositionDto.fromDomain(enemy.getPosition()),
            enemy.getStaggered());
    }

    /** @return enemy ID */
    public String getId() { return id; }

    /** @return enemy position */
    public PositionDto getPosition() { return position; }

    /** @return turns the enemy will still skip */
    public int getStaggered() { return staggered; }
}
