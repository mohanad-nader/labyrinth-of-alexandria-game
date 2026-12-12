package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** v2: marked cells collapsed. */
public class CaveInStruckEvent extends GameEvent {
    private final List<Position> cells;
    private final List<Position> rubble;
    private final boolean crushedHero;
    private final boolean dust;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param cells collapsed cells
     * @param rubble cells that became RUBBLE
     * @param crushedHero whether the hero stood on a collapsing cell
     * @param dust whether dust reached the hero
     */
    public CaveInStruckEvent(String gameId, List<Position> cells, List<Position> rubble, boolean crushedHero, boolean dust) {
        super(gameId, "CaveInStruck");
        this.cells = List.copyOf(cells);
        this.rubble = List.copyOf(rubble);
        this.crushedHero = crushedHero;
        this.dust = dust;
    }

    /** @return collapsed cells */
    public List<Position> getCells() { return cells; }

    /** @return cells that became RUBBLE */
    public List<Position> getRubble() { return rubble; }

    /** @return whether the hero stood on a collapsing cell */
    public boolean isCrushedHero() { return crushedHero; }

    /** @return whether dust reached the hero */
    public boolean isDust() { return dust; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cells", positions(cells));
        m.put("rubble", positions(rubble));
        m.put("crushedHero", crushedHero);
        m.put("dust", dust);
        return m;
    }
}
