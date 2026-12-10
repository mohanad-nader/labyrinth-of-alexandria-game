package com.alexu.cse223.labyrinth.domain.strategy;

import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.alexu.cse223.labyrinth.TestDoubles.ScriptedRandom;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.adapter.JsonMazeSource;
import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.engine.SeededRandomSource;
import com.alexu.cse223.labyrinth.domain.model.Cell;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class StrategyTest {

    private static Maze loadCatacombs1() {
        return new JsonMazeSource(new ObjectMapper()).loadMaze("mazes/maze-1.json");
    }

    private static List<Position> simulateOnSeededMaze(EnemyMovementStrategy strategy,
                                                       Maze maze,
                                                       Position start,
                                                       Position hero,
                                                       long seed,
                                                       int steps) {
        RandomSource rng = new SeededRandomSource(seed);
        List<Position> trail = new ArrayList<>();
        Position current = start;
        for (int i = 0; i < steps; i++) {
            current = strategy.nextMove(current, maze, hero, List.of(), rng);
            trail.add(current);
        }
        return trail;
    }

    @Nested
    @DisplayName("RandomWalkStrategy")
    class RandomWalkTests {

        @Test
        @DisplayName("selects a free walkable neighbour excluding occupied enemy cells")
        void randomWalk_selectsFreeWalkableNeighbour() {
            RandomWalkStrategy strategy = new RandomWalkStrategy();
            Maze arena = TestMazes.arena();

            Position next = strategy.nextMove(p(1, 1), arena, p(8, 8), List.of(p(1, 2)), ScriptedRandom.quiet());
            assertEquals(p(2, 1), next);
        }

        @Test
        @DisplayName("stays put when all walkable neighbours are occupied by other enemies")
        void randomWalk_staysPut_whenBoxedIn() {
            RandomWalkStrategy strategy = new RandomWalkStrategy();
            Maze arena = TestMazes.arena();

            Position next = strategy.nextMove(p(1, 1), arena, p(8, 8), List.of(p(1, 2), p(2, 1)), ScriptedRandom.quiet());
            assertEquals(p(1, 1), next);
        }

        @Test
        @DisplayName("never enters WELL or LOOPHOLE cells")
        void randomWalk_avoidsWellsAndLoopholes() {
            RandomWalkStrategy strategy = new RandomWalkStrategy();
            Maze well = TestMazes.arenaWithWell();
            assertEquals(p(1, 2), strategy.nextMove(p(1, 1), well, p(8, 8), List.of(), ScriptedRandom.quiet()));

            Maze loopholes = TestMazes.arenaWithLoopholes();
            Position next = strategy.nextMove(p(3, 2), loopholes, p(8, 8), List.of(p(3, 1), p(2, 2)), ScriptedRandom.quiet());
            assertEquals(p(4, 2), next);
        }

        @Test
        @DisplayName("replays identically on a fixed seeded maze")
        void randomWalk_isDeterministicOnFixedSeededMaze() {
            Maze maze = loadCatacombs1();
            List<Position> first = simulateOnSeededMaze(new RandomWalkStrategy(), maze, p(7, 1), p(1, 1), 42L, 12);
            List<Position> second = simulateOnSeededMaze(new RandomWalkStrategy(), maze, p(7, 1), p(1, 1), 42L, 12);

            assertEquals(first, second);
            assertEquals(12, first.size());
        }
    }

    @Nested
    @DisplayName("GreedyChaseStrategy")
    class GreedyChaseTests {

        @Test
        @DisplayName("steps toward hero when within sensing radius")
        void greedy_reducesDistance_whenHeroWithinRadius() {
            GreedyChaseStrategy strategy = new GreedyChaseStrategy(4);
            Position next = strategy.nextMove(p(3, 4), TestMazes.arena(), p(6, 4), List.of(), ScriptedRandom.quiet());
            assertEquals(p(4, 4), next);
        }

        @Test
        @DisplayName("moves randomly when hero is outside sensing radius")
        void greedy_movesRandomly_whenHeroOutsideRadius() {
            GreedyChaseStrategy strategy = new GreedyChaseStrategy(4);
            // Distance (1,1) -> (8,8) is 14 > 4; scripted index 1 picks RIGHT (2,1) over DOWN (1,2).
            Position next = strategy.nextMove(
                p(1, 1), TestMazes.arena(), p(8, 8), List.of(), new ScriptedRandom(new double[0], new int[] { 1 }));
            assertEquals(p(2, 1), next);
        }

        @Test
        @DisplayName("falls back to random walk when within radius but no neighbour reduces Manhattan distance")
        void greedy_fallsBackToRandomWalk_whenNoNeighbourReducesDistance() {
            GreedyChaseStrategy strategy = new GreedyChaseStrategy(5);
            // In wallBetween(), enemy at (1,1) is distance 2 from hero at (3,1); (2,1) is WALL,
            // so the only open neighbour (1,2) has distance 3 > 2 and does not reduce distance.
            ScriptedRandom rng = new ScriptedRandom(new double[0], new int[] { 0 });
            Position next = strategy.nextMove(p(1, 1), TestMazes.wallBetween(), p(3, 1), List.of(), rng);
            assertEquals(p(1, 2), next);
            assertEquals(1, rng.intCalls);
        }

        @Test
        @DisplayName("falls back to random walk among multiple neighbours when none reduces distance")
        void greedy_usesRandomWalkAmongNonImprovingNeighbours() {
            // Corridor along y=1..2 blocked to the right; enemy at (2,2), hero at (4,2) across wall (3,2).
            Cell[][] g = TestMazes.arenaGrid(8, 8);
            TestMazes.put(g, 1, 1, CellType.ENTRANCE);
            TestMazes.put(g, 6, 6, CellType.EXIT);
            TestMazes.put(g, 3, 2, CellType.WALL);
            Maze maze = TestMazes.fromGrid("non-improving", g);

            GreedyChaseStrategy strategy = new GreedyChaseStrategy(5);
            // From (2,2) to hero (4,2) distance is 2. Neighbours (2,1), (2,3), (1,2) all have distance 3 > 2.
            ScriptedRandom rng = new ScriptedRandom(new double[0], new int[] { 2 });
            Position next = strategy.nextMove(p(2, 2), maze, p(4, 2), List.of(), rng);
            assertEquals(p(1, 2), next);
            assertEquals(1, rng.intCalls);
            assertEquals(3, rng.bounds.get(0));
        }

        @Test
        @DisplayName("breaks ties among equal distance-reducing neighbours using RandomSource")
        void greedy_breaksTiesWithRandomSource() {
            GreedyChaseStrategy strategy = new GreedyChaseStrategy(5);
            Maze arena = TestMazes.arena();
            // Enemy (4,4), hero (6,6): DOWN (4,5) and RIGHT (5,4) both reduce distance from 4 to 2.
            Position firstTie = strategy.nextMove(
                p(4, 4), arena, p(6, 6), List.of(), new ScriptedRandom(new double[0], new int[] { 0 }));
            Position secondTie = strategy.nextMove(
                p(4, 4), arena, p(6, 6), List.of(), new ScriptedRandom(new double[0], new int[] { 1 }));

            assertEquals(p(4, 5), firstTie);
            assertEquals(p(5, 4), secondTie);
            assertNotEquals(firstTie, secondTie);
        }

        @Test
        @DisplayName("stays put when already on hero or boxed in")
        void greedy_staysPut_whenOnHeroOrBoxedIn() {
            GreedyChaseStrategy strategy = new GreedyChaseStrategy(5);
            assertEquals(p(4, 4), strategy.nextMove(p(4, 4), TestMazes.arena(), p(4, 4), List.of(), ScriptedRandom.quiet()));
            assertEquals(p(1, 1), strategy.nextMove(
                p(1, 1), TestMazes.arena(), p(5, 5), List.of(p(1, 2), p(2, 1)), ScriptedRandom.quiet()));
        }

        @Test
        @DisplayName("rejects negative sensing radius and defaults to 5")
        void greedy_validatesSensingRadius() {
            assertThrows(IllegalArgumentException.class, () -> new GreedyChaseStrategy(-1));
            assertEquals(5, new GreedyChaseStrategy().getSensingRadius());
        }

        @Test
        @DisplayName("replays identically on a fixed seeded maze")
        void greedy_isDeterministicOnFixedSeededMaze() {
            Maze maze = loadCatacombs1();
            List<Position> first = simulateOnSeededMaze(new GreedyChaseStrategy(5), maze, p(9, 3), p(5, 3), 42L, 12);
            List<Position> second = simulateOnSeededMaze(new GreedyChaseStrategy(5), maze, p(9, 3), p(5, 3), 42L, 12);

            assertEquals(first, second);
            assertEquals(12, first.size());
        }
    }

    @Nested
    @DisplayName("ShortestPathChaseStrategy")
    class ShortestPathTests {

        @Test
        @DisplayName("routes around walls along the BFS shortest path")
        void shortestPath_routesAroundWalls() {
            ShortestPathChaseStrategy strategy = new ShortestPathChaseStrategy();
            Position next = strategy.nextMove(p(3, 1), TestMazes.wallBetween(), p(1, 1), List.of(), new SeededRandomSource(1L));
            assertEquals(p(3, 2), next);
        }

        @Test
        @DisplayName("detours to an alternate shortest-path neighbour when primary step is occupied")
        void shortestPath_detoursAroundOtherEnemy() {
            ShortestPathChaseStrategy strategy = new ShortestPathChaseStrategy();
            Position next = strategy.nextMove(p(4, 4), TestMazes.arena(), p(6, 4), List.of(p(5, 4)), ScriptedRandom.quiet());
            assertTrue(next.equals(p(4, 3)) || next.equals(p(4, 5)));
        }

        @Test
        @DisplayName("falls back to random walk when hero is unreachable by enemy")
        void shortestPath_fallsBackToRandomWalk_whenUnreachable() {
            Cell[][] g = TestMazes.arenaGrid(8, 8);
            TestMazes.put(g, 1, 1, CellType.ENTRANCE);
            TestMazes.put(g, 6, 6, CellType.EXIT);
            for (int y = 1; y < 7; y++) {
                TestMazes.put(g, 4, y, CellType.WALL);
            }
            Maze walled = TestMazes.fromGrid("split", g);

            Position next = new ShortestPathChaseStrategy()
                .nextMove(p(6, 3), walled, p(1, 1), List.of(), ScriptedRandom.quiet());
            assertEquals(p(6, 2), next);
        }

        @Test
        @DisplayName("stays put when boxed in or already standing on the hero")
        void shortestPath_staysPut_whenBoxedInOrOnHero() {
            ShortestPathChaseStrategy strategy = new ShortestPathChaseStrategy();
            assertEquals(p(4, 4), strategy.nextMove(p(4, 4), TestMazes.arena(), p(4, 4), List.of(), ScriptedRandom.quiet()));
            assertEquals(p(1, 1), strategy.nextMove(
                p(1, 1), TestMazes.arena(), p(8, 8), List.of(p(1, 2), p(2, 1)), ScriptedRandom.quiet()));
        }

        @Test
        @DisplayName("replays identically on a fixed seeded maze")
        void shortestPath_isDeterministicOnFixedSeededMaze() {
            Maze maze = loadCatacombs1();
            List<Position> first = simulateOnSeededMaze(new ShortestPathChaseStrategy(), maze, p(13, 1), p(1, 1), 42L, 12);
            List<Position> second = simulateOnSeededMaze(new ShortestPathChaseStrategy(), maze, p(13, 1), p(1, 1), 42L, 12);

            assertEquals(first, second);
            assertFalse(first.isEmpty());
        }
    }

    @Nested
    @DisplayName("Collaborator integration and registries")
    class RegistryAndCollaboratorTests {

        @Test
        @DisplayName("Enemy delegates movement decision to mocked EnemyMovementStrategy")
        void enemy_delegatesMovementToMockedStrategy() {
            EnemyMovementStrategy mockStrategy = mock(EnemyMovementStrategy.class);
            Maze maze = TestMazes.arena();
            RandomSource rng = new SeededRandomSource(9L);
            List<Position> others = List.of(p(6, 6));
            when(mockStrategy.nextMove(eq(p(3, 3)), eq(maze), eq(p(1, 1)), eq(others), eq(rng)))
                .thenReturn(p(3, 2));

            Enemy enemy = new Enemy("shade-1", p(3, 3), mockStrategy);
            Position moved = enemy.move(maze, p(1, 1), others, rng);

            assertEquals(p(3, 2), moved);
            assertEquals(p(3, 2), enemy.getPosition());
            verify(mockStrategy).nextMove(any(), eq(maze), eq(p(1, 1)), eq(others), eq(rng));
        }

        @Test
        @DisplayName("registers levels in insertion order and resolves IDs case-insensitively")
        void registry_resolvesCaseInsensitivelyInOrder() {
            StrategyRegistry registry = new StrategyRegistry();
            LevelProfile easy = new LevelProfile("EASY", "Easy", "Random", 2, RandomWalkStrategy::new);
            LevelProfile hard = new LevelProfile("HARD", "Hard", "BFS", 4, ShortestPathChaseStrategy::new);
            assertSame(registry, registry.register(easy).register(hard));

            assertEquals(List.of(easy, hard), registry.getAllLevels());
            assertSame(easy, registry.get("easy"));
            assertSame(hard, registry.get(" HARD "));
        }

        @Test
        @DisplayName("rejects unknown, blank, or null level IDs and null profiles")
        void registry_rejectsInvalidLookupsAndNullRegistration() {
            StrategyRegistry registry = new StrategyRegistry();
            assertThrows(IllegalArgumentException.class, () -> registry.get("NIGHTMARE"));
            assertThrows(IllegalArgumentException.class, () -> registry.get("  "));
            assertThrows(IllegalArgumentException.class, () -> registry.get(null));
            assertThrows(IllegalArgumentException.class, () -> registry.register(null));
        }

        @Test
        @DisplayName("LevelProfile instantiates a fresh strategy per call")
        void levelProfile_createsFreshStrategyInstances() {
            LevelProfile profile = new LevelProfile("EASY", "Easy", "Random", 2, RandomWalkStrategy::new);
            assertNotSame(profile.createStrategy(), profile.createStrategy());
        }

        @Test
        @DisplayName("LevelProfile rejects invalid constructor arguments")
        void levelProfile_validatesConstructorArguments() {
            assertThrows(IllegalArgumentException.class,
                () -> new LevelProfile(" ", "Easy", "desc", 2, RandomWalkStrategy::new));
            assertThrows(IllegalArgumentException.class,
                () -> new LevelProfile("EASY", "", "desc", 2, RandomWalkStrategy::new));
            assertThrows(IllegalArgumentException.class,
                () -> new LevelProfile("EASY", "Easy", null, 2, RandomWalkStrategy::new));
            assertThrows(IllegalArgumentException.class,
                () -> new LevelProfile("EASY", "Easy", "desc", -1, RandomWalkStrategy::new));
            assertThrows(IllegalArgumentException.class,
                () -> new LevelProfile("EASY", "Easy", "desc", 2, null));
        }
    }
}
