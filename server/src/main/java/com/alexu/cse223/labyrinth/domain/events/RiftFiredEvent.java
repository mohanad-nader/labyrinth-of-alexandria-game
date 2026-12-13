package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v2: the rift gun was fired. One shot sends a bolt in each of the four directions, so the event
 * carries one {@link Bolt} per direction (empty paths included) and reports a single shot to the HUD.
 */
public class RiftFiredEvent extends GameEvent {
    private final Position from;
    private final List<Bolt> bolts;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param from   hero cell the bolts left from
     * @param bolts  one bolt per direction, in the order they were resolved
     */
    public RiftFiredEvent(String gameId, Position from, List<Bolt> bolts) {
        super(gameId, "RiftFired");
        this.from = from;
        this.bolts = List.copyOf(bolts);
    }

    /** @return hero cell the bolts left from */
    public Position getFrom() { return from; }

    /** @return one bolt per direction, in the order they were resolved */
    public List<Bolt> getBolts() { return bolts; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        List<Map<String, Object>> boltPayloads = new ArrayList<>();
        for (Bolt b : bolts) {
            boltPayloads.add(b.payload());
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("from", pos(from));
        m.put("bolts", boltPayloads);
        return m;
    }

    /**
     * What one bolt did.
     *
     * @param direction the way the bolt flew
     * @param path      cells the bolt crossed, in flight order; empty when a wall was adjacent
     * @param impact    last cell reached, or the hero's own cell when the path is empty
     * @param enemyId   banished enemy, or null on a miss
     * @param dest      banish destination, or null on a miss
     */
    public record Bolt(Direction direction, List<Position> path, Position impact, String enemyId, Position dest) {

        /** Copies the path so the record cannot change after it is built. */
        public Bolt {
            path = List.copyOf(path);
        }

        /**
         * A bolt that hit nothing.
         *
         * @param direction flight direction
         * @param path      cells crossed
         * @param impact    last cell reached
         * @return a FIZZLE bolt
         */
        public static Bolt fizzled(Direction direction, List<Position> path, Position impact) {
            return new Bolt(direction, path, impact, null, null);
        }

        /**
         * A bolt that banished an enemy.
         *
         * @param direction flight direction
         * @param path      cells crossed, ending on the enemy
         * @param impact    the enemy's cell at the moment of impact
         * @param enemyId   the banished enemy
         * @param dest      where the enemy was sent
         * @return a BANISHED bolt
         */
        public static Bolt banished(Direction direction, List<Position> path, Position impact, String enemyId, Position dest) {
            return new Bolt(direction, path, impact, enemyId, dest);
        }

        /** @return BANISHED if the bolt hit an enemy, otherwise FIZZLE */
        public String result() {
            return enemyId == null ? "FIZZLE" : "BANISHED";
        }

        private Map<String, Object> payload() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("direction", direction.name());
            m.put("path", positions(path));
            m.put("impact", pos(impact));
            m.put("result", result());
            if (enemyId != null) m.put("enemyId", enemyId);
            if (dest != null) m.put("dest", pos(dest));
            return m;
        }
    }
}
