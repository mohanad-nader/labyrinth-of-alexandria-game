package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: rubble was cleared and the cell is FLOOR again. */
public class RubbleClearedEvent extends GameEvent {
    private final Position pos;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param pos cleared cell
     */
    public RubbleClearedEvent(String gameId, Position pos) {
        super(gameId, "RubbleCleared");
        this.pos = pos;
    }

    /** @return cleared cell */
    public Position getPos() { return pos; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("pos", pos(pos));
        return m;
    }
}
