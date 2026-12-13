package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.Map;

/** v2: a braced hero parried an enemy: it is stunned on the cell it came from, and the hero turns to face it. */
public class ParriedEvent extends GameEvent {
    private final String enemyId;
    private final Position pos;
    private final Direction facing;
    private final int turns;

    /**
     * Creates the event.
     *
     * @param gameId  session this event belongs to
     * @param enemyId parried enemy
     * @param pos     cell where the parry happened (the hero's cell)
     * @param facing  direction the hero faces after the parry
     * @param turns   stun turns applied
     */
    public ParriedEvent(String gameId, String enemyId, Position pos, Direction facing, int turns) {
        super(gameId, "Parried");
        this.enemyId = enemyId;
        this.pos = pos;
        this.facing = facing;
        this.turns = turns;
    }

    /** @return parried enemy */
    public String getEnemyId() { return enemyId; }

    /** @return cell where the parry happened (the hero's cell) */
    public Position getPos() { return pos; }

    /** @return direction the hero faces after the parry */
    public Direction getFacing() { return facing; }

    /** @return stun turns applied */
    public int getTurns() { return turns; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enemyId", enemyId);
        m.put("pos", pos(pos));
        m.put("facing", facing.name());
        m.put("turns", turns);
        return m;
    }
}
