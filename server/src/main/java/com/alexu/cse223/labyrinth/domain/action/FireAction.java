package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.events.RiftFiredEvent;
import com.alexu.cse223.labyrinth.domain.events.RiftFiredEvent.Bolt;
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

/**
 * Command FIRE: the Rift Gun. Gems charge it; one shot sends a bolt up, down, left and right at once,
 * and each bolt banishes the first enemy on its line. The hero's facing plays no part.
 */
public final class FireAction implements HeroAction {
    /** Turns a banished enemy stays staggered after it lands. */
    private static final int BANISH_STAGGER_TURNS = 2;

    private final DepthsConfig cfg;

    /**
     * Creates a rift shot.
     *
     * @param cfg balance numbers (range, minimum banish distance)
     */
    public FireAction(DepthsConfig cfg) {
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
     * Spends one charge (even if every bolt misses, so positioning matters) and fires a bolt in each
     * direction, up to {@code riftRange} cells. A bolt stops at walls, cracked walls and rubble, flies
     * over wells and loopholes, and hits the first enemy. All four bolts are traced against the enemy
     * positions at the moment of firing, and only then are the hit enemies banished (up, down, left,
     * right), so an enemy sent to another bolt's line is not hit twice. Emits one {@code RiftFired}.
     *
     * @param s current game state
     * @param c turn context
     * @return empty: firing never moves the hero
     */
    @Override
    public Optional<Position> execute(GameState s, TurnContext c) {
        Hero hero = s.getHero();
        hero.useRift();
        List<Flight> flights = new ArrayList<>();
        for (Direction d : Direction.values()) {
            flights.add(fly(s, d));
        }
        List<Bolt> bolts = new ArrayList<>();
        for (Flight f : flights) {
            bolts.add(resolve(s, c, f));
        }
        c.emit(new RiftFiredEvent(s.getGameId(), hero.getPosition(), bolts));
        return Optional.empty();
    }

    /** Where one bolt went before anything was banished: its cells and the enemy it struck, if any. */
    private record Flight(Direction direction, List<Position> path, Enemy target) { }

    /** Flies one bolt until it leaves the range, meets solid terrain or meets an enemy. Changes nothing. */
    private Flight fly(GameState s, Direction d) {
        Maze maze = s.getMaze();
        List<Position> path = new ArrayList<>();
        Position p = s.getHero().getPosition();
        for (int i = 0; i < cfg.riftRange(); i++) {
            p = p.move(d);
            if (!maze.isInBounds(p) || !maze.getCell(p).isWalkableByHero()) {
                break;
            }
            path.add(p);
            Optional<Enemy> hit = s.enemyAt(p);
            if (hit.isPresent()) {
                return new Flight(d, path, hit.get());
            }
        }
        return new Flight(d, path, null);
    }

    /** Turns a flight into its event record, banishing the enemy it struck. */
    private Bolt resolve(GameState s, TurnContext c, Flight f) {
        Position impact = f.path().isEmpty() ? s.getHero().getPosition() : f.path().get(f.path().size() - 1);
        if (f.target() == null) {
            return Bolt.fizzled(f.direction(), f.path(), impact);
        }
        Position dest = banish(s, c, f.target());
        return Bolt.banished(f.direction(), f.path(), impact, f.target().getId(), dest);
    }

    /**
     * Sends the enemy to a free FLOOR cell at least {@code riftBanishMin} from the hero (any free floor
     * cell if none is that far), picked with the seeded random source, and staggers it. With no free cell
     * at all it stays where it is, still staggered, and no random number is drawn.
     */
    private Position banish(GameState s, TurnContext c, Enemy target) {
        List<Position> pool = banishPool(s);
        Position dest = pool.isEmpty() ? target.getPosition() : pool.get(c.rng().nextInt(pool.size()));
        target.moveTo(dest);
        target.stagger(BANISH_STAGGER_TURNS);
        return dest;
    }

    /** Free floor cells to banish to, in the maze's deterministic order: far ones first choice, any free one as fallback. */
    private List<Position> banishPool(GameState s) {
        Position heroPos = s.getHero().getPosition();
        Set<Position> taken = new HashSet<>();
        s.getEnemies().forEach(e -> taken.add(e.getPosition()));
        taken.add(heroPos);
        s.getActiveGems().forEach(g -> taken.add(g.getPosition()));
        List<Position> free = new ArrayList<>();
        List<Position> far = new ArrayList<>();
        for (Position f : s.getMaze().getFloorPositions()) {
            if (taken.contains(f)) {
                continue;
            }
            free.add(f);
            if (heroPos.manhattanDistance(f) >= cfg.riftBanishMin()) {
                far.add(f);
            }
        }
        return far.isEmpty() ? free : far;
    }
}
