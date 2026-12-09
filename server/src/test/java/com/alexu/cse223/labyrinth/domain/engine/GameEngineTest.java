package com.alexu.cse223.labyrinth.domain.engine;

import static com.alexu.cse223.labyrinth.TestDoubles.chase;
import static com.alexu.cse223.labyrinth.TestDoubles.enemy;
import static com.alexu.cse223.labyrinth.TestDoubles.goTo;
import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestDoubles.CapturingContext;
import com.alexu.cse223.labyrinth.TestDoubles.EventLog;
import com.alexu.cse223.labyrinth.TestDoubles.RecordingMechanic;
import com.alexu.cse223.labyrinth.TestDoubles.ScriptedRandom;
import com.alexu.cse223.labyrinth.TestDoubles.SpyStrategy;
import com.alexu.cse223.labyrinth.TestDoubles.StubEntityFactory;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.action.ActionRegistry;
import com.alexu.cse223.labyrinth.domain.action.ActionSpec;
import com.alexu.cse223.labyrinth.domain.action.HeroAction;
import com.alexu.cse223.labyrinth.domain.action.MoveAction;
import com.alexu.cse223.labyrinth.domain.events.EnemyMovedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEndedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEventPublisher;
import com.alexu.cse223.labyrinth.domain.events.GameStartedEvent;
import com.alexu.cse223.labyrinth.domain.events.GemCollectedEvent;
import com.alexu.cse223.labyrinth.domain.events.GemSpawnedEvent;
import com.alexu.cse223.labyrinth.domain.events.HeroMovedEvent;
import com.alexu.cse223.labyrinth.domain.events.LifeLostEvent;
import com.alexu.cse223.labyrinth.domain.events.TeleportedEvent;
import com.alexu.cse223.labyrinth.domain.events.TurnCompletedEvent;
import com.alexu.cse223.labyrinth.domain.model.Cell;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Compass;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.ContactOutcome;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class GameEngineTest {

    private GameEventPublisher publisher;
    private EventLog log;
    private StubEntityFactory factory;
    private GameEngine engine;

    @BeforeEach
    void setUp() {
        publisher = new GameEventPublisher();
        log = new EventLog();
        publisher.subscribe(log);
        factory = new StubEntityFactory();
        engine = new GameEngine(publisher, factory);
    }

    private GameState play(GameState s, Direction... dirs) {
        for (Direction d : dirs) {
            engine.playTurn(s, d);
        }
        return s;
    }

    /** All floor cells occupied: a corridor with the entrance at (1,1) and floor at (2,1) and (3,1) only. */
    private static Maze tinyCorridor() {
        Cell[][] g = TestMazes.arenaGrid(8, 8);
        for (int y = 1; y <= 6; y++) {
            for (int x = 1; x <= 6; x++) {
                TestMazes.put(g, x, y, CellType.WALL);
            }
        }
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        TestMazes.put(g, 2, 1, CellType.FLOOR);
        TestMazes.put(g, 3, 1, CellType.FLOOR);
        TestMazes.put(g, 4, 1, CellType.EXIT);
        return TestMazes.fromGrid("tiny", g);
    }

    // ================================================================== construction and start

    @Nested
    @DisplayName("construction and session start")
    class Construction {

        @Test
        @DisplayName("the engine needs both a publisher and a factory")
        void nullDependenciesRejected() {
            assertThrows(IllegalArgumentException.class, () -> new GameEngine(null, factory));
            assertThrows(IllegalArgumentException.class, () -> new GameEngine(publisher, null));
        }

        @Test
        @DisplayName("initializeSessionEvents publishes GameStarted with the level, start cell, lives and compass")
        void gameStarted() {
            GameState s = TestDoubles.state(TestMazes.arena());
            engine.initializeSessionEvents(s);
            GameStartedEvent e = log.first(GameStartedEvent.class);
            assertEquals("game-1", e.getGameId());
            assertEquals("EASY", e.getLevelId());
            assertEquals(p(1, 1), e.getHeroPosition());
            assertEquals(3, e.getLives());
            double bearing = Compass.computeNearestExitBearing(s.getMaze(), p(1, 1));
            assertEquals(bearing, e.getCompassBearing(), 1e-9);
            assertEquals(Compass.bearingToCardinal(bearing), e.getCompassDirection());
            assertEquals(List.of("GameStarted"), log.types());
        }

        @Test
        @DisplayName("initializeSessionEvents wipes the previous turn's events from the state")
        void startClearsOldEvents() {
            GameState s = TestDoubles.state(TestMazes.arena());
            play(s, Direction.RIGHT);
            assertEquals(2, s.getLastTurnEvents().size());
            engine.initializeSessionEvents(s);
            assertEquals(1, s.getLastTurnEvents().size());
            assertEquals("GameStarted", s.getLastTurnEvents().get(0).getType());
        }

        @Test
        @DisplayName("a new game is IN_PROGRESS with turn 0 and no final score")
        void freshState() {
            GameState s = TestDoubles.state(TestMazes.arena());
            assertEquals(GameStatus.IN_PROGRESS, s.getStatus());
            assertEquals(0, s.getTurnNumber());
            assertNull(s.getFinalScore());
            assertFalse(s.isFinished());
        }
    }

    // ================================================================== legal and illegal moves

    @Nested
    @DisplayName("legal and illegal moves")
    class Moves {

        @Test
        @DisplayName("a legal move relocates the hero, counts one turn and emits HeroMoved then TurnCompleted")
        void legalMove() {
            GameState s = TestDoubles.state(TestMazes.arena());
            GameState result = engine.playTurn(s, Direction.RIGHT);
            assertSame(s, result);
            assertEquals(p(2, 1), s.getHero().getPosition());
            assertEquals(1, s.getTurnNumber());
            assertEquals(List.of("HeroMoved", "TurnCompleted"), log.types());
            HeroMovedEvent moved = log.first(HeroMovedEvent.class);
            assertEquals(p(1, 1), moved.getFrom());
            assertEquals(p(2, 1), moved.getTo());
            assertEquals(Direction.RIGHT, moved.getDirection());
            TurnCompletedEvent done = log.first(TurnCompletedEvent.class);
            assertEquals(1, done.getTurnNumber());
            assertEquals(GameStatus.IN_PROGRESS, done.getStatus());
        }

        @Test
        @DisplayName("each direction moves the hero one cell that way")
        void allDirections() {
            GameState s = TestDoubles.state(TestMazes.arena());
            s.getHero().moveTo(p(4, 4));
            play(s, Direction.UP);
            assertEquals(p(4, 3), s.getHero().getPosition());
            play(s, Direction.DOWN, Direction.DOWN);
            assertEquals(p(4, 5), s.getHero().getPosition());
            play(s, Direction.LEFT);
            assertEquals(p(3, 5), s.getHero().getPosition());
            play(s, Direction.RIGHT, Direction.RIGHT);
            assertEquals(p(5, 5), s.getHero().getPosition());
            assertEquals(6, s.getTurnNumber());
        }

        @Test
        @DisplayName("a move into a wall is rejected: no turn, no events, nothing moves, no random numbers drawn")
        void wallRejected() {
            ScriptedRandom rng = ScriptedRandom.quiet();
            SpyStrategy spy = new SpyStrategy(null);
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 1.0, 3, List.of(enemy("e", 5, 5, spy)), List.of());
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> engine.playTurn(s, Direction.UP));
            assertTrue(ex.getMessage().contains("Illegal move"));
            assertEquals(p(1, 1), s.getHero().getPosition());
            assertEquals(0, s.getTurnNumber());
            assertTrue(s.getLastTurnEvents().isEmpty());
            assertTrue(log.events.isEmpty());
            assertEquals(0, spy.calls);
            assertEquals(0, rng.draws());
        }

        @Test
        @DisplayName("a move off the edge of the grid is rejected too")
        void offGridRejected() {
            GameState s = TestDoubles.state(TestMazes.arena());
            s.getHero().moveTo(p(0, 0));
            assertThrows(IllegalArgumentException.class, () -> engine.playTurn(s, Direction.LEFT));
            assertThrows(IllegalArgumentException.class, () -> engine.playTurn(s, Direction.UP));
            assertEquals(0, s.getTurnNumber());
        }

        @Test
        @DisplayName("moves into a cracked wall or rubble are rejected (solid terrain)")
        void solidTerrainRejected() {
            GameState cracked = TestDoubles.state(TestMazes.arenaWithCrackedWall());
            cracked.getHero().moveTo(p(2, 1));
            assertThrows(IllegalArgumentException.class, () -> engine.playTurn(cracked, Direction.DOWN));
            GameState rubble = TestDoubles.state(TestMazes.arenaWithRubble());
            rubble.getHero().moveTo(p(4, 2));
            assertThrows(IllegalArgumentException.class, () -> engine.playTurn(rubble, Direction.DOWN));
        }

        @Test
        @DisplayName("a rejected move leaves the previous turn's events in place")
        void rejectedMoveKeepsLastEvents() {
            GameState s = TestDoubles.state(TestMazes.arena());
            play(s, Direction.RIGHT);
            List<String> before = s.getLastTurnEvents().stream().map(e -> e.getType()).toList();
            assertThrows(IllegalArgumentException.class, () -> engine.playTurn(s, Direction.UP));
            assertEquals(before, s.getLastTurnEvents().stream().map(e -> e.getType()).toList());
        }

        @Test
        @DisplayName("the events of a turn are replaced by the next turn's, not accumulated")
        void eventsClearedEachTurn() {
            GameState s = TestDoubles.state(TestMazes.arena());
            play(s, Direction.RIGHT);
            play(s, Direction.RIGHT);
            assertEquals(List.of("HeroMoved", "TurnCompleted"),
                         s.getLastTurnEvents().stream().map(e -> e.getType()).toList());
            assertEquals(4, log.events.size(), "the publisher still saw both turns");
        }

        @Test
        @DisplayName("null state or null direction is rejected")
        void nullArguments() {
            GameState s = TestDoubles.state(TestMazes.arena());
            assertThrows(IllegalArgumentException.class, () -> engine.playTurn(null, Direction.UP));
            assertThrows(IllegalArgumentException.class, () -> engine.playTurn(s, null));
            assertEquals(0, s.getTurnNumber());
        }

        @Test
        @DisplayName("stepping back onto the ENTRANCE has no special effect")
        void entranceIsHarmless() {
            GameState s = TestDoubles.state(TestMazes.arena());
            play(s, Direction.RIGHT, Direction.LEFT);
            assertEquals(p(1, 1), s.getHero().getPosition());
            assertEquals(3, s.getHero().getLives());
        }

        @Test
        @DisplayName("the turn counter, events and publisher agree on what happened")
        void publisherAndStateAgree() {
            GameState s = TestDoubles.state(TestMazes.arena());
            play(s, Direction.RIGHT);
            assertEquals(log.events, s.getLastTurnEvents());
        }
    }

    // ================================================================== wells, enemies, loopholes

    @Nested
    @DisplayName("wells, enemy contact and loopholes")
    class Hazards {

        @Test
        @DisplayName("a well costs one life and sends the hero back to the entrance")
        void well() {
            GameState s = TestDoubles.state(TestMazes.arenaWithWell());
            play(s, Direction.RIGHT);
            assertEquals(2, s.getHero().getLives());
            assertEquals(p(1, 1), s.getHero().getPosition());
            assertEquals(GameStatus.IN_PROGRESS, s.getStatus());
            LifeLostEvent e = log.first(LifeLostEvent.class);
            assertEquals(2, e.getCurrentLives());
            assertEquals("WELL", e.getCause());
            assertEquals(p(1, 1), e.getRespawnPosition());
            assertEquals(List.of("HeroMoved", "LifeLost", "TurnCompleted"), log.types());
        }

        @Test
        @DisplayName("walking into an enemy costs one life and returns the hero to the entrance")
        void heroWalksIntoEnemy() {
            GameState s = TestDoubles.state(TestMazes.arena(), enemy("e1", 2, 1));
            play(s, Direction.RIGHT);
            assertEquals(2, s.getHero().getLives());
            assertEquals(p(1, 1), s.getHero().getPosition());
            assertEquals("ENEMY", log.first(LifeLostEvent.class).getCause());
            assertEquals(p(2, 1), s.getEnemies().get(0).getPosition(), "the enemy stays where it was");
        }

        @Test
        @DisplayName("an enemy walking into the hero costs one life, after the enemy move")
        void enemyWalksIntoHero() {
            GameState s = TestDoubles.state(TestMazes.arena(), enemy("e1", 3, 1, chase()));
            play(s, Direction.RIGHT);
            assertEquals(2, s.getHero().getLives());
            assertEquals(p(1, 1), s.getHero().getPosition());
            assertEquals(List.of("HeroMoved", "EnemyMoved", "LifeLost", "TurnCompleted"), log.types());
            assertEquals(p(2, 1), s.getEnemies().get(0).getPosition());
        }

        @Test
        @DisplayName("two enemies on the hero's cell still cost only one life per check")
        void oneLifePerCheck() {
            GameState s = TestDoubles.state(TestMazes.arena(), enemy("a", 2, 1), enemy("b", 2, 1));
            play(s, Direction.RIGHT);
            assertEquals(2, s.getHero().getLives());
            assertEquals(1, log.all(LifeLostEvent.class).size());
        }

        @Test
        @DisplayName("a hero sent back by an enemy does not collect the gem on the cell it was sent from")
        void noGemWhenSentBack() {
            Gem gem = new Gem(p(2, 1));
            GameState s = TestDoubles.state(TestMazes.arena(), new SeededRandomSource(42L), 0.0, 3,
                                            List.of(enemy("e1", 2, 1)), List.of(gem));
            play(s, Direction.RIGHT);
            assertEquals(0, s.getHero().getGemsCollected());
            assertEquals(1, s.getActiveGems().size());
            assertTrue(log.all(GemCollectedEvent.class).isEmpty());
        }

        @Test
        @DisplayName("a loophole teleports the hero to its partner without costing a life")
        void loophole() {
            GameState s = TestDoubles.state(TestMazes.arenaWithLoopholes());
            s.getHero().moveTo(p(3, 2));
            play(s, Direction.DOWN);
            assertEquals(p(6, 6), s.getHero().getPosition());
            assertEquals(3, s.getHero().getLives());
            TeleportedEvent t = log.first(TeleportedEvent.class);
            assertEquals(p(3, 3), t.getFrom());
            assertEquals(p(6, 6), t.getTo());
            assertEquals(List.of("HeroMoved", "TeleportedThroughLoophole", "TurnCompleted"), log.types());
        }

        @Test
        @DisplayName("loopholes work in both directions")
        void loopholeSymmetry() {
            GameState s = TestDoubles.state(TestMazes.arenaWithLoopholes());
            s.getHero().moveTo(p(6, 5));
            play(s, Direction.DOWN);
            assertEquals(p(3, 3), s.getHero().getPosition());
        }

        @Test
        @DisplayName("arriving through a loophole does not trigger the partner again, and stepping off is quiet")
        void loopholeDoesNotRetrigger() {
            GameState s = TestDoubles.state(TestMazes.arenaWithLoopholes());
            s.getHero().moveTo(p(3, 2));
            play(s, Direction.DOWN);
            assertEquals(1, log.all(TeleportedEvent.class).size(), "exactly one teleport in the turn");
            log.clear();
            play(s, Direction.RIGHT);
            assertEquals(p(7, 6), s.getHero().getPosition());
            assertTrue(log.all(TeleportedEvent.class).isEmpty());
        }

        @Test
        @DisplayName("a loophole with no partner is a broken maze: the engine fails loudly")
        void unpairedLoophole() {
            Cell[][] g = TestMazes.arenaGrid(10, 10);
            TestMazes.put(g, 1, 1, CellType.ENTRANCE);
            TestMazes.put(g, 8, 8, CellType.EXIT);
            TestMazes.put(g, 2, 1, CellType.LOOPHOLE);
            GameState s = TestDoubles.state(TestMazes.fromGrid("broken", g));
            IllegalStateException ex = assertThrows(IllegalStateException.class, () -> play(s, Direction.RIGHT));
            assertTrue(ex.getMessage().contains("no paired partner"));
        }
    }

    // ================================================================== gems

    @Nested
    @DisplayName("gems")
    class Gems {

        @Test
        @DisplayName("picking up a gem gives one life, counts the gem, removes it and emits GemCollected")
        void pickUp() {
            GameState s = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3, List.of(),
                                            List.of(new Gem(p(2, 1))));
            play(s, Direction.RIGHT);
            assertEquals(4, s.getHero().getLives());
            assertEquals(1, s.getHero().getGemsCollected());
            assertTrue(s.getActiveGems().isEmpty());
            GemCollectedEvent e = log.first(GemCollectedEvent.class);
            assertEquals(p(2, 1), e.getPosition());
            assertEquals(4, e.getCurrentLives());
            assertEquals(1, e.getTotalGems());
            assertEquals(List.of("HeroMoved", "GemCollected", "TurnCompleted"), log.types());
        }

        @Test
        @DisplayName("lives are capped at 5 but the gem is still collected and counted")
        void lifeCap() {
            GameState s = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3, List.of(),
                                            List.of(new Gem(p(2, 1)), new Gem(p(3, 1))));
            s.getHero().gainLife();
            s.getHero().gainLife();
            play(s, Direction.RIGHT, Direction.RIGHT);
            assertEquals(5, s.getHero().getLives());
            assertEquals(2, s.getHero().getGemsCollected());
            assertEquals(5, log.all(GemCollectedEvent.class).get(1).getCurrentLives());
        }

        @Test
        @DisplayName("only the gem under the hero is taken; the others stay on the board")
        void onlyTheGemUnderTheHero() {
            GameState s = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3, List.of(),
                                            List.of(new Gem(p(2, 1)), new Gem(p(5, 5))));
            play(s, Direction.RIGHT);
            assertEquals(1, s.getActiveGems().size());
            assertEquals(p(5, 5), s.getActiveGems().get(0).getPosition());
        }

        @Test
        @DisplayName("a gem lying on the ENTRANCE is collected when the hero steps back onto it")
        void gemOnEntrance() {
            GameState s = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3, List.of(),
                                            List.of(new Gem(p(1, 1))));
            play(s, Direction.RIGHT, Direction.LEFT);
            assertEquals(1, s.getHero().getGemsCollected());
        }

        @Test
        @DisplayName("a gem is never collected by an enemy walking over it")
        void enemiesIgnoreGems() {
            GameState s = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3,
                                            List.of(enemy("e", 5, 5, goTo(p(6, 5)))), List.of(new Gem(p(6, 5))));
            play(s, Direction.RIGHT);
            assertEquals(1, s.getActiveGems().size());
        }
    }

    // ================================================================== win and loss

    @Nested
    @DisplayName("winning and losing")
    class Endings {

        @Test
        @DisplayName("stepping onto the exit wins; the score reports gems, turns, lives and elapsed time")
        void win() {
            GameState s = TestDoubles.state(TestMazes.arena());
            s.getHero().moveTo(p(7, 8));
            play(s, Direction.RIGHT);
            assertEquals(GameStatus.WON, s.getStatus());
            assertTrue(s.isFinished());
            assertNotNull(s.getFinalScore());
            assertEquals(0, s.getFinalScore().getGemsCollected());
            assertEquals(1, s.getFinalScore().getTurnsTaken());
            assertEquals(3, s.getFinalScore().getLivesRemaining());
            assertTrue(s.getFinalScore().getElapsedTimeMs() >= 1000L);
            assertEquals(List.of("HeroMoved", "TurnCompleted", "GameEnded"), log.types());
            assertEquals(GameStatus.WON, log.first(TurnCompletedEvent.class).getStatus());
            GameEndedEvent ended = log.first(GameEndedEvent.class);
            assertEquals(GameStatus.WON, ended.getResult());
            assertSame(s.getFinalScore(), ended.getScore());
        }

        @Test
        @DisplayName("winning ends the turn at once: enemies do not move and no gem spawns")
        void winStopsTheTurn() {
            ScriptedRandom rng = new ScriptedRandom(new double[] {0.0}, new int[] {0});
            SpyStrategy spy = new SpyStrategy(p(5, 5));
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 1.0, 3, List.of(enemy("e", 4, 4, spy)), List.of());
            s.getHero().moveTo(p(7, 8));
            play(s, Direction.RIGHT);
            assertEquals(0, spy.calls);
            assertEquals(0, rng.draws());
            assertEquals(p(4, 4), s.getEnemies().get(0).getPosition());
        }

        @Test
        @DisplayName("the score counts the gems collected before the win")
        void winScoreCountsGems() {
            GameState s = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3, List.of(),
                                            List.of(new Gem(p(7, 8))));
            s.getHero().moveTo(p(6, 8));
            play(s, Direction.RIGHT, Direction.RIGHT);
            assertEquals(GameStatus.WON, s.getStatus());
            assertEquals(1, s.getFinalScore().getGemsCollected());
            assertEquals(4, s.getFinalScore().getLivesRemaining());
        }

        @Test
        @DisplayName("losing the last life to a well ends the game in LOST")
        void lossByWell() {
            GameState s = TestDoubles.state(TestMazes.arenaWithWell());
            s.getHero().loseLife();
            s.getHero().loseLife();
            play(s, Direction.RIGHT);
            assertEquals(GameStatus.LOST, s.getStatus());
            assertEquals(0, s.getHero().getLives());
            assertEquals(p(1, 1), s.getHero().getPosition());
            assertEquals(List.of("HeroMoved", "LifeLost", "TurnCompleted", "GameEnded"), log.types());
            assertEquals(GameStatus.LOST, log.first(GameEndedEvent.class).getResult());
            assertEquals(0, s.getFinalScore().getLivesRemaining());
        }

        @Test
        @DisplayName("losing the last life to an enemy that walks into the hero ends the game and spawns nothing")
        void lossByEnemyAfterMove() {
            ScriptedRandom rng = new ScriptedRandom(new double[] {0.0}, new int[] {0});
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 1.0, 3, List.of(enemy("e1", 3, 1, chase())), List.of());
            s.getHero().loseLife();
            s.getHero().loseLife();
            play(s, Direction.RIGHT);
            assertEquals(GameStatus.LOST, s.getStatus());
            assertEquals(List.of("HeroMoved", "EnemyMoved", "LifeLost", "TurnCompleted", "GameEnded"), log.types());
            assertEquals(0, rng.draws(), "no gem roll after the game ended");
        }

        @Test
        @DisplayName("losing the last life by walking into an enemy ends the game before enemies move")
        void lossByWalkingIntoEnemy() {
            SpyStrategy spy = new SpyStrategy(p(6, 6));
            GameState s = TestDoubles.state(TestMazes.arena(), enemy("e1", 2, 1, spy));
            s.getHero().loseLife();
            s.getHero().loseLife();
            play(s, Direction.RIGHT);
            assertEquals(GameStatus.LOST, s.getStatus());
            assertEquals(0, spy.calls);
        }

        @Test
        @DisplayName("a finished game accepts no further moves, and the refusal changes nothing")
        void noMovesAfterEnd() {
            GameState won = TestDoubles.state(TestMazes.arena());
            won.getHero().moveTo(p(7, 8));
            play(won, Direction.RIGHT);
            int turn = won.getTurnNumber();
            int events = log.events.size();
            IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> engine.playTurn(won, Direction.LEFT));
            assertTrue(ex.getMessage().contains("WON"));
            assertEquals(turn, won.getTurnNumber());
            assertEquals(events, log.events.size());
            assertEquals(p(8, 8), won.getHero().getPosition());

            GameState lost = TestDoubles.state(TestMazes.arenaWithWell());
            lost.getHero().loseLife();
            lost.getHero().loseLife();
            play(lost, Direction.RIGHT);
            assertThrows(IllegalStateException.class, () -> engine.playTurn(lost, Direction.DOWN));
            assertThrows(IllegalStateException.class,
                         () -> engine.playAction(lost, new ActionSpec("MOVE", Direction.DOWN)));
        }

        @Test
        @DisplayName("the finished check comes before the argument check")
        void finishedBeforeDirectionCheck() {
            GameState s = TestDoubles.state(TestMazes.arena());
            s.setStatus(GameStatus.WON);
            assertThrows(IllegalStateException.class, () -> engine.playTurn(s, null));
        }
    }

    // ================================================================== enemies

    @Nested
    @DisplayName("enemy movement")
    class Enemies {

        @Test
        @DisplayName("every enemy moves once per turn and EnemyMoved is emitted only for those that actually moved")
        void enemiesMove() {
            GameState s = TestDoubles.state(TestMazes.arena(), enemy("mover", 5, 5, goTo(p(5, 6))), enemy("sleeper", 7, 7));
            play(s, Direction.RIGHT);
            assertEquals(p(5, 6), s.getEnemies().get(0).getPosition());
            assertEquals(p(7, 7), s.getEnemies().get(1).getPosition());
            List<EnemyMovedEvent> moved = log.all(EnemyMovedEvent.class);
            assertEquals(1, moved.size());
            assertEquals("mover", moved.get(0).getEnemyId());
            assertEquals(p(5, 5), moved.get(0).getFrom());
            assertEquals(p(5, 6), moved.get(0).getTo());
        }

        @Test
        @DisplayName("strategies receive the hero's NEW position, the session maze and the session RNG")
        void strategyArguments() {
            SpyStrategy spy = new SpyStrategy(null);
            ScriptedRandom rng = ScriptedRandom.quiet();
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.0, 3, List.of(enemy("e", 5, 5, spy)), List.of());
            play(s, Direction.RIGHT);
            assertEquals(1, spy.calls);
            assertEquals(p(2, 1), spy.heroSeen);
            assertSame(s.getMaze(), spy.mazeSeen);
            assertSame(rng, spy.rngSeen);
        }

        @Test
        @DisplayName("enemies move one after another: the second sees where the first ended up, not where it started")
        void sequentialMovement() {
            SpyStrategy first = new SpyStrategy(p(4, 4));
            SpyStrategy second = new SpyStrategy(null);
            GameState s = TestDoubles.state(TestMazes.arena(), enemy("a", 3, 3, first), enemy("b", 6, 6, second));
            play(s, Direction.RIGHT);
            assertEquals(List.of(p(6, 6)), first.othersSeen.get(0));
            assertEquals(List.of(p(4, 4)), second.othersSeen.get(0));
        }

        @Test
        @DisplayName("an enemy that cannot move simply stays, with no event")
        void boxedInEnemy() {
            GameState s = TestDoubles.state(TestMazes.arena(), enemy("e", 5, 5));
            play(s, Direction.RIGHT);
            assertTrue(log.all(EnemyMovedEvent.class).isEmpty());
        }

        @Test
        @DisplayName("the engine passes along whatever strategy the enemy has, including one swapped at run time")
        void strategySwappedAtRuntime() {
            Enemy e = enemy("e", 5, 5);
            GameState s = TestDoubles.state(TestMazes.arena(), e);
            play(s, Direction.RIGHT);
            assertEquals(p(5, 5), e.getPosition());
            e.setStrategy(goTo(p(5, 6)));
            play(s, Direction.RIGHT);
            assertEquals(p(5, 6), e.getPosition());
        }

        @Test
        @DisplayName("a staggered enemy skips its move, spends one stagger turn, then moves again")
        void staggeredEnemy() {
            SpyStrategy spy = new SpyStrategy(p(5, 6));
            Enemy e = enemy("e", 5, 5, spy);
            e.stagger(1);
            GameState s = TestDoubles.state(TestMazes.arena(), e);
            play(s, Direction.RIGHT);
            assertEquals(0, spy.calls);
            assertEquals(p(5, 5), e.getPosition());
            assertEquals(0, e.getStaggered());
            play(s, Direction.RIGHT);
            assertEquals(1, spy.calls);
            assertEquals(p(5, 6), e.getPosition());
        }
    }

    // ================================================================== gem spawning and randomness

    @Nested
    @DisplayName("gem spawning and the random source")
    class Spawning {

        @Test
        @DisplayName("a successful roll draws one double, then one int bounded by the free floor cells, and spawns there")
        void spawnDrawOrder() {
            ScriptedRandom rng = new ScriptedRandom(new double[] {0.0}, new int[] {0});
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.15, 3, List.of(), List.of());
            play(s, Direction.RIGHT);
            assertEquals(List.of("D", "I"), rng.order);
            assertEquals(List.of(61), rng.bounds, "62 floor cells minus the one under the hero");
            assertEquals(List.of(p(3, 1)), factory.gemsCreated, "first free cell in row-major order");
            assertEquals(1, s.getActiveGems().size());
            assertEquals(p(3, 1), log.first(GemSpawnedEvent.class).getPosition());
            assertEquals(List.of("HeroMoved", "GemSpawned", "TurnCompleted"), log.types());
        }

        @Test
        @DisplayName("the scripted index chooses the cell: index 2 gives the third free cell")
        void spawnIndex() {
            ScriptedRandom rng = new ScriptedRandom(new double[] {0.0}, new int[] {2});
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.15, 3, List.of(), List.of());
            play(s, Direction.RIGHT);
            assertEquals(List.of(p(5, 1)), factory.gemsCreated);
        }

        @Test
        @DisplayName("a failed roll (value at or above p) draws only the double and spawns nothing")
        void failedRoll() {
            ScriptedRandom rng = new ScriptedRandom(new double[] {0.15}, new int[0]);
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.15, 3, List.of(), List.of());
            play(s, Direction.RIGHT);
            assertEquals(List.of("D"), rng.order);
            assertTrue(s.getActiveGems().isEmpty());
        }

        @Test
        @DisplayName("a roll just below p succeeds")
        void rollJustBelowP() {
            ScriptedRandom rng = new ScriptedRandom(new double[] {0.1499}, new int[] {0});
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.15, 3, List.of(), List.of());
            play(s, Direction.RIGHT);
            assertEquals(1, s.getActiveGems().size());
        }

        @Test
        @DisplayName("with the board at the gem cap the engine does not even roll")
        void capMeansNoRoll() {
            ScriptedRandom rng = new ScriptedRandom(new double[] {0.0}, new int[] {0});
            List<Gem> three = List.of(new Gem(p(5, 5)), new Gem(p(6, 5)), new Gem(p(7, 5)));
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 1.0, 3, List.of(), three);
            play(s, Direction.RIGHT);
            assertEquals(0, rng.draws());
            assertEquals(3, s.getActiveGems().size());
        }

        @Test
        @DisplayName("with p = 1 gems keep appearing until the cap, then stop")
        void fillsToCap() {
            GameState s = TestDoubles.state(TestMazes.arena(), new SeededRandomSource(5L), 1.0, 3, List.of(), List.of());
            play(s, Direction.RIGHT, Direction.LEFT, Direction.RIGHT, Direction.LEFT, Direction.RIGHT, Direction.LEFT);
            assertEquals(3, s.getActiveGems().size());
            assertEquals(3, factory.gemsCreated.size());
        }

        @Test
        @DisplayName("with p = 0 nothing ever spawns, but the roll is still drawn every turn")
        void zeroProbability() {
            ScriptedRandom rng = ScriptedRandom.quiet();
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.0, 3, List.of(), List.of());
            play(s, Direction.RIGHT, Direction.LEFT, Direction.RIGHT);
            assertTrue(s.getActiveGems().isEmpty());
            assertEquals(3, rng.doubleCalls);
            assertEquals(0, rng.intCalls);
        }

        @Test
        @DisplayName("gems appear only on free FLOOR cells: never under the hero, an enemy or another gem")
        void spawnCellsAreFree() {
            List<Enemy> enemies = List.of(enemy("a", 4, 4), enemy("b", 6, 3), enemy("c", 2, 7));
            GameState s = TestDoubles.state(TestMazes.arenaWithWell(), new SeededRandomSource(9L), 1.0, 40, enemies, List.of());
            Set<Position> seen = new HashSet<>();
            for (int i = 0; i < 30; i++) {
                int before = factory.gemsCreated.size();
                play(s, i % 2 == 0 ? Direction.DOWN : Direction.UP);
                if (factory.gemsCreated.size() > before) {
                    Position spawned = factory.gemsCreated.get(factory.gemsCreated.size() - 1);
                    assertEquals(CellType.FLOOR, s.getMaze().getCell(spawned).getType());
                    assertNotEquals(s.getHero().getPosition(), spawned);
                    assertTrue(seen.add(spawned), "duplicate gem cell " + spawned);
                    for (Enemy e : s.getEnemies()) {
                        assertNotEquals(e.getPosition(), spawned);
                    }
                }
            }
            assertTrue(seen.size() >= 20);
        }

        @Test
        @DisplayName("when every floor cell is taken a successful roll spawns nothing and draws no index")
        void noFreeCell() {
            ScriptedRandom rng = new ScriptedRandom(new double[] {0.0}, new int[] {0});
            GameState s = TestDoubles.state(tinyCorridor(), rng, 1.0, 3, List.of(enemy("e", 3, 1)), List.of());
            play(s, Direction.RIGHT);
            assertEquals(List.of("D"), rng.order);
            assertTrue(s.getActiveGems().isEmpty());
            assertTrue(log.all(GemSpawnedEvent.class).isEmpty());
        }

        @Test
        @DisplayName("the same seed replays a whole game identically; a different seed does not")
        void determinism() {
            String a = transcript(77L);
            assertEquals(a, transcript(77L));
            assertNotEquals(a, transcript(78L));
        }

        private String transcript(long seed) {
            EventLog local = new EventLog();
            GameEventPublisher pub = new GameEventPublisher();
            pub.subscribe(local);
            GameEngine eng = new GameEngine(pub, new StubEntityFactory());
            List<Enemy> enemies = List.of(enemy("a", 4, 4, TestDoubles.randomWalk()),
                                          enemy("b", 7, 2, TestDoubles.randomWalk()),
                                          enemy("c", 2, 7, TestDoubles.randomWalk()));
            GameState s = TestDoubles.state(TestMazes.arenaWithLoopholes(), new SeededRandomSource(seed), 0.35, 3, enemies, List.of());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 80 && !s.isFinished(); i++) {
                Direction d = Direction.values()[(i * 7 + i / 3) % 4];
                try {
                    eng.playTurn(s, d);
                } catch (IllegalArgumentException illegal) {
                    sb.append("X");
                    continue;
                }
                sb.append(s.getHero().getPosition()).append(s.getHero().getLives());
                s.getEnemies().forEach(e -> sb.append(e.getPosition()));
                s.getActiveGems().forEach(g -> sb.append("g").append(g.getPosition()));
                s.getLastTurnEvents().forEach(e -> sb.append(e.getType().charAt(0)));
            }
            return sb.toString();
        }
    }

    // ================================================================== observers

    @Nested
    @DisplayName("observers")
    class Observers {

        @Test
        @DisplayName("an observer that subscribes after the engine was built still receives every event type")
        void everyEventTypeIsDelivered() {
            // GameStarted
            engine.initializeSessionEvents(TestDoubles.state(TestMazes.arena()));
            // HeroMoved, EnemyMoved, GemSpawned, TurnCompleted
            GameState walk = TestDoubles.state(TestMazes.arena(), new ScriptedRandom(new double[] {0.0}, new int[] {0}), 1.0, 3,
                                               List.of(enemy("e", 6, 6, goTo(p(6, 7)))), List.of());
            play(walk, Direction.RIGHT);
            // GemCollected
            GameState gem = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3, List.of(), List.of(new Gem(p(2, 1))));
            play(gem, Direction.RIGHT);
            // LifeLost (well)
            play(TestDoubles.state(TestMazes.arenaWithWell()), Direction.RIGHT);
            // TeleportedThroughLoophole
            GameState hole = TestDoubles.state(TestMazes.arenaWithLoopholes());
            hole.getHero().moveTo(p(3, 2));
            play(hole, Direction.DOWN);
            // GameEnded
            GameState win = TestDoubles.state(TestMazes.arena());
            win.getHero().moveTo(p(7, 8));
            play(win, Direction.RIGHT);

            Set<String> expected = Set.of("GameStarted", "HeroMoved", "LifeLost", "GemCollected",
                "TeleportedThroughLoophole", "EnemyMoved", "GemSpawned", "TurnCompleted", "GameEnded");
            assertEquals(expected, new HashSet<>(log.types()));
        }

        @Test
        @DisplayName("an observer added later needs no change to the engine and sees only later events")
        void lateObserver() {
            GameState s = TestDoubles.state(TestMazes.arena());
            play(s, Direction.RIGHT);
            EventLog late = new EventLog();
            publisher.subscribe(late);
            play(s, Direction.RIGHT);
            assertEquals(List.of("HeroMoved", "TurnCompleted"), late.types());
        }

        @Test
        @DisplayName("the events inside one turn arrive in rule order: move, effects, enemies, spawn, turn end")
        void eventOrderWithinATurn() {
            ScriptedRandom rng = new ScriptedRandom(new double[] {0.0}, new int[] {0});
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 1.0, 3, List.of(enemy("e", 6, 6, goTo(p(6, 7)))),
                                            List.of(new Gem(p(2, 1))));
            play(s, Direction.RIGHT);
            assertEquals(List.of("HeroMoved", "GemCollected", "EnemyMoved", "GemSpawned", "TurnCompleted"), log.types());
        }
    }

    // ================================================================== actions, rules and hooks

    @Nested
    @DisplayName("actions, rule sets and mechanic hooks")
    class Rules {

        private GameState depthsState(List<String> hookLog, Enemy... enemies) {
            GameState s = TestDoubles.state(TestMazes.arenaWithWell(), enemies);
            s.setRules(TestDoubles.depthsRules(new RecordingMechanic(hookLog)));
            return s;
        }

        private HeroAction waitAction() {
            return new HeroAction() {
                @Override
                public String type() {
                    return "WAIT";
                }

                @Override
                public void validate(GameState state) {
                }

                @Override
                public Optional<Position> execute(GameState state, com.alexu.cse223.labyrinth.domain.rules.TurnContext ctx) {
                    return Optional.empty();
                }
            };
        }

        private GameState stateWithWait(List<String> hookLog, Enemy... enemies) {
            GameState s = TestDoubles.state(TestMazes.arena(), enemies);
            DepthsConfig cfg = TestDoubles.CFG;
            s.setRules(new RuleSet(RuleSet.DEPTHS, ActionRegistry.depths(cfg).register("WAIT", spec -> waitAction()),
                                   (st, e, c) -> ContactOutcome.HERO_HIT, List.of(new RecordingMechanic(hookLog)), cfg));
            return s;
        }

        @Test
        @DisplayName("playTurn is exactly a MOVE action: both give the same state and the same events")
        void playTurnEqualsMoveAction() {
            GameState a = TestDoubles.state(TestMazes.arenaWithLoopholes(), new SeededRandomSource(3L), 0.5, 3,
                                            List.of(enemy("e", 5, 5, TestDoubles.randomWalk())), List.of());
            GameState b = TestDoubles.state(TestMazes.arenaWithLoopholes(), new SeededRandomSource(3L), 0.5, 3,
                                            List.of(enemy("e", 5, 5, TestDoubles.randomWalk())), List.of());
            for (Direction d : new Direction[] {Direction.RIGHT, Direction.DOWN, Direction.DOWN, Direction.RIGHT}) {
                engine.playTurn(a, d);
                engine.playAction(b, new ActionSpec("MOVE", d));
                assertEquals(a.getHero().getPosition(), b.getHero().getPosition());
                assertEquals(a.getLastTurnEvents().stream().map(e -> e.getType()).toList(),
                             b.getLastTurnEvents().stream().map(e -> e.getType()).toList());
            }
        }

        @Test
        @DisplayName("playAction rejects a null state or a null spec")
        void nullArguments() {
            GameState s = TestDoubles.state(TestMazes.arena());
            assertThrows(IllegalArgumentException.class, () -> engine.playAction(null, new ActionSpec("MOVE", Direction.UP)));
            assertThrows(IllegalArgumentException.class, () -> engine.playAction(s, null));
        }

        @Test
        @DisplayName("an action the rule set does not offer is rejected without costing a turn (CLASSIC has MOVE only)")
        void classicOffersMoveOnly() {
            GameState s = TestDoubles.state(TestMazes.arena());
            for (String type : List.of("DASH", "STRIKE", "PARRY", "FOCUS", "FIRE", "NONSENSE")) {
                IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> engine.playAction(s, new ActionSpec(type, Direction.RIGHT)), type);
                assertTrue(ex.getMessage().contains("Unknown or disabled action"));
            }
            assertEquals(0, s.getTurnNumber());
            assertTrue(log.events.isEmpty());
        }

        @Test
        @DisplayName("hooks fire in order for a normal move: turn start, hero landed, turn end")
        void hookOrder() {
            List<String> hooks = new ArrayList<>();
            GameState s = depthsState(hooks);
            s.getHero().moveTo(p(4, 4));
            engine.playAction(s, new ActionSpec("MOVE", Direction.RIGHT));
            assertEquals(List.of("start", "landed", "end"), hooks);
        }

        @Test
        @DisplayName("an action that does not move the hero never fires onHeroLanded")
        void noLandedWithoutMovement() {
            List<String> hooks = new ArrayList<>();
            GameState s = stateWithWait(hooks);
            engine.playAction(s, new ActionSpec("WAIT", null));
            assertEquals(List.of("start", "end"), hooks);
            assertEquals(1, s.getTurnNumber());
        }

        @Test
        @DisplayName("an illegal action never starts a turn: no hooks, no turn, no events")
        void illegalActionFiresNothing() {
            List<String> hooks = new ArrayList<>();
            GameState s = depthsState(hooks);
            assertThrows(IllegalArgumentException.class, () -> engine.playAction(s, new ActionSpec("MOVE", Direction.UP)));
            assertThrows(IllegalArgumentException.class, () -> engine.playAction(s, new ActionSpec("FIRE", null)));
            assertTrue(hooks.isEmpty());
            assertEquals(0, s.getTurnNumber());
            assertTrue(s.getLastTurnEvents().isEmpty());
        }

        @Test
        @DisplayName("onLifeLost fires with the cause, before onHeroLanded, and onGemCollected fires on a pick-up")
        void lifeAndGemHooks() {
            List<String> hooks = new ArrayList<>();
            GameState s = depthsState(hooks);
            engine.playAction(s, new ActionSpec("MOVE", Direction.RIGHT));   // the well at (2,1)
            assertEquals(List.of("start", "life:WELL", "landed", "end"), hooks);

            List<String> gemHooks = new ArrayList<>();
            GameState g = TestDoubles.state(TestMazes.arena(), ScriptedRandom.quiet(), 0.0, 3, List.of(), List.of(new Gem(p(2, 1))));
            g.setRules(TestDoubles.depthsRules(new RecordingMechanic(gemHooks)));
            engine.playAction(g, new ActionSpec("MOVE", Direction.RIGHT));
            assertEquals(List.of("start", "gem", "landed", "end"), gemHooks);

            List<String> enemyHooks = new ArrayList<>();
            GameState h = TestDoubles.state(TestMazes.arena(), enemy("e", 3, 1, chase()));
            h.setRules(TestDoubles.depthsRules(new RecordingMechanic(enemyHooks)));
            engine.playAction(h, new ActionSpec("MOVE", Direction.RIGHT));
            assertEquals(List.of("start", "landed", "life:ENEMY", "end"), enemyHooks);
        }

        @Test
        @DisplayName("onTurnEnd is skipped when the game ends earlier in the turn")
        void endHookSkippedWhenGameEnds() {
            List<String> win = new ArrayList<>();
            GameState w = TestDoubles.state(TestMazes.arena());
            w.setRules(TestDoubles.depthsRules(new RecordingMechanic(win)));
            w.getHero().moveTo(p(7, 8));
            engine.playAction(w, new ActionSpec("MOVE", Direction.RIGHT));
            assertEquals(List.of("start"), win);

            List<String> dead = new ArrayList<>();
            GameState d = TestDoubles.state(TestMazes.arena(), enemy("e", 3, 1, chase()));
            d.setRules(TestDoubles.depthsRules(new RecordingMechanic(dead)));
            d.getHero().loseLife();
            d.getHero().loseLife();
            engine.playAction(d, new ActionSpec("MOVE", Direction.RIGHT));
            assertEquals(GameStatus.LOST, d.getStatus());
            assertEquals(List.of("start", "landed", "life:ENEMY"), dead);
        }

        @Test
        @DisplayName("a mechanic's context emits to both the state and the observers, and hands out the session RNG")
        void contextIsWiredToTheSession() {
            ScriptedRandom rng = ScriptedRandom.quiet();
            List<Object> seen = new ArrayList<>();
            TurnMechanic probe = new TurnMechanic() {
                @Override
                public String id() {
                    return "probe";
                }

                @Override
                public void onTurnEnd(GameState s, com.alexu.cse223.labyrinth.domain.rules.TurnContext c) {
                    seen.add(c.rng());
                    c.emit(new GemSpawnedEvent(s.getGameId(), p(9, 9)));
                }
            };
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.0, 3, List.of(), List.of());
            s.setRules(TestDoubles.depthsRules(probe));
            engine.playAction(s, new ActionSpec("MOVE", Direction.RIGHT));
            assertSame(rng, seen.get(0));
            assertTrue(log.types().contains("GemSpawned"));
            assertTrue(s.getLastTurnEvents().stream().anyMatch(e -> e instanceof GemSpawnedEvent));
        }

        @Test
        @DisplayName("a mechanic can cost the last life through the context: the game ends, no HeroStatus, no spawn")
        void mechanicEndsTheGame() {
            ScriptedRandom rng = new ScriptedRandom(new double[] {0.0}, new int[] {0});
            TurnMechanic killer = new TurnMechanic() {
                @Override
                public String id() {
                    return "killer";
                }

                @Override
                public void onTurnEnd(GameState s, com.alexu.cse223.labyrinth.domain.rules.TurnContext c) {
                    c.loseLife("CAVE_IN");
                }
            };
            GameState s = TestDoubles.state(TestMazes.arena(), rng, 1.0, 3, List.of(), List.of());
            s.setRules(TestDoubles.depthsRules(killer));
            s.getHero().loseLife();
            s.getHero().loseLife();
            engine.playAction(s, new ActionSpec("MOVE", Direction.RIGHT));
            assertEquals(GameStatus.LOST, s.getStatus());
            assertEquals("CAVE_IN", log.first(LifeLostEvent.class).getCause());
            assertFalse(log.types().contains("HeroStatus"));
            assertEquals(0, rng.draws());
            assertEquals("GameEnded", log.types().get(log.types().size() - 1));
        }

        @Test
        @DisplayName("a DEPTHS turn ends with HeroStatus then TurnCompleted; CLASSIC never emits HeroStatus")
        void heroStatusOnlyInDepths() {
            GameState d = TestDoubles.state(TestMazes.arena());
            d.setRules(TestDoubles.depthsRules());
            engine.playAction(d, new ActionSpec("MOVE", Direction.RIGHT));
            List<String> t = log.types();
            assertEquals(List.of("HeroMoved", "HeroStatus", "TurnCompleted"), t);

            log.clear();
            engine.playTurn(TestDoubles.state(TestMazes.arena()), Direction.RIGHT);
            assertFalse(log.types().contains("HeroStatus"));
        }

        @Test
        @DisplayName("the DEPTHS turn that wins the game emits no HeroStatus")
        void noHeroStatusOnTheWinningTurn() {
            GameState d = TestDoubles.state(TestMazes.arena());
            d.setRules(TestDoubles.depthsRules());
            d.getHero().moveTo(p(7, 8));
            engine.playAction(d, new ActionSpec("MOVE", Direction.RIGHT));
            assertFalse(log.types().contains("HeroStatus"));
        }

        @Test
        @DisplayName("the rule set's contact resolver decides what contact does")
        void customContactResolver() {
            for (ContactOutcome outcome : ContactOutcome.values()) {
                GameState s = TestDoubles.state(TestMazes.arena(), enemy("e", 2, 1));
                s.setRules(new RuleSet(RuleSet.CLASSIC, ActionRegistry.classic(), (st, e, c) -> outcome,
                                       List.of(), TestDoubles.CFG));
                EventLog local = new EventLog();
                GameEventPublisher pub = new GameEventPublisher();
                pub.subscribe(local);
                new GameEngine(pub, factory).playTurn(s, Direction.RIGHT);
                boolean hit = outcome == ContactOutcome.HERO_HIT;
                assertEquals(hit ? 2 : 3, s.getHero().getLives(), outcome.name());
                assertEquals(hit, local.types().contains("LifeLost"), outcome.name());
            }
        }

        @Test
        @DisplayName("a resolver that removes enemies during contact does not break the engine's iteration")
        void resolverMayRemoveEnemies() {
            GameState s = TestDoubles.state(TestMazes.arena(), enemy("a", 2, 1), enemy("b", 2, 1));
            s.setRules(TestDoubles.depthsRules());
            s.getHero().addEffect(Effects.SUN_BLESSED, 5);
            engine.playAction(s, new ActionSpec("MOVE", Direction.RIGHT));
            assertTrue(s.getEnemies().isEmpty());
            assertEquals(2, s.getRespawns().size());
            assertEquals(3, s.getHero().getLives());
        }

        @Test
        @DisplayName("the CLASSIC rule set is the default and offers exactly MOVE")
        void classicIsTheDefault() {
            GameState s = TestDoubles.state(TestMazes.arena());
            assertEquals(RuleSet.CLASSIC, s.getRules().id());
            assertEquals(List.of("MOVE"), new ArrayList<>(s.getRules().actions().types()));
            assertTrue(s.getRules().actions().create(new ActionSpec("move", Direction.UP)) instanceof MoveAction);
        }
    }

    // ================================================================== compass in events

    @Test
    @DisplayName("HeroMoved and TurnCompleted carry the compass bearing and its cardinal label for the hero's cell")
    void compassIsInTheEvents() {
        GameState s = TestDoubles.state(TestMazes.wallBetween());
        engine.playTurn(s, Direction.DOWN);
        HeroMovedEvent moved = log.first(HeroMovedEvent.class);
        double expected = Compass.computeNearestExitBearing(s.getMaze(), p(1, 2));
        assertEquals(expected, moved.getCompassBearing(), 1e-9);
        assertEquals(Compass.bearingToCardinal(expected), moved.getCompassDirection());
        TurnCompletedEvent done = log.first(TurnCompletedEvent.class);
        assertEquals(expected, done.getCompassBearing(), 1e-9);
        assertEquals("S", done.getCompassDirection());
    }
}
