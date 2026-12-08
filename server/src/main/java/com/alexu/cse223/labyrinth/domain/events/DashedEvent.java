package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** v2: the hero dashed two cells in one action. DASH emits no HeroMoved, so the client reads the target from here. */
public class DashedEvent extends GameEvent {
    private final Position from;
    private final Position to;
    private final Position over;
    private final List<String> slain;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param from start cell
     * @param to landing cell
     * @param over cell jumped over
     * @param slain ids of enemies slain on the jumped cell
     */
    public DashedEvent(String gameId, Position from, Position to, Position over, List<String> slain) {
        super(gameId, "Dashed");
        this.from = from;
        this.to = to;
        this.over = over;
        this.slain = List.copyOf(slain);
    }

    /** @return start cell */
    public Position getFrom() { return from; }

    /** @return landing cell */
    public Position getTo() { return to; }

    /** @return cell jumped over */
    public Position getOver() { return over; }

    /** @return ids of enemies slain on the jumped cell */
    public List<String> getSlain() { return slain; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("from", pos(from));
        m.put("to", pos(to));
        m.put("over", pos(over));
        m.put("slain", slain);
        return m;
    }
}
