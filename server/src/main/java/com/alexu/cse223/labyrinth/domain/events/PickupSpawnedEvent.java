package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: a pickup appeared on the board. */
public class PickupSpawnedEvent extends GameEvent {
    private final String kind;
    private final Position pos;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param kind pickup kind name, PICKAXE or ANKH
     * @param pos cell
     */
    public PickupSpawnedEvent(String gameId, String kind, Position pos) {
        super(gameId, "PickupSpawned");
        this.kind = kind;
        this.pos = pos;
    }

    /** @return pickup kind name, PICKAXE or ANKH */
    public String getKind() { return kind; }

    /** @return cell */
    public Position getPos() { return pos; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", kind);
        m.put("pos", pos(pos));
        return m;
    }
}
