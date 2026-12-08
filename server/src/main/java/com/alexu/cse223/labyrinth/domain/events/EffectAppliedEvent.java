package com.alexu.cse223.labyrinth.domain.events;

import java.util.LinkedHashMap;
import java.util.Map;

/** v2: a timed effect started on the hero. */
public class EffectAppliedEvent extends GameEvent {
    private final String id;
    private final int turns;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param id effect id
     * @param turns duration in turns
     */
    public EffectAppliedEvent(String gameId, String id, int turns) {
        super(gameId, "EffectApplied");
        this.id = id;
        this.turns = turns;
    }

    /** @return effect id */
    public String getId() { return id; }

    /** @return duration in turns */
    public int getTurns() { return turns; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("turns", turns);
        return m;
    }
}
