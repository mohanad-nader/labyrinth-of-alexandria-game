package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: the hero struck the adjacent cell. */
public class StruckEvent extends GameEvent {
    private final Position from;
    private final Position target;
    private final String result;
    private final String enemyId;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param from hero cell
     * @param target struck cell
     * @param result ENEMY, WALL, RUBBLE or WHIFF
     * @param enemyId enemy hit, or null
     */
    public StruckEvent(String gameId, Position from, Position target, String result, String enemyId) {
        super(gameId, "Struck");
        this.from = from;
        this.target = target;
        this.result = result;
        this.enemyId = enemyId;
    }

    /** @return hero cell */
    public Position getFrom() { return from; }

    /** @return struck cell */
    public Position getTarget() { return target; }

    /** @return ENEMY, WALL, RUBBLE or WHIFF */
    public String getResult() { return result; }

    /** @return enemy hit, or null */
    public String getEnemyId() { return enemyId; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("from", pos(from));
        m.put("target", pos(target));
        m.put("result", result);
        if (enemyId != null) m.put("enemyId", enemyId);
        return m;
    }
}
