package com.alexu.cse223.labyrinth.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestDoubles.StubEntityFactory;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.events.EventLogObserver;
import com.alexu.cse223.labyrinth.domain.events.GemSpawnedEvent;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.rules.RuleSetRegistry;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PatternsAndRegistryTest {

    @Test
    @DisplayName("GameRegistry is a singleton storing mazes sorted by ID and games safely")
    void gameRegistrySingletonAndCrud() {
        GameRegistry r1 = GameRegistry.getInstance();
        GameRegistry r2 = GameRegistry.getInstance();
        assertSame(r1, r2);

        r1.clear();
        Maze mB = TestMazes.raw("maze-b", 10, 10, TestMazes.arenaGrid(10, 10),
            new Position(1, 1), List.of(new Position(8, 8)), List.of());
        Maze mA = TestMazes.raw("maze-a", 10, 10, TestMazes.arenaGrid(10, 10),
            new Position(1, 1), List.of(new Position(8, 8)), List.of());
        r1.registerMaze(mB);
        r1.registerMaze(mA);

        assertEquals(List.of("maze-a", "maze-b"),
            r1.getAllMazes().stream().map(Maze::getId).toList());
        assertSame(mA, r1.getMaze("maze-a"));
        assertThrows(NoSuchElementException.class, () -> r1.getMaze("missing"));
        assertThrows(NoSuchElementException.class, () -> r1.getMaze(null));
        assertThrows(IllegalArgumentException.class, () -> r1.registerMaze(null));

        GameState state = TestDoubles.state(mA);
        r1.saveGame(state);
        assertSame(state, r1.getGame(state.getGameId()));
        assertEquals(1, r1.getAllGames().size());
        assertSame(state, r1.removeGame(state.getGameId()));
        assertNull(r1.removeGame(state.getGameId()));
        assertThrows(NoSuchElementException.class, () -> r1.getGame(state.getGameId()));
        assertThrows(IllegalArgumentException.class, () -> r1.saveGame(null));

        r1.clear();
    }

    @Test
    @DisplayName("RuleSetRegistry registers CLASSIC and DEPTHS and rejects invalid lookups")
    void ruleSetRegistry() {
        RuleSetRegistry registry = new RuleSetRegistry();
        RuleSet classic = RuleSet.classic();
        RuleSet depths = registry.depths(TestDoubles.CFG, new StubEntityFactory());
        registry.register(classic).register(depths);

        assertSame(classic, registry.get("classic"));
        assertSame(depths, registry.get("DEPTHS"));
        assertEquals(2, registry.getAllRuleSets().size());
        assertEquals(7, depths.mechanics().size());

        assertThrows(IllegalArgumentException.class, () -> registry.get("CHAOS"));
        assertThrows(IllegalArgumentException.class, () -> registry.get(" "));
        assertThrows(IllegalArgumentException.class, () -> registry.register(null));
        assertThrows(IllegalArgumentException.class, () -> registry.depths(null, new StubEntityFactory()));
    }

    @Test
    @DisplayName("EventLogObserver keeps per-session chronological event lists and clears per session")
    void eventLogObserver() {
        EventLogObserver observer = new EventLogObserver();
        observer.onEvent(null);
        observer.onEvent(new GemSpawnedEvent(null, new Position(1, 1)));
        assertTrue(observer.getEvents(null).isEmpty());

        GemSpawnedEvent e1 = new GemSpawnedEvent("g1", new Position(2, 2));
        GemSpawnedEvent e2 = new GemSpawnedEvent("g2", new Position(3, 3));
        observer.onEvent(e1);
        observer.onEvent(e2);

        assertEquals(List.of(e1), observer.getEvents("g1"));
        assertEquals(List.of(e2), observer.getEvents("g2"));

        observer.clearLog("g1");
        assertTrue(observer.getEvents("g1").isEmpty());
        assertEquals(List.of(e2), observer.getEvents("g2"));

        observer.clearAll();
        assertTrue(observer.getEvents("g2").isEmpty());
    }
}
