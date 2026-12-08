package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.events.RiftFiredEvent;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Command FIRE: the Rift Gun. Gems charge it; the bolt banishes the first enemy along the hero's facing. */
public final class FireAction implements HeroAction {
    private final DepthsConfig cfg;

    /**
     * Creates a rift shot along the hero's facing.
     *
     * @param spec the player's request (its direction is ignored)
     * @param cfg  balance numbers (range, minimum banish distance)
     */
    public FireAction(ActionSpec spec, DepthsConfig cfg) {
        this.cfg = cfg;
    }

    /** @return "FIRE" */
    @Override
    public String type() {
        return "FIRE";
    }

    /**
     * Rejects a shot when the Rift Gun has no charge.
     *
     * @param s current game state
     * @throws IllegalArgumentException if the gun is empty
     */
    @Override
    public void validate(GameState s) {
        if (s.getHero().getRiftCharges() == 0) {
            throw new IllegalArgumentException("Rift Gun is empty: collect a gem");
        }
    }

    /**
     * Spends one charge (even on a miss, so aiming matters) and fires up to {@code riftRange} cells.
     * The bolt stops at walls, cracked walls and rubble, flies over wells and loopholes, and hits the
     * first enemy. A hit enemy is banished to a free FLOOR cell at least {@code riftBanishMin} away,
     * chosen with the seeded random source, and staggered for 2 turns. Emits {@code RiftFired}.
     *
     * @param s current game state
     * @param c turn context
     * @return empty: firing never moves the hero
     */
    @Override
    public Optional<Position> execute(GameState s, TurnContext c) {
        Hero h = s.getHero();
        Direction d = h.getFacing();
        Maze m = s.getMaze();
        h.useRift();
        List<Position> path = new ArrayList<>();
        Position p = h.getPosition();
        Enemy target = null;
        for (int i = 0; i < cfg.riftRange(); i++) {
            p = p.move(d);
            if (!m.isInBounds(p) || !m.getCell(p).isWalkableByHero()) {
                break;
            }
            path.add(p);
            Optional<Enemy> e = s.enemyAt(p);
            if (e.isPresent()) {
                target = e.get();
                break;
            }
        }
        Position impact = path.isEmpty() ? h.getPosition() : path.get(path.size() - 1);
        if (target == null) {
            c.emit(new RiftFiredEvent(s.getGameId(), h.getPosition(), path, impact, "FIZZLE", null, null));
            return Optional.empty();
        }

        Set<Position> taken = new HashSet<>();
        s.getEnemies().forEach(e -> taken.add(e.getPosition()));
        taken.add(h.getPosition());
        s.getActiveGems().forEach(g -> taken.add(g.getPosition()));
        List<Position> pool = new ArrayList<>();
        for (Position f : m.getFloorPositions()) {                 // deterministic order, then one seeded pick
            if (!taken.contains(f) && h.getPosition().manhattanDistance(f) >= cfg.riftBanishMin()) {
                pool.add(f);
            }
        }
        if (pool.isEmpty()) {
            for (Position f : m.getFloorPositions()) {
                if (!taken.contains(f)) {
                    pool.add(f);
                }
            }
        }
        Position dest = pool.isEmpty() ? target.getPosition() : pool.get(c.rng().nextInt(pool.size()));
        target.moveTo(dest);
        target.stagger(2);
        c.emit(new RiftFiredEvent(s.getGameId(), h.getPosition(), path, impact, "BANISHED", target.getId(), dest));
        return Optional.empty();
    }
}
