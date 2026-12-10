package com.alexu.cse223.labyrinth.domain.creation;

import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Nested
    @DisplayName("CatacombEntityFactory")
    class FactoryTests {

        @Test
        @DisplayName("creates enemies with supplied or generated IDs and uncollected gems")
        void createsEnemiesAndGems() {
            EntityFactory factory = new CatacombEntityFactory();
            Enemy explicit = factory.createEnemy("shade-a", p(2, 2), new RandomWalkStrategy());
            assertEquals("shade-a", explicit.getId());
            assertEquals(p(2, 2), explicit.getPosition());

            Enemy generated1 = factory.createEnemy(null, p(3, 3), new RandomWalkStrategy());
            Enemy generated2 = factory.createEnemy("  ", p(4, 4), new RandomWalkStrategy());
            assertNotEquals(generated1.getId(), generated2.getId());
            assertTrue(generated1.getId().startsWith("guardian-"));

            Gem gem = factory.createGem(p(5, 5));
            assertEquals(p(5, 5), gem.getPosition());
            assertEquals(false, gem.isCollected());
        }
    }

    @Nested
    @DisplayName("MazeBuilder")
    class MazeBuilderTests {

        @Test
        @DisplayName("builds and validates a maze with loophole pairs registered before or after cells")
        void buildsValidMaze() {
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
        @DisplayName("rejects missing metadata, out-of-bounds cells, and invalid loophole pairs")
        void rejectsInvalidInputs() {
            assertThrows(IllegalArgumentException.class, () -> new MazeBuilder().dimensions(0, 8));
            assertThrows(IllegalStateException.class, () -> new MazeBuilder().cell(1, 1, CellType.FLOOR));
            assertThrows(IllegalStateException.class, () -> new MazeBuilder().name("n").build());
            assertThrows(IllegalStateException.class, () -> new MazeBuilder().id("i").build());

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
        @DisplayName("builds CLASSIC session deterministically with default player name when blank")
        void buildsClassicDeterministically() {
            EntityFactory factory = new CatacombEntityFactory();
            GameState first = new GameSessionBuilder()
                .playerName("   ")
                .maze(TestMazes.arena())
                .levelProfile(EASY_PROFILE)
                .seed(77L)
                .entityFactory(factory)
                .build();

            GameState second = new GameSessionBuilder()
                .playerName(null)
                .maze(TestMazes.arena())
                .levelProfile(EASY_PROFILE)
                .seed(77L)
                .entityFactory(factory)
                .build();

            assertEquals("Explorer", first.getPlayerName());
            assertEquals(RuleSet.CLASSIC, first.getRules().id());
            assertEquals(GameStatus.IN_PROGRESS, first.getStatus());
            assertEquals(2, first.getEnemies().size());
            assertEquals(first.getEnemies().get(0).getPosition(), second.getEnemies().get(0).getPosition());
            assertEquals(first.getEnemies().get(1).getPosition(), second.getEnemies().get(1).getPosition());
            assertTrue(first.getPickups().isEmpty());
        }

        @Test
        @DisplayName("builds DEPTHS session with rule set, cave-in turn, cracked walls, and pickaxe pickup")
        void buildsDepthsWithHazards() {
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
                    CellType t = maze.getCell(p(x, y)).getType();
                    if (t == CellType.CRACKED_WALL) {
                        crackedCount++;
                        assertTrue(x > 0 && x < maze.getWidth() - 1 && y > 0 && y < maze.getHeight() - 1,
                            "border walls must never be cracked");
                    }
                }
            }
            assertEquals(cfg.crackedWalls(), crackedCount);

            Set<Position> enemyPositions = new HashSet<>();
            state.getEnemies().forEach(e -> assertTrue(enemyPositions.add(e.getPosition())));
            assertTrue(!enemyPositions.contains(state.getPickups().get(0).position()));
        }

        @Test
        @DisplayName("rejects missing required builder inputs")
        void validatesRequiredBuilderFields() {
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

        private Maze walledArena() {
            Maze m = TestMazes.arena();
            // Create interior wall cells (constructed via MazeBuilder so WALL cells exist inside).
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
            Maze built = b.build();
            assertNotNull(built);
            assertEquals(m.getWidth(), built.getWidth());
            return built;
        }
    }
}
