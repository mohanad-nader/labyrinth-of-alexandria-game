package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: an enemy was slain and will respawn later. */
public class EnemySlainEvent extends GameEvent {
    private final String enemyId;
    private final Position pos;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param enemyId slain enemy
     * @param pos cell where it died
     */
    public EnemySlainEvent(String gameId, String enemyId, Position pos) {
        super(gameId, "EnemySlain");
        this.enemyId = enemyId;
        this.pos = pos;
    }

    /** @return slain enemy */
    public String getEnemyId() { return enemyId; }

    /** @return cell where it died */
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
