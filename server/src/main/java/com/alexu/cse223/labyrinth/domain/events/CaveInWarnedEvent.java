package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** v2: cells are about to collapse. */
public class CaveInWarnedEvent extends GameEvent {
    private final List<Position> cells;
    private final int turnsLeft;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param cells cells marked to collapse
     * @param turnsLeft turns until the collapse
     */
    public CaveInWarnedEvent(String gameId, List<Position> cells, int turnsLeft) {
        super(gameId, "CaveInWarned");
        this.cells = List.copyOf(cells);
        this.turnsLeft = turnsLeft;
    }

    /** @return cells marked to collapse */
    public List<Position> getCells() { return cells; }

    /** @return turns until the collapse */
    public int getTurnsLeft() { return turnsLeft; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cells", positions(cells));
        m.put("turnsLeft", turnsLeft);
        return m;
    }
}
