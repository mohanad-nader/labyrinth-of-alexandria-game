package com.alexu.cse223.labyrinth.domain.strategy;

import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestDoubles.ScriptedRandom;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.engine.SeededRandomSource;
import com.alexu.cse223.labyrinth.domain.model.Cell;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class StrategyTest {

    @Nested
    @DisplayName("RandomWalkStrategy")
    class RandomWalkTests {

        @Test
        @DisplayName("chooses a walkable non-occupied neighbour or stays put if boxed in")
        void randomWalkAndBoxedIn() {
            RandomWalkStrategy strategy = new RandomWalkStrategy();
            Maze arena = TestMazes.arena();

            Position next = strategy.nextMove(p(1, 1), arena, p(8, 8), List.of(p(1, 2)), ScriptedRandom.quiet());
            assertEquals(p(2, 1), next);

            Position boxed = strategy.nextMove(p(1, 1), arena, p(8, 8), List.of(p(1, 2), p(2, 1)), ScriptedRandom.quiet());
            assertEquals(p(1, 1), boxed);
        }

        @Test
        @DisplayName("never enters WELL or LOOPHOLE cells")
        void avoidsHazards() {
            RandomWalkStrategy strategy = new RandomWalkStrategy();
            Maze well = TestMazes.arenaWithWell();
            Position next = strategy.nextMove(p(1, 1), well, p(8, 8), List.of(), ScriptedRandom.quiet());
            assertEquals(p(1, 2), next);
        }
    }

    @Nested
    @DisplayName("GreedyChaseStrategy")
    class GreedyChaseTests {

        @Test
        @DisplayName("chases hero greedily inside sensing radius and walks randomly outside")
        void sensingThreshold() {
            GreedyChaseStrategy strategy = new GreedyChaseStrategy(4);
            Maze arena = TestMazes.arena();

            // Hero at (6, 4), enemy at (3, 4) -> distance 3 <= 4 -> steps right to (4, 4).
            Position chased = strategy.nextMove(p(3, 4), arena, p(6, 4), List.of(), ScriptedRandom.quiet());
            assertEquals(p(4, 4), chased);

            // Hero at (8, 8), enemy at (1, 1) -> distance 14 > 4 -> random walk picks index 0 (DOWN -> (1,2)).
            Position patrolled = strategy.nextMove(p(1, 1), arena, p(8, 8), List.of(), ScriptedRandom.quiet());
            assertEquals(p(1, 2), patrolled);
        }

        @Test
        @DisplayName("rejects negative sensing radius and handles boxed-in or same-cell hero")
        void edgeCases() {
            assertThrows(IllegalArgumentException.class, () -> new GreedyChaseStrategy(-1));
            GreedyChaseStrategy strategy = new GreedyChaseStrategy();
            assertEquals(5, strategy.getSensingRadius());
            assertEquals(p(4, 4), strategy.nextMove(p(4, 4), TestMazes.arena(), p(4, 4), List.of(), ScriptedRandom.quiet()));
        }
    }

    @Nested
    @DisplayName("ShortestPathChaseStrategy")
    class ShortestPathTests {

        @Test
        @DisplayName("routes around walls using BFS shortest path")
        void routesAroundWalls() {
            ShortestPathChaseStrategy strategy = new ShortestPathChaseStrategy();
            Maze maze = TestMazes.wallBetween();
            // Enemy at (3, 1), hero at (1, 1) across wall at x=2 -> must head DOWN around (2,6) gap.
            Position next = strategy.nextMove(p(3, 1), maze, p(1, 1), List.of(), new SeededRandomSource(1L));
            assertEquals(p(3, 2), next);
        }

        @Test
        @DisplayName("takes an open detour when another enemy occupies the primary shortest step")
        void detoursAroundOtherEnemy() {
            ShortestPathChaseStrategy strategy = new ShortestPathChaseStrategy();
            Maze arena = TestMazes.arena();
            // Enemy at (4, 4), hero at (6, 4). Primary shortest step is (5,4), blocked by another enemy.
            Position next = strategy.nextMove(p(4, 4), arena, p(6, 4), List.of(p(5, 4)), ScriptedRandom.quiet());
            assertTrue(next.equals(p(4, 3)) || next.equals(p(4, 5)));
        }

        @Test
        @DisplayName("falls back to random walk when hero is unreachable")
        void fallbackWhenUnreachable() {
            Cell[][] g = TestMazes.arenaGrid(8, 8);
            TestMazes.put(g, 1, 1, CellType.ENTRANCE);
            TestMazes.put(g, 6, 6, CellType.EXIT);
            for (int y = 1; y < 7; y++) {
                TestMazes.put(g, 4, y, CellType.WALL);
            }
            Maze walled = TestMazes.fromGrid("split", g);
            ShortestPathChaseStrategy strategy = new ShortestPathChaseStrategy();
            Position next = strategy.nextMove(p(6, 3), walled, p(1, 1), List.of(), ScriptedRandom.quiet());
            assertEquals(p(6, 2), next);
        }
    }

    @Nested
    @DisplayName("StrategyRegistry and LevelProfile")
    class RegistryTests {

        @Test
        @DisplayName("registers levels in order, resolves case-insensitively, and rejects unknown IDs")
        void registryLookupAndValidation() {
            StrategyRegistry registry = new StrategyRegistry();
            LevelProfile easy = new LevelProfile("EASY", "Easy", "Random", 2, RandomWalkStrategy::new);
            LevelProfile hard = new LevelProfile("HARD", "Hard", "BFS", 4, ShortestPathChaseStrategy::new);
            assertSame(registry, registry.register(easy).register(hard));

            assertEquals(List.of(easy, hard), registry.getAllLevels());
            assertSame(easy, registry.get("easy"));
            assertSame(hard, registry.get(" HARD "));
            assertNotSame(easy.createStrategy(), easy.createStrategy());

            assertThrows(IllegalArgumentException.class, () -> registry.get("NIGHTMARE"));
            assertThrows(IllegalArgumentException.class, () -> registry.get("  "));
            assertThrows(IllegalArgumentException.class, () -> registry.get(null));
            assertThrows(IllegalArgumentException.class, () -> registry.register(null));
        }

        @Test
        @DisplayName("validates LevelProfile constructor arguments")
        void validatesProfile() {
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
