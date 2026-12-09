package com.alexu.cse223.labyrinth;

import com.alexu.cse223.labyrinth.domain.action.ActionRegistry;
import com.alexu.cse223.labyrinth.domain.creation.EntityFactory;
import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.engine.SeededRandomSource;
import com.alexu.cse223.labyrinth.domain.events.GameEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEventListener;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.DepthsContactResolver;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;
import com.alexu.cse223.labyrinth.domain.strategy.EnemyMovementStrategy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Test-only doubles. Member B owns the real {@link EntityFactory} and {@link EnemyMovementStrategy}; these
 * doubles SUBCLASS or IMPLEMENT them under new names, and never redefine B's fully-qualified class names, so
 * they cannot shadow B's real classes on the test classpath.
 */
public final class TestDoubles {

    /** Balance numbers used by every DEPTHS test. */
    public static final DepthsConfig CFG = DepthsConfig.defaults();

    private TestDoubles() {
    }

    /**
     * @param x column
     * @param y row
     * @return a position
     */
    public static Position p(int x, int y) {
        return new Position(x, y);
    }

    // ------------------------------------------------------------------ EntityFactory double

    /** Minimal {@link EntityFactory}: builds plain enemies and gems, and remembers every gem it was asked for. */
    public static final class StubEntityFactory extends EntityFactory {
        /** Positions of every gem created, in order. */
        public final List<Position> gemsCreated = new ArrayList<>();

        @Override
        public Enemy createEnemy(String id, Position position, EnemyMovementStrategy strategy) {
            return new Enemy(id, position, strategy);
        }

        @Override
        public Gem createGem(Position position) {
            gemsCreated.add(position);
            return new Gem(position);
        }
    }

    // ------------------------------------------------------------------ EnemyMovementStrategy doubles

    /** @return a strategy that never moves */
    public static EnemyMovementStrategy still() {
        return (cur, maze, hero, others, rng) -> cur;
    }

    /** @return a strategy that always lands on the hero's cell (a test shortcut, not a real chase) */
    public static EnemyMovementStrategy chase() {
        return (cur, maze, hero, others, rng) -> hero;
    }

    /**
     * @param target the cell to go to
     * @return a strategy that always returns {@code target}
     */
    public static EnemyMovementStrategy goTo(Position target) {
        return (cur, maze, hero, others, rng) -> target;
    }

    /**
     * @param steps the cells to return on successive calls
     * @return a strategy that walks the script, then stays where it is
     */
    public static EnemyMovementStrategy script(Position... steps) {
        final int[] next = {0};
        return (cur, maze, hero, others, rng) -> next[0] < steps.length ? steps[next[0]++] : cur;
    }

    /** @return a strategy that picks uniformly among free enemy-walkable neighbours using the injected RNG */
    public static EnemyMovementStrategy randomWalk() {
        return (cur, maze, hero, others, rng) -> {
            List<Position> n = maze.getWalkableNeighboursForEnemy(cur);
            n.removeAll(others);
            return n.isEmpty() ? cur : n.get(rng.nextInt(n.size()));
        };
    }

    /** Strategy that records exactly what the engine passes it, then moves to {@code target} (or stays). */
    public static final class SpyStrategy implements EnemyMovementStrategy {
        private final Position target;
        /** Number of times the engine asked for a move. */
        public int calls;
        /** Hero position seen on the last call. */
        public Position heroSeen;
        /** Maze seen on the last call. */
        public Maze mazeSeen;
        /** RNG seen on the last call. */
        public RandomSource rngSeen;
        /** The other enemies' positions seen on each call. */
        public final List<List<Position>> othersSeen = new ArrayList<>();

        /** @param target where to go, or null to stay put */
        public SpyStrategy(Position target) {
            this.target = target;
        }

        @Override
        public Position nextMove(Position cur, Maze maze, Position hero, List<Position> others, RandomSource rng) {
            calls++;
            heroSeen = hero;
            mazeSeen = maze;
            rngSeen = rng;
            othersSeen.add(new ArrayList<>(others));
            return target == null ? cur : target;
        }
    }

    // ------------------------------------------------------------------ randomness double

    /**
     * A {@link RandomSource} that returns scripted values and counts every draw. Exhausted doubles read 0.999999
     * (no gem spawns) and exhausted ints read 0. Fails loudly if a scripted int is out of range for its bound.
     */
    public static final class ScriptedRandom implements RandomSource {
        private final double[] doubles;
        private final int[] ints;
        /** Number of nextDouble calls. */
        public int doubleCalls;
        /** Number of nextInt calls. */
        public int intCalls;
        /** The bound passed to each nextInt call. */
        public final List<Integer> bounds = new ArrayList<>();
        /** Every draw in order, "D" for nextDouble and "I" for nextInt. */
        public final List<String> order = new ArrayList<>();

        /**
         * @param doubles values for successive nextDouble calls
         * @param ints    values for successive nextInt calls
         */
        public ScriptedRandom(double[] doubles, int[] ints) {
            this.doubles = doubles.clone();
            this.ints = ints.clone();
        }

        /** @return a script that never spawns anything and always picks index 0 */
        public static ScriptedRandom quiet() {
            return new ScriptedRandom(new double[0], new int[0]);
        }

        @Override
        public int nextInt(int bound) {
            order.add("I");
            bounds.add(bound);
            int v = intCalls < ints.length ? ints[intCalls] : 0;
            intCalls++;
            if (v < 0 || v >= bound) {
                throw new IllegalStateException("scripted int " + v + " is out of range for bound " + bound);
            }
            return v;
        }

        @Override
        public double nextDouble() {
            order.add("D");
            double v = doubleCalls < doubles.length ? doubles[doubleCalls] : 0.999999;
            doubleCalls++;
            return v;
        }

        /** @return total number of draws of either kind */
        public int draws() {
            return doubleCalls + intCalls;
        }
    }

    // ------------------------------------------------------------------ observers and contexts

    /** Observer that remembers every event it is given. */
    public static final class EventLog implements GameEventListener {
        /** Events in arrival order. */
        public final List<GameEvent> events = new ArrayList<>();

        @Override
        public void onEvent(GameEvent event) {
            events.add(event);
        }

        /** @return the type names of everything received, in order */
        public List<String> types() {
            return events.stream().map(GameEvent::getType).toList();
        }

        /**
         * @param type event class
         * @param <E>  event type
         * @return the first event of that class
         */
        public <E extends GameEvent> E first(Class<E> type) {
            return all(type).get(0);
        }

        /**
         * @param type event class
         * @param <E>  event type
         * @return every event of that class, in order
         */
        public <E extends GameEvent> List<E> all(Class<E> type) {
            List<E> out = new ArrayList<>();
            for (GameEvent e : events) {
                if (type.isInstance(e)) {
                    out.add(type.cast(e));
                }
            }
            return out;
        }

        /** Forgets everything received so far. */
        public void clear() {
            events.clear();
        }
    }

    /** A {@link TurnContext} that records what actions and mechanics do with it. */
    public static final class CapturingContext implements TurnContext {
        /** Events emitted through the context. */
        public final List<GameEvent> events = new ArrayList<>();
        /** Causes passed to loseLife. */
        public final List<String> lifeLossCauses = new ArrayList<>();
        private final RandomSource rng;
        private final boolean loseLifeEndsGame;

        /** @param rng the randomness the context hands out */
        public CapturingContext(RandomSource rng) {
            this(rng, false);
        }

        /**
         * @param rng              the randomness the context hands out
         * @param loseLifeEndsGame what loseLife reports
         */
        public CapturingContext(RandomSource rng, boolean loseLifeEndsGame) {
            this.rng = rng;
            this.loseLifeEndsGame = loseLifeEndsGame;
        }

        @Override
        public void emit(GameEvent event) {
            events.add(event);
        }

        @Override
        public RandomSource rng() {
            return rng;
        }

        @Override
        public boolean loseLife(String cause) {
            lifeLossCauses.add(cause);
            return loseLifeEndsGame;
        }

        /**
         * @param type event class
         * @param <E>  event type
         * @return the first emitted event of that class, or null
         */
        public <E extends GameEvent> E first(Class<E> type) {
            for (GameEvent e : events) {
                if (type.isInstance(e)) {
                    return type.cast(e);
                }
            }
            return null;
        }

        /** @return the type names of everything emitted, in order */
        public List<String> types() {
            return events.stream().map(GameEvent::getType).toList();
        }
    }

    /** Mechanic that logs which hooks fired, in order. */
    public static final class RecordingMechanic implements TurnMechanic {
        /** Hook log: "start", "landed", "end", "gem" and "life:CAUSE". */
        public final List<String> log;

        /** @param log shared log list */
        public RecordingMechanic(List<String> log) {
            this.log = log;
        }

        @Override
        public String id() {
            return "recording";
        }

        @Override
        public void onTurnStart(GameState s, TurnContext c) {
            log.add("start");
        }

        @Override
        public void onHeroLanded(GameState s, TurnContext c) {
            log.add("landed");
        }

        @Override
        public void onTurnEnd(GameState s, TurnContext c) {
            log.add("end");
        }

        @Override
        public void onGemCollected(GameState s, TurnContext c) {
            log.add("gem");
        }

        @Override
        public void onLifeLost(GameState s, TurnContext c, String cause) {
            log.add("life:" + cause);
        }
    }

    // ------------------------------------------------------------------ state and rules builders

    /**
     * @param id design id of the enemy
     * @param x  column
     * @param y  row
     * @return an enemy that never moves
     */
    public static Enemy enemy(String id, int x, int y) {
        return new Enemy(id, p(x, y), still());
    }

    /**
     * @param id design id of the enemy
     * @param x  column
     * @param y  row
     * @param s  its strategy
     * @return an enemy using that strategy
     */
    public static Enemy enemy(String id, int x, int y, EnemyMovementStrategy s) {
        return new Enemy(id, p(x, y), s);
    }

    /**
     * CLASSIC state: hero at the entrance with 3 of 5 lives, a seeded RNG, no gem spawning, started 1 second ago.
     *
     * @param maze    the maze
     * @param enemies enemies to place
     * @return a fresh game state
     */
    public static GameState state(Maze maze, Enemy... enemies) {
        return state(maze, new SeededRandomSource(1L), 0.0, 3, Arrays.asList(enemies), List.of());
    }

    /**
     * Fully specified CLASSIC state.
     *
     * @param maze    the maze
     * @param rng     the session's random source
     * @param gemP    per-turn gem spawn probability
     * @param maxGems gem cap
     * @param enemies initial enemies (copied)
     * @param gems    initial gems (copied)
     * @return a fresh game state, hero at the entrance
     */
    public static GameState state(Maze maze, RandomSource rng, double gemP, int maxGems,
                                  List<Enemy> enemies, List<Gem> gems) {
        return new GameState("game-1", "tester", maze, new Hero(maze.getEntrance(), 3, 5),
                             new ArrayList<>(enemies), new ArrayList<>(gems), GameStatus.IN_PROGRESS, 0,
                             "EASY", 1L, System.currentTimeMillis() - 1000L, rng, gemP, maxGems);
    }

    /**
     * @param mechanics per-turn mechanics, in order
     * @return the DEPTHS rule set with all six actions and the DEPTHS contact resolver
     */
    public static RuleSet depthsRules(TurnMechanic... mechanics) {
        return new RuleSet(RuleSet.DEPTHS, ActionRegistry.depths(CFG), new DepthsContactResolver(CFG),
                           List.of(mechanics), CFG);
    }

    /**
     * @param maze    the maze
     * @param enemies enemies to place
     * @return a DEPTHS state (see {@link #state(Maze, Enemy...)})
     */
    public static GameState depthsState(Maze maze, Enemy... enemies) {
        GameState s = state(maze, enemies);
        s.setRules(depthsRules());
        return s;
    }
}
