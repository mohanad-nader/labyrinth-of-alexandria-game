package com.alexu.cse223.labyrinth.domain.events;

import java.util.LinkedHashMap;
import java.util.Map;

/** v2: a timed effect ended. */
public class EffectExpiredEvent extends GameEvent {
    private final String id;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param id effect id
     */
    public EffectExpiredEvent(String gameId, String id) {
        super(gameId, "EffectExpired");
        this.id = id;
    }

    /** @return effect id */
    public String getId() { return id; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        return m;
    }
}
