package com.alexu.cse223.labyrinth.domain.events;

import java.util.LinkedHashMap;
import java.util.Map;

/** v2: the hero spent soul to heal. HeroStatus carries no lives, so the new value is here. */
public class FocusedEvent extends GameEvent {
    private final int lives;
    private final int soul;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param lives lives after healing
     * @param soul soul remaining
     */
    public FocusedEvent(String gameId, int lives, int soul) {
        super(gameId, "Focused");
        this.lives = lives;
        this.soul = soul;
    }

    /** @return lives after healing */
    public int getLives() { return lives; }

    /** @return soul remaining */
    public int getSoul() { return soul; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("lives", lives);
        m.put("soul", soul);
        return m;
    }
}
