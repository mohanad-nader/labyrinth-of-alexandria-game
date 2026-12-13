package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.model.Shove;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: the hero struck the adjacent cell. */
public class StruckEvent extends GameEvent {
    private final Position from;
    private final Position target;
    private final String result;
    private final String enemyId;
    private final List<Shove> pushed;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param from hero cell
     * @param target struck cell
     * @param result ENEMY, WALL, RUBBLE or WHIFF
     * @param enemyId enemy hit, or null
     * @param pushed every enemy the hit knocked to another cell, furthest from the hero first; empty if none moved
     */
    public StruckEvent(String gameId, Position from, Position target, String result, String enemyId, List<Shove> pushed) {
        super(gameId, "Struck");
        this.from = from;
        this.target = target;
        this.result = result;
        this.enemyId = enemyId;
        this.pushed = List.copyOf(pushed);
    }

    /** @return hero cell */
    public Position getFrom() { return from; }

    /** @return struck cell */
    public Position getTarget() { return target; }

    /** @return ENEMY, WALL, RUBBLE or WHIFF */
    public String getResult() { return result; }

    /** @return enemy hit, or null */
    public String getEnemyId() { return enemyId; }

    /** @return every enemy the hit knocked to another cell, furthest from the hero first */
    public List<Shove> getPushed() { return pushed; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("from", pos(from));
        m.put("target", pos(target));
        m.put("result", result);
        if (enemyId != null) m.put("enemyId", enemyId);
        if (!pushed.isEmpty()) m.put("pushed", pushed.stream().map(Shove::toMap).toList());
        return m;
    }
}
