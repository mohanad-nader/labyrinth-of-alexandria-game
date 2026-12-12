package com.alexu.cse223.labyrinth.domain.events;

import static com.alexu.cse223.labyrinth.TestDoubles.chase;
import static com.alexu.cse223.labyrinth.TestDoubles.enemy;
import static com.alexu.cse223.labyrinth.TestDoubles.goTo;
import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestDoubles.ScriptedRandom;
import com.alexu.cse223.labyrinth.TestDoubles.StubEntityFactory;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.action.ActionSpec;
import com.alexu.cse223.labyrinth.domain.engine.GameEngine;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Hazard;
import com.alexu.cse223.labyrinth.domain.model.Pickup;
import com.alexu.cse223.labyrinth.domain.model.PickupKind;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.rules.RuleSetRegistry;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EventLogObserverTest {

    private GameEventPublisher publisher;
    private EventLogObserver observer;
    private GameEngine engine;

    @BeforeEach
    void setUp() {
        publisher = new GameEventPublisher();
        observer = new EventLogObserver();
        publisher.subscribe(observer);
        engine = new GameEngine(publisher, new StubEntityFactory());
    }

    private List<String> types(String gameId) {
        return observer.getEvents(gameId).stream().map(GameEvent::getType).toList();
    }

    private static RuleSet depthsRules(DepthsConfig cfg) {
        return new RuleSetRegistry().depths(cfg, new StubEntityFactory());
    }

    @Test
    @DisplayName("records GameStarted when engine initializes a session")
    void logsGameStartedEvent() {
        GameState state = TestDoubles.state(TestMazes.arena());
        engine.initializeSessionEvents(state);
        assertEquals(List.of("GameStarted"), types(state.getGameId()));
    }

    @Test
    @DisplayName("records HeroMoved and TurnCompleted when hero steps onto an open cell")
    void logsHeroMovedAndTurnCompletedEvents() {
        GameState state = TestDoubles.state(TestMazes.arena());
        engine.playTurn(state, Direction.RIGHT);
        assertEquals(List.of("HeroMoved", "TurnCompleted"), types(state.getGameId()));
    }

    @Test
    @DisplayName("records LifeLost when hero steps into a well")
    void logsLifeLostEvent() {
        GameState state = TestDoubles.state(TestMazes.arenaWithWell());
        engine.playTurn(state, Direction.RIGHT);
        assertTrue(types(state.getGameId()).contains("LifeLost"));
    }

    @Test
    @DisplayName("records GemCollected when hero steps onto a gem")
    void logsGemCollectedEvent() {
        GameState state = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3,
            List.of(), List.of(new Gem(p(2, 1))));
        engine.playTurn(state, Direction.RIGHT);
        assertTrue(types(state.getGameId()).contains("GemCollected"));
    }

    @Test
    @DisplayName("records TeleportedThroughLoophole when hero steps onto a loophole")
    void logsTeleportedEvent() {
        GameState state = TestDoubles.state(TestMazes.arenaWithLoopholes());
        state.getHero().moveTo(p(3, 2));
        engine.playTurn(state, Direction.DOWN);
        assertTrue(types(state.getGameId()).contains("TeleportedThroughLoophole"));
    }

    @Test
    @DisplayName("records EnemyMoved when an enemy advances")
    void logsEnemyMovedEvent() {
        GameState state = TestDoubles.state(TestMazes.arena(), enemy("e1", 5, 5, goTo(p(5, 6))));
        engine.playTurn(state, Direction.RIGHT);
        assertTrue(types(state.getGameId()).contains("EnemyMoved"));
    }

    @Test
    @DisplayName("records GemSpawned when the turn spawn roll succeeds")
    void logsGemSpawnedEvent() {
        GameState state = TestDoubles.state(TestMazes.arena(),
            new ScriptedRandom(new double[] { 0.0 }, new int[] { 0 }), 1.0, 3, List.of(), List.of());
        engine.playTurn(state, Direction.RIGHT);
        assertTrue(types(state.getGameId()).contains("GemSpawned"));
    }

    @Test
    @DisplayName("records GameEnded when hero steps onto the exit")
    void logsGameEndedEvent() {
        GameState state = TestDoubles.state(TestMazes.arena());
        state.getHero().moveTo(p(7, 8));
        engine.playTurn(state, Direction.RIGHT);
        assertEquals(List.of("HeroMoved", "TurnCompleted", "GameEnded"), types(state.getGameId()));
    }

    @Test
    @DisplayName("records Dashed and HeroStatus events in DEPTHS mode")
    void logsDashedAndHeroStatusEvents() {
        GameState state = TestDoubles.depthsState(TestMazes.arena());
        engine.playAction(state, new ActionSpec("DASH", Direction.RIGHT));
        assertTrue(types(state.getGameId()).containsAll(List.of("Dashed", "HeroStatus", "TurnCompleted")));
    }

    @Test
    @DisplayName("records WallBroken, RubbleCleared, and Struck events on STRIKE")
    void logsStrikeWallAndRubbleEvents() {
        GameState wallState = TestDoubles.depthsState(TestMazes.arenaWithCrackedWall());
        wallState.getHero().moveTo(p(2, 1));
        wallState.getHero().setFacing(Direction.DOWN);
        wallState.getHero().setPickaxeCharges(1);
        engine.playAction(wallState, new ActionSpec("STRIKE", null));
        assertTrue(types(wallState.getGameId()).containsAll(List.of("WallBroken", "Struck")));

        GameState rubbleState = TestDoubles.depthsState(TestMazes.arenaWithRubble());
        rubbleState.getHero().moveTo(p(4, 2));
        rubbleState.getHero().setFacing(Direction.DOWN);
        engine.playAction(rubbleState, new ActionSpec("STRIKE", null));
        assertTrue(types(rubbleState.getGameId()).containsAll(List.of("RubbleCleared", "Struck")));
    }

    @Test
    @DisplayName("records ParryStance and Parried when a braced hero blocks an enemy")
    void logsParryEvents() {
        GameState state = TestDoubles.depthsState(TestMazes.arena(), enemy("e1", 4, 5, chase()));
        state.getHero().moveTo(p(4, 4));
        engine.playAction(state, new ActionSpec("PARRY", null));
        assertTrue(types(state.getGameId()).containsAll(List.of("ParryStance", "Parried")));
    }

    @Test
    @DisplayName("records Focused and RiftFired events for soul healing and Rift Gun shots")
    void logsFocusedAndRiftFiredEvents() {
        GameState state = TestDoubles.depthsState(TestMazes.arena());
        state.getHero().loseLife();
        state.getHero().addSoul(3, 6);
        state.getHero().addRift(1, 3);
        engine.playAction(state, new ActionSpec("FOCUS", null));
        engine.playAction(state, new ActionSpec("FIRE", null));
        assertTrue(types(state.getGameId()).containsAll(List.of("Focused", "RiftFired")));
    }

    @Test
    @DisplayName("records ArtifactCharged when collecting a gem in DEPTHS mode")
    void logsArtifactChargedEvent() {
        GameState state = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3,
            List.of(), List.of(new Gem(p(2, 1))));
        state.setRules(depthsRules(TestDoubles.CFG));
        state.setNextCaveInTurn(50);
        engine.playAction(state, new ActionSpec("MOVE", Direction.RIGHT));
        assertTrue(types(state.getGameId()).contains("ArtifactCharged"));
    }

    @Test
    @DisplayName("records PickupSpawned, PickupCollected, EffectApplied, and EffectExpired events")
    void logsPickupAndEffectLifecycleEvents() {
        DepthsConfig cfg = new DepthsConfig(
            6, 3, 3, 2, 3, 3, 3, 1, 6, 1.0, 1, 8,
            50, 9, 14, 3, 2, 3, 8, 6);
        GameState state = TestDoubles.state(TestMazes.arena(),
            new ScriptedRandom(new double[] { 0.0 }, new int[] { 0 }), 0.0, 3, List.of(), List.of());
        state.setRules(depthsRules(cfg));
        state.setNextCaveInTurn(50);
        state.getPickups().add(new Pickup(PickupKind.ANKH, p(2, 1)));

        engine.playAction(state, new ActionSpec("MOVE", Direction.RIGHT));
        engine.playAction(state, new ActionSpec("MOVE", Direction.RIGHT));

        assertTrue(types(state.getGameId()).containsAll(
            List.of("PickupCollected", "EffectApplied", "PickupSpawned", "EffectExpired")));
    }

    @Test
    @DisplayName("records CaveInWarned and CaveInStruck events during cave-in cycles")
    void logsCaveInWarnedAndStruckEvents() {
        DepthsConfig cfg = new DepthsConfig(
            6, 3, 3, 2, 3, 3, 3, 1, 6, 0.0, 6, 8,
            1, 9, 14, 1, 1, 3, 8, 6);
        GameState state = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3, List.of(), List.of());
        state.setRules(depthsRules(cfg));
        state.setNextCaveInTurn(1);
        state.getHazards().add(new Hazard(p(5, 5), 1));

        engine.playAction(state, new ActionSpec("MOVE", Direction.RIGHT));

        assertTrue(types(state.getGameId()).containsAll(List.of("CaveInStruck", "CaveInWarned")));
    }

    @Test
    @DisplayName("records EnemySlain and EnemyRespawned when a guardian is slain and respawns")
    void logsEnemySlainAndRespawnedEvents() {
        DepthsConfig cfg = new DepthsConfig(
            6, 3, 3, 2, 3, 3, 3, 1, 6, 0.0, 6, 1,
            50, 9, 14, 1, 1, 3, 8, 6);
        GameState state = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3,
            List.of(enemy("e1", 2, 1)), List.of());
        state.setRules(depthsRules(cfg));
        state.setNextCaveInTurn(50);
        state.getHero().addEffect(Effects.SUN_BLESSED, 3);

        engine.playAction(state, new ActionSpec("MOVE", Direction.RIGHT));
        engine.playAction(state, new ActionSpec("MOVE", Direction.RIGHT));

        assertTrue(types(state.getGameId()).containsAll(List.of("EnemySlain", "EnemyRespawned")));
    }

    @Test
    @DisplayName("notifies both EventLogObserver and a mocked GameEventListener collaborator")
    void notifiesMockedGameEventListenerAlongsideObserver() {
        GameEventListener mockListener = mock(GameEventListener.class);
        publisher.subscribe(mockListener);

        GameState state = TestDoubles.state(TestMazes.arena());
        engine.playTurn(state, Direction.RIGHT);

        List<GameEvent> recorded = observer.getEvents(state.getGameId());
        assertEquals(2, recorded.size());
        for (GameEvent event : recorded) {
            verify(mockListener).onEvent(event);
        }
    }

    @Test
    @DisplayName("ignores null events and events without a game ID")
    void ignoresNullEventsAndMissingGameId() {
        observer.onEvent(null);
        observer.onEvent(new GemSpawnedEvent(null, p(1, 1)));
        assertTrue(observer.getEvents(null).isEmpty());
    }

    @Test
    @DisplayName("isolates logs by session ID and supports per-session and global clear")
    void isolatesAndClearsLogsBySession() {
        GemSpawnedEvent e1 = new GemSpawnedEvent("g1", p(2, 2));
        GemSpawnedEvent e2 = new GemSpawnedEvent("g2", p(3, 3));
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
