package com.alexu.cse223.labyrinth.domain.creation;

import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.PickupKind;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.strategy.EnemyMovementStrategy;
import com.alexu.cse223.labyrinth.domain.strategy.LevelProfile;
import com.alexu.cse223.labyrinth.domain.strategy.RandomWalkStrategy;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CreationTest {

    private static final LevelProfile EASY_PROFILE = new LevelProfile(
        "EASY", "Easy", "Wandering shades", 2, RandomWalkStrategy::new);

    private static Maze walledArena() {
        MazeBuilder b = new MazeBuilder().id("walled").name("Walled").dimensions(10, 10);
        for (int x = 0; x < 10; x++) {
            b.cell(x, 0, CellType.WALL).cell(x, 9, CellType.WALL);
        }
        for (int y = 0; y < 10; y++) {
            b.cell(0, y, CellType.WALL).cell(9, y, CellType.WALL);
        }
        b.cell(1, 1, CellType.ENTRANCE).cell(8, 8, CellType.EXIT);
        b.cell(3, 2, CellType.WALL).cell(4, 2, CellType.WALL)
            .cell(5, 4, CellType.WALL).cell(6, 5, CellType.WALL);
        return b.build();
    }

    @Nested
    @DisplayName("CatacombEntityFactory")
    class FactoryTests {

        @Test
        @DisplayName("creates enemy with explicit ID and starting position")
        void factory_createsEnemyWithExplicitId() {
            EntityFactory factory = new CatacombEntityFactory();
            Enemy enemy = factory.createEnemy("shade-a", p(2, 2), new RandomWalkStrategy());
            assertEquals("shade-a", enemy.getId());
            assertEquals(p(2, 2), enemy.getPosition());
        }

        @Test
        @DisplayName("generates distinct fallback IDs when enemy ID is null or blank")
        void factory_generatesUniqueFallbackIds() {
            EntityFactory factory = new CatacombEntityFactory();
            Enemy first = factory.createEnemy(null, p(3, 3), new RandomWalkStrategy());
            Enemy second = factory.createEnemy("  ", p(4, 4), new RandomWalkStrategy());

            assertNotEquals(first.getId(), second.getId());
            assertTrue(first.getId().startsWith("guardian-"));
        }

        @Test
        @DisplayName("creates uncollected gem at requested position")
        void factory_createsUncollectedGem() {
            Gem gem = new CatacombEntityFactory().createGem(p(5, 5));
            assertEquals(p(5, 5), gem.getPosition());
            assertFalse(gem.isCollected());
        }
    }

    @Nested
    @DisplayName("MazeBuilder")
    class MazeBuilderTests {

        @Test
        @DisplayName("builds and validates a maze with symmetric loopholes registered before cells")
        void mazeBuilder_buildsAndLinksSymmetricLoopholes() {
            MazeBuilder builder = new MazeBuilder()
                .id("custom")
                .name("Custom")
                .sourceFormat("JSON")
                .dimensions(8, 8)
                .addLoopholePair(p(2, 2), p(5, 5));

            for (int x = 0; x < 8; x++) {
                builder.cell(x, 0, CellType.WALL).cell(x, 7, CellType.WALL);
            }
            for (int y = 0; y < 8; y++) {
                builder.cell(0, y, CellType.WALL).cell(7, y, CellType.WALL);
            }
            builder.cell(1, 1, CellType.ENTRANCE)
                .cell(6, 6, CellType.EXIT)
                .cell(2, 2, CellType.LOOPHOLE)
                .cell(5, 5, CellType.LOOPHOLE);

            Maze maze = builder.build();
            assertEquals("custom", maze.getId());
            assertEquals(p(1, 1), maze.getEntrance());
            assertEquals(1, maze.getExits().size());
            assertEquals(p(5, 5), maze.getCell(p(2, 2)).getPairedLoophole().getPosition());
            assertEquals(p(2, 2), maze.getCell(p(5, 5)).getPairedLoophole().getPosition());
        }

        @Test
        @DisplayName("rejects non-positive dimensions")
        void mazeBuilder_rejectsNonPositiveDimensions() {
            assertThrows(IllegalArgumentException.class, () -> new MazeBuilder().dimensions(0, 8));
        }

        @Test
        @DisplayName("rejects setting a cell before dimensions or grid are initialized")
        void mazeBuilder_rejectsCellBeforeDimensions() {
            assertThrows(IllegalStateException.class, () -> new MazeBuilder().cell(1, 1, CellType.FLOOR));
        }

        @Test
        @DisplayName("rejects missing required metadata or grid on build")
        void mazeBuilder_rejectsMissingMetadata() {
            assertThrows(IllegalStateException.class, () -> new MazeBuilder().name("n").build());
            assertThrows(IllegalStateException.class, () -> new MazeBuilder().id("i").build());
            assertThrows(IllegalStateException.class, () -> new MazeBuilder().id("i").name("n").build());
        }

        @Test
        @DisplayName("rejects loophole pairs pointing to non-LOOPHOLE cells")
        void mazeBuilder_rejectsInvalidLoopholePair() {
            MazeBuilder invalidPair = new MazeBuilder()
                .id("bad")
                .name("Bad")
                .dimensions(8, 8)
                .cell(1, 1, CellType.ENTRANCE)
                .cell(6, 6, CellType.EXIT)
                .addLoopholePair(p(2, 2), p(5, 5));
            assertThrows(IllegalStateException.class, invalidPair::build);
        }
    }

    @Nested
    @DisplayName("HazardPlacer and GameSessionBuilder")
    class SessionAndHazardTests {

        @Test
        @DisplayName("defaults blank or null player name to Explorer and defaults rule set to CLASSIC")
        void sessionBuilder_defaultsPlayerNameAndRuleSet() {
            GameState state = new GameSessionBuilder()
                .playerName("   ")
                .maze(TestMazes.arena())
                .levelProfile(EASY_PROFILE)
                .seed(77L)
                .entityFactory(new CatacombEntityFactory())
                .build();

            assertEquals("Explorer", state.getPlayerName());
            assertEquals(RuleSet.CLASSIC, state.getRules().id());
            assertEquals(GameStatus.IN_PROGRESS, state.getStatus());
            assertTrue(state.getPickups().isEmpty());
        }

        @Test
        @DisplayName("places enemies deterministically for identical seeds")
        void sessionBuilder_spawnsEnemiesDeterministically() {
            EntityFactory factory = new CatacombEntityFactory();
            GameState first = new GameSessionBuilder()
                .maze(TestMazes.arena())
                .levelProfile(EASY_PROFILE)
                .seed(77L)
                .entityFactory(factory)
                .build();
            GameState second = new GameSessionBuilder()
                .maze(TestMazes.arena())
                .levelProfile(EASY_PROFILE)
                .seed(77L)
                .entityFactory(factory)
                .build();

            assertEquals(2, first.getEnemies().size());
            assertEquals(first.getEnemies().get(0).getPosition(), second.getEnemies().get(0).getPosition());
            assertEquals(first.getEnemies().get(1).getPosition(), second.getEnemies().get(1).getPosition());
        }

        @Test
        @DisplayName("configures DEPTHS rule set, first cave-in turn, interior cracked walls, and pickaxe")
        void sessionBuilder_configuresDepthsHazards() {
            DepthsConfig cfg = TestDoubles.CFG;
            RuleSet depths = TestDoubles.depthsRules();
            Maze maze = walledArena();

            GameState state = new GameSessionBuilder()
                .playerName("Nadia")
                .maze(maze)
                .levelProfile(EASY_PROFILE)
                .seed(42L)
                .entityFactory(new CatacombEntityFactory())
                .ruleSet(depths)
                .hazardPlacer(new HazardPlacer())
                .build();

            assertSame(depths, state.getRules());
            assertEquals(cfg.caveInFirstTurn(), state.getNextCaveInTurn());
            assertEquals(1, state.getPickups().size());
            assertEquals(PickupKind.PICKAXE, state.getPickups().get(0).kind());

            int crackedCount = 0;
            for (int y = 0; y < maze.getHeight(); y++) {
                for (int x = 0; x < maze.getWidth(); x++) {
                    if (maze.getCell(p(x, y)).getType() == CellType.CRACKED_WALL) {
                        crackedCount++;
                        assertTrue(x > 0 && x < maze.getWidth() - 1 && y > 0 && y < maze.getHeight() - 1,
                            "border walls must never be cracked");
                    }
                }
            }
            assertEquals(cfg.crackedWalls(), crackedCount);

            Set<Position> enemyPositions = new HashSet<>();
            state.getEnemies().forEach(e -> assertTrue(enemyPositions.add(e.getPosition())));
            assertFalse(enemyPositions.contains(state.getPickups().get(0).position()));
        }

        @Test
        @DisplayName("delegates enemy creation to EntityFactory using the profile's strategy collaborator")
        void sessionBuilder_delegatesToMockedEntityFactoryAndStrategy() {
            EnemyMovementStrategy mockStrategy = mock(EnemyMovementStrategy.class);
            EntityFactory mockFactory = mock(EntityFactory.class);
            when(mockFactory.createEnemy(anyString(), any(Position.class), any(EnemyMovementStrategy.class)))
                .thenAnswer(inv -> new Enemy(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2)));
            LevelProfile profile = new LevelProfile("CUSTOM", "Custom", "Mocked", 2, () -> mockStrategy);

            GameState state = new GameSessionBuilder()
                .maze(TestMazes.arena())
                .levelProfile(profile)
                .seed(12L)
                .entityFactory(mockFactory)
                .build();

            assertEquals(2, state.getEnemies().size());
            verify(mockFactory, times(2))
                .createEnemy(anyString(), any(Position.class), org.mockito.ArgumentMatchers.same(mockStrategy));
        }

        @Test
        @DisplayName("rejects missing required builder inputs")
        void sessionBuilder_rejectsMissingRequiredFields() {
            assertThrows(IllegalStateException.class, () -> new GameSessionBuilder().build());
            assertThrows(IllegalStateException.class,
                () -> new GameSessionBuilder().maze(TestMazes.arena()).build());
            assertThrows(IllegalStateException.class,
                () -> new GameSessionBuilder().maze(TestMazes.arena()).levelProfile(EASY_PROFILE).build());
            assertThrows(IllegalStateException.class,
                () -> new GameSessionBuilder()
                    .maze(TestMazes.arena())
                    .levelProfile(EASY_PROFILE)
                    .entityFactory(new CatacombEntityFactory())
                    .initialLives(0)
                    .build());
        }

        @Test
        @DisplayName("HazardPlacer rejects null arguments")
        void hazardPlacer_rejectsNullArguments() {
            assertThrows(IllegalArgumentException.class, () -> new HazardPlacer().place(null, TestDoubles.CFG));
            assertThrows(IllegalArgumentException.class,
                () -> new HazardPlacer().place(TestDoubles.depthsState(TestMazes.arena()), null));
        }
    }
}
