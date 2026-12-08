package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** v2: the rift gun was fired. */
public class RiftFiredEvent extends GameEvent {
    private final Position from;
    private final List<Position> path;
    private final Position impact;
    private final String result;
    private final String enemyId;
    private final Position dest;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param from hero cell
     * @param path cells the bolt crossed
     * @param impact last cell reached
     * @param result BANISHED or FIZZLE
     * @param enemyId banished enemy, or null
     * @param dest banish destination, or null
     */
    public RiftFiredEvent(String gameId, Position from, List<Position> path, Position impact, String result, String enemyId, Position dest) {
        super(gameId, "RiftFired");
        this.from = from;
        this.path = List.copyOf(path);
        this.impact = impact;
        this.result = result;
        this.enemyId = enemyId;
        this.dest = dest;
    }

    /** @return hero cell */
    public Position getFrom() { return from; }

    /** @return cells the bolt crossed */
    public List<Position> getPath() { return path; }

    /** @return last cell reached */
    public Position getImpact() { return impact; }

    /** @return BANISHED or FIZZLE */
    public String getResult() { return result; }

    /** @return banished enemy, or null */
    public String getEnemyId() { return enemyId; }

    /** @return banish destination, or null */
    public Position getDest() { return dest; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("from", pos(from));
        m.put("path", positions(path));
        m.put("impact", pos(impact));
        m.put("result", result);
        if (enemyId != null) m.put("enemyId", enemyId);
        if (dest != null) m.put("dest", pos(dest));
        return m;
    }
}
