package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: the hero collected a pickup. */
public class PickupCollectedEvent extends GameEvent {
    private final String kind;
    private final Position pos;
    private final int pickaxeCharges;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param kind pickup kind name, PICKAXE or ANKH
     * @param pos cell
     * @param pickaxeCharges pickaxe charges after pick-up
     */
    public PickupCollectedEvent(String gameId, String kind, Position pos, int pickaxeCharges) {
        super(gameId, "PickupCollected");
        this.kind = kind;
        this.pos = pos;
        this.pickaxeCharges = pickaxeCharges;
    }

    /** @return pickup kind name, PICKAXE or ANKH */
    public String getKind() { return kind; }

    /** @return cell */
    public Position getPos() { return pos; }

    /** @return pickaxe charges after pick-up */
    public int getPickaxeCharges() { return pickaxeCharges; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kind", kind);
        m.put("pos", pos(pos));
        m.put("pickaxeCharges", pickaxeCharges);
        return m;
    }
}
