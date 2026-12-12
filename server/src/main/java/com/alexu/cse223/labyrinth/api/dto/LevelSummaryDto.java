package com.alexu.cse223.labyrinth.api.dto;

/** Summary metadata returned by {@code GET /api/levels}. */
public class LevelSummaryDto {

    private final String id;
    private final String displayName;
    private final String description;
    private final int enemyCount;

    /**
     * Creates a level summary.
     *
     * @param id          level ID
     * @param displayName menu label
     * @param description short behaviour summary
     * @param enemyCount  number of enemies
     */
    public LevelSummaryDto(String id, String displayName, String description, int enemyCount) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.enemyCount = enemyCount;
    }

    /** @return level ID */
    public String getId() { return id; }

    /** @return menu label */
    public String getDisplayName() { return displayName; }

    /** @return short behaviour summary */
    public String getDescription() { return description; }

    /** @return number of enemies */
    public int getEnemyCount() { return enemyCount; }
}
