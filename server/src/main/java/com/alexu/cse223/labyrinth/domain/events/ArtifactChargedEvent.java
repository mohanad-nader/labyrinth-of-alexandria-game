package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: a gem charged the rift gun. */
public class ArtifactChargedEvent extends GameEvent {
    private final int charges;
    private final int max;
    private final Position gemPos;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param charges rift charges now held
     * @param max rift charge capacity
     * @param gemPos gem tile the spark flies from
     */
    public ArtifactChargedEvent(String gameId, int charges, int max, Position gemPos) {
        super(gameId, "ArtifactCharged");
        this.charges = charges;
        this.max = max;
        this.gemPos = gemPos;
    }

    /** @return rift charges now held */
    public int getCharges() { return charges; }

    /** @return rift charge capacity */
    public int getMax() { return max; }

    /** @return gem tile the spark flies from */
    public Position getGemPos() { return gemPos; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("charges", charges);
        m.put("max", max);
        m.put("gemPos", pos(gemPos));
        return m;
    }
}
