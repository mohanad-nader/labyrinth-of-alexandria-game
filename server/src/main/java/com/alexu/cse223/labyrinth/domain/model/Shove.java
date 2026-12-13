package com.alexu.cse223.labyrinth.domain.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One enemy displaced by a knockback.
 *
 * @param enemyId the enemy that moved
 * @param from    the cell it left
 * @param to      the cell it landed on
 */
public record Shove(String enemyId, Position from, Position to) {

    /** @return the JSON-friendly form used in event payloads: enemyId, from, to */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enemyId", enemyId);
        m.put("from", from.toMap());
        m.put("to", to.toMap());
        return m;
    }
}
