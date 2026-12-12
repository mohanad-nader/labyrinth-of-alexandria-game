package com.alexu.cse223.labyrinth.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestDoubles.StubEntityFactory;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.rules.RuleSetRegistry;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PatternsAndRegistryTest {

    private GameRegistry registry;

    @BeforeEach
    void resetRegistry() {
        registry = GameRegistry.getInstance();
        registry.clear();
    }

    private static Maze namedMaze(String id) {
        return TestMazes.raw(id, 10, 10, TestMazes.arenaGrid(10, 10),
            new Position(1, 1), List.of(new Position(8, 8)), List.of());
    }

    @Test
    @DisplayName("GameRegistry always returns the same GoF singleton instance")
    void gameRegistry_returnsSameSingletonInstance() {
        assertSame(GameRegistry.getInstance(), GameRegistry.getInstance());
    }

    @Test
    @DisplayName("GameRegistry returns registered mazes sorted ascending by ID")
    void gameRegistry_listsMazesSortedById() {
        registry.registerMaze(namedMaze("maze-b"));
        registry.registerMaze(namedMaze("maze-a"));

        assertEquals(List.of("maze-a", "maze-b"),
            registry.getAllMazes().stream().map(Maze::getId).toList());
    }

    @Test
    @DisplayName("GameRegistry throws NoSuchElementException for unknown or null maze lookups")
    void gameRegistry_throwsForUnknownMaze() {
        assertThrows(NoSuchElementException.class, () -> registry.getMaze("missing"));
        assertThrows(NoSuchElementException.class, () -> registry.getMaze(null));
        assertThrows(IllegalArgumentException.class, () -> registry.registerMaze(null));
    }

    @Test
    @DisplayName("GameRegistry saves, fetches, lists, and removes game sessions")
    void gameRegistry_managesGameSessions() {
        GameState state = TestDoubles.state(namedMaze("maze-a"));
        registry.saveGame(state);

        assertSame(state, registry.getGame(state.getGameId()));
        assertEquals(1, registry.getAllGames().size());
        assertSame(state, registry.removeGame(state.getGameId()));
        assertNull(registry.removeGame(state.getGameId()));
        assertThrows(NoSuchElementException.class, () -> registry.getGame(state.getGameId()));
    }

    @Test
    @DisplayName("GameRegistry rejects null games and clears both mazes and games")
    void gameRegistry_validatesAndClears() {
        assertThrows(IllegalArgumentException.class, () -> registry.saveGame(null));
        registry.registerMaze(namedMaze("maze-a"));
        registry.saveGame(TestDoubles.state(namedMaze("maze-a")));

        registry.clear();
        assertTrue(registry.getAllMazes().isEmpty());
        assertTrue(registry.getAllGames().isEmpty());
    }

    @Test
    @DisplayName("RuleSetRegistry registers CLASSIC and DEPTHS and resolves case-insensitively")
    void ruleSetRegistry_registersAndResolvesCaseInsensitively() {
        RuleSetRegistry rsRegistry = new RuleSetRegistry();
        RuleSet classic = RuleSet.classic();
        RuleSet depths = rsRegistry.depths(TestDoubles.CFG, new StubEntityFactory());
        rsRegistry.register(classic).register(depths);

        assertSame(classic, rsRegistry.get("classic"));
        assertSame(depths, rsRegistry.get("DEPTHS"));
        assertEquals(2, rsRegistry.getAllRuleSets().size());
        assertEquals(7, depths.mechanics().size());
    }

    @Test
    @DisplayName("RuleSetRegistry rejects unknown, blank, or null rule set arguments")
    void ruleSetRegistry_rejectsInvalidLookupsAndInputs() {
        RuleSetRegistry rsRegistry = new RuleSetRegistry();
        assertThrows(IllegalArgumentException.class, () -> rsRegistry.get("CHAOS"));
        assertThrows(IllegalArgumentException.class, () -> rsRegistry.get(" "));
        assertThrows(IllegalArgumentException.class, () -> rsRegistry.register(null));
        assertThrows(IllegalArgumentException.class, () -> rsRegistry.depths(null, new StubEntityFactory()));
    }
}
