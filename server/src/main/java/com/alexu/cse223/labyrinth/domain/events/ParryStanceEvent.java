package com.alexu.cse223.labyrinth.domain.events;

import java.util.LinkedHashMap;
import java.util.Map;

/** v2: the hero raised the lamp to parry. */
public class ParryStanceEvent extends GameEvent {
    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     */
    public ParryStanceEvent(String gameId) {
        super(gameId, "ParryStance");
    }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        return m;
    }
}
