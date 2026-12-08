package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: a braced hero parried an enemy and knocked it back. */
public class ParriedEvent extends GameEvent {
    private final String enemyId;
    private final Position from;
    private final Position to;
    private final int turns;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param enemyId parried enemy
     * @param from enemy cell before knockback
     * @param to enemy cell after knockback
     * @param turns stagger turns applied
     */
    public ParriedEvent(String gameId, String enemyId, Position from, Position to, int turns) {
        super(gameId, "Parried");
        this.enemyId = enemyId;
        this.from = from;
        this.to = to;
        this.turns = turns;
    }

    /** @return parried enemy */
    public String getEnemyId() { return enemyId; }

    /** @return enemy cell before knockback */
    public Position getFrom() { return from; }

    /** @return enemy cell after knockback */
    public Position getTo() { return to; }

    /** @return stagger turns applied */
    public int getTurns() { return turns; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enemyId", enemyId);
        m.put("from", pos(from));
        m.put("to", pos(to));
        m.put("turns", turns);
        return m;
    }
}
