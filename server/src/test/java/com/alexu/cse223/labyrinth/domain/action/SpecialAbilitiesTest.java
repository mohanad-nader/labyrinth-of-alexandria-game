package com.alexu.cse223.labyrinth.domain.action;

import static com.alexu.cse223.labyrinth.TestDoubles.chase;
import static com.alexu.cse223.labyrinth.TestDoubles.enemy;
import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestDoubles.StubEntityFactory;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.creation.GameSessionBuilder;
import com.alexu.cse223.labyrinth.domain.engine.GameEngine;
import com.alexu.cse223.labyrinth.domain.events.GameEventPublisher;
import com.alexu.cse223.labyrinth.domain.model.Cell;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import com.alexu.cse223.labyrinth.domain.rules.RuleSetRegistry;
import com.alexu.cse223.labyrinth.domain.strategy.LevelProfile;
import com.alexu.cse223.labyrinth.domain.strategy.RandomWalkStrategy;
import com.alexu.cse223.labyrinth.domain.strategy.ShortestPathChaseStrategy;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpecialAbilitiesTest {

    private static GameEngine engine() {
        return new GameEngine(new GameEventPublisher(), new StubEntityFactory());
    }

    private static Maze arena(int startX, int startY) {
        Cell[][] g = TestMazes.arenaGrid(9, 9);
        TestMazes.put(g, startX, startY, CellType.ENTRANCE);
        TestMazes.put(g, 7, 7, CellType.EXIT);
        return TestMazes.fromGrid("test", g);
    }

    private static GameState depthsSession(Maze maze, String characterId, List<Enemy> enemies) {
        RuleSetRegistry reg = new RuleSetRegistry();
        var rules = reg.depths(DepthsConfig.defaults(), new StubEntityFactory());
        GameState state = new GameSessionBuilder()
            .maze(maze)
            .levelProfile(new LevelProfile("EASY", "Easy", "test", 0, RandomWalkStrategy::new))
            .seed(42L)
            .gemSpawnProbability(0.0)
            .entityFactory(new StubEntityFactory())
            .ruleSet(rules)
            .characterId(characterId)
            .build();
        state.getEnemies().addAll(enemies);
        return state;
    }

    private static void advanceTurns(GameEngine engine, GameState state, int turns) {
        for (int i = 0; i < turns; i++) {
            engine.playAction(state, new ActionSpec("PARRY", null));
            state.getHero().setParryCooldown(0);
        }
    }

    @Test
    void specialAbilityStartsWithFiveTurnCooldown() {
        Maze maze = arena(2, 2);
        GameState state = depthsSession(maze, "adham", List.of());
        assertEquals(5, state.getHero().getSpecialCooldown());
        GameEngine eng = engine();

        assertThrows(IllegalArgumentException.class,
            () -> eng.playAction(state, new ActionSpec("SPECIAL", null)));

        advanceTurns(eng, state, 5);
        assertEquals(0, state.getHero().getSpecialCooldown());

        eng.playAction(state, new ActionSpec("SPECIAL", null));
        assertNotNull(state.getDecoy());
        assertEquals(5, state.getHero().getSpecialCooldown());
    }

    @Test
    void badrJumpsTwoSquaresOverRubbleAndWells() {
        Maze maze = arena(2, 2);
        maze.getCell(p(3, 2)).setType(CellType.RUBBLE);
        GameState state = depthsSession(maze, "badr", List.of());
        state.getHero().setSpecialCooldown(0);
        state.getHero().setFacing(Direction.RIGHT);

        GameEngine eng = engine();
        eng.playAction(state, new ActionSpec("SPECIAL", null));

        assertEquals(p(4, 2), state.getHero().getPosition());
        assertEquals(5, state.getHero().getSpecialCooldown());
    }

    @Test
    void ziadPlacesObstacleBehindHimRemovedAfterFourTurns() {
        Maze maze = arena(3, 3);
        GameState state = depthsSession(maze, "ziad", List.of());
        state.getHero().setSpecialCooldown(0);
        state.getHero().setFacing(Direction.RIGHT);

        GameEngine eng = engine();
        eng.playAction(state, new ActionSpec("SPECIAL", null));

        assertEquals(1, state.getObstacles().size());
        assertEquals(p(2, 3), state.getObstacles().get(0).getPosition());
        assertEquals(3, state.getObstacles().get(0).getTurnsLeft());

        // Turns 2 and 3: obstacle remains active
        eng.playAction(state, new ActionSpec("PARRY", null));
        state.getHero().setParryCooldown(0);
        assertEquals(2, state.getObstacles().get(0).getTurnsLeft());

        eng.playAction(state, new ActionSpec("PARRY", null));
        state.getHero().setParryCooldown(0);
        assertEquals(1, state.getObstacles().get(0).getTurnsLeft());

        // Turn 4: obstacle is still active during enemy movement, then removed at turn end
        eng.playAction(state, new ActionSpec("PARRY", null));
        assertTrue(state.getObstacles().isEmpty());
    }

    @Test
    void mohanadRevealsEnemiesAfterDeathAndTeleportsToPortalWithGunCharge() {
        Cell[][] g = TestMazes.arenaGrid(9, 9);
        TestMazes.put(g, 2, 2, CellType.ENTRANCE);
        TestMazes.put(g, 7, 7, CellType.EXIT);
        TestMazes.put(g, 5, 5, CellType.LOOPHOLE);
        TestMazes.put(g, 6, 6, CellType.LOOPHOLE);
        TestMazes.pair(g, 5, 5, 6, 6);
        TestMazes.put(g, 3, 2, CellType.WELL);
        Maze maze = TestMazes.fromGrid("mohanad-test", g);

        Enemy farEnemy = enemy("e1", 6, 5, new ShortestPathChaseStrategy());
        GameState state = depthsSession(maze, "smasher", List.of(farEnemy));
        GameEngine eng = engine();

        // Step into WELL to lose 1 life -> respawns at entrance with REVEAL_ENEMIES
        eng.playAction(state, new ActionSpec("MOVE", Direction.RIGHT));
        assertEquals(2, state.getHero().getLives());
        assertTrue(state.getHero().hasEffect(Effects.REVEAL_ENEMIES));

        // After taking the next turn, REVEAL_ENEMIES expires
        eng.playAction(state, new ActionSpec("PARRY", null));
        assertFalse(state.getHero().hasEffect(Effects.REVEAL_ENEMIES));

        // Teleport to a random portal using 1 Rift charge
        state.getHero().setSpecialCooldown(0);
        state.getHero().addRift(1, 3);
        eng.playAction(state, new ActionSpec("SPECIAL", null));
        Position pos = state.getHero().getPosition();
        assertTrue(pos.equals(p(5, 5)) || pos.equals(p(6, 6)));
        assertEquals(0, state.getHero().getRiftCharges());
        assertEquals(5, state.getHero().getSpecialCooldown());
    }

    @Test
    void adhamDecoyAttractsEnemiesAndBreaksOnHit() {
        Maze maze = arena(2, 2);
        Enemy e = enemy("e1", 5, 2, new ShortestPathChaseStrategy());
        GameState state = depthsSession(maze, "adham", List.of(e));
        state.getHero().setSpecialCooldown(0);

        GameEngine eng = engine();
        // Place decoy at (2,2), then step away to (2,3)
        eng.playAction(state, new ActionSpec("SPECIAL", null));
        assertNotNull(state.getDecoy());
        assertEquals(p(2, 2), state.getDecoy().getPosition());

        eng.playAction(state, new ActionSpec("MOVE", Direction.DOWN));
        // Enemy moves toward (2,2) (the decoy), not (2,3) (the hero)
        assertEquals(p(3, 2), e.getPosition());

        // Next turn enemy steps onto decoy at (2,2) and destroys it
        eng.playAction(state, new ActionSpec("MOVE", Direction.DOWN));
        assertEquals(p(2, 2), e.getPosition());
        assertNull(state.getDecoy());
    }

    @Test
    void omarBreaksCrackedWallWithoutPickaxeAndSolidWallWithPickaxe() {
        Cell[][] g = TestMazes.arenaGrid(9, 9);
        TestMazes.put(g, 2, 2, CellType.ENTRANCE);
        TestMazes.put(g, 7, 7, CellType.EXIT);
        TestMazes.put(g, 3, 2, CellType.WALL);
        TestMazes.put(g, 4, 2, CellType.WALL);
        Maze maze = TestMazes.fromGrid("omar-test", g);
        maze.getCell(p(3, 2)).setType(CellType.CRACKED_WALL);
        GameState state = depthsSession(maze, "omar", List.of());
        state.getHero().setPickaxeCharges(0);
        state.getHero().setFacing(Direction.RIGHT);

        GameEngine eng = engine();
        // Cracked wall needs no pickaxe for Omar
        eng.playAction(state, new ActionSpec("STRIKE", null));
        assertEquals(CellType.FLOOR, maze.getCell(p(3, 2)).getType());

        // Solid wall needs pickaxe + 5-turn special cooldown ready
        state.getHero().moveTo(p(3, 2));
        state.getHero().setSpecialCooldown(0);
        assertThrows(IllegalArgumentException.class,
            () -> eng.playAction(state, new ActionSpec("SPECIAL", null)));

        state.getHero().setPickaxeCharges(1);
        eng.playAction(state, new ActionSpec("SPECIAL", null));
        assertEquals(CellType.FLOOR, maze.getCell(p(4, 2)).getType());
        assertEquals(0, state.getHero().getPickaxeCharges());
        assertEquals(5, state.getHero().getSpecialCooldown());
    }
}
