package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: a cracked wall was broken with a pickaxe charge. */
public class WallBrokenEvent extends GameEvent {
    private final Position pos;
    private final int chargesLeft;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param pos cell that became FLOOR
     * @param chargesLeft pickaxe charges remaining
     */
    public WallBrokenEvent(String gameId, Position pos, int chargesLeft) {
        super(gameId, "WallBroken");
        this.pos = pos;
        this.chargesLeft = chargesLeft;
    }

    /** @return cell that became FLOOR */
    public Position getPos() { return pos; }

    /** @return pickaxe charges remaining */
    public int getChargesLeft() { return chargesLeft; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("pos", pos(pos));
        m.put("chargesLeft", chargesLeft);
        return m;
    }
}
