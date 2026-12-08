package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: a slain enemy returned to its spawn cell. */
public class EnemyRespawnedEvent extends GameEvent {
    private final String enemyId;
    private final Position pos;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param enemyId respawned enemy
     * @param pos spawn cell
     */
    public EnemyRespawnedEvent(String gameId, String enemyId, Position pos) {
        super(gameId, "EnemyRespawned");
        this.enemyId = enemyId;
        this.pos = pos;
    }

    /** @return respawned enemy */
    public String getEnemyId() { return enemyId; }

    /** @return spawn cell */
    public Position getPos() { return pos; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enemyId", enemyId);
        m.put("pos", pos(pos));
        return m;
    }
}
