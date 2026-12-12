package com.alexu.cse223.labyrinth.domain.engine;

import static com.alexu.cse223.labyrinth.TestDoubles.enemy;
import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.action.ActionRegistry;
import com.alexu.cse223.labyrinth.domain.action.ActionSpec;
import com.alexu.cse223.labyrinth.domain.action.HeroAction;
import com.alexu.cse223.labyrinth.domain.creation.EntityFactory;
import com.alexu.cse223.labyrinth.domain.events.EnemyMovedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEndedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEventListener;
import com.alexu.cse223.labyrinth.domain.events.GameEventPublisher;
import com.alexu.cse223.labyrinth.domain.events.GemSpawnedEvent;
import com.alexu.cse223.labyrinth.domain.events.HeroMovedEvent;
import com.alexu.cse223.labyrinth.domain.events.LifeLostEvent;
import com.alexu.cse223.labyrinth.domain.events.TurnCompletedEvent;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.ContactOutcome;
import com.alexu.cse223.labyrinth.domain.rules.ContactResolver;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;
import com.alexu.cse223.labyrinth.domain.strategy.EnemyMovementStrategy;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

/**
 * Interaction tests for {@link GameEngine} with Mockito mocks as its collaborators: the observers
 * ({@link GameEventListener}), the creation factory, the enemy strategies, the random source, the rule-set
 * pieces (mechanics, contact resolver, actions). The real {@link GameEventPublisher} and {@link GameEngine} are
 * used, so these tests also prove the Observer wiring. State assertions live in {@code GameEngineTest}; here the
 * point is WHO is called, WHEN, in WHAT ORDER and with WHAT arguments.
 */
class GameEngineMockitoTest {

    private GameEventListener listener;
    private EntityFactory factory;
    private GameEventPublisher publisher;
    private GameEngine engine;

    @BeforeEach
    void setUp() {
        listener = mock(GameEventListener.class);
        factory = mock(EntityFactory.class);
        when(factory.createGem(any(Position.class))).thenAnswer(inv -> new Gem(inv.<Position>getArgument(0)));
        publisher = new GameEventPublisher();
        publisher.subscribe(listener);
        engine = new GameEngine(publisher, factory);
    }

    /** Matches any event of the given class; for use inside verify(...) calls on the listener. */
    private static GameEvent ofType(Class<? extends GameEvent> type) {
        return argThat(e -> type.isInstance(e));
    }

    private static RuleSet depthsWith(TurnMechanic... mechanics) {
        return TestDoubles.depthsRules(mechanics);
    }

    // ================================================================== observers

    @Test
    @DisplayName("a mock observer is told HeroMoved then TurnCompleted, in that order, and nothing else")
    void observerGetsTheTurnInOrder() {
        GameState s = TestDoubles.state(TestMazes.arena());
        engine.playTurn(s, Direction.RIGHT);

        InOrder order = inOrder(listener);
        order.verify(listener).onEvent(ofType(HeroMovedEvent.class));
        order.verify(listener).onEvent(ofType(TurnCompletedEvent.class));
        verifyNoMoreInteractions(listener);
    }

    @Test
    @DisplayName("the exact event objects reach the observer: a captor sees the HeroMoved payload")
    void captorSeesTheEvents() {
        GameState s = TestDoubles.state(TestMazes.arena());
        engine.playTurn(s, Direction.RIGHT);

        ArgumentCaptor<GameEvent> captor = ArgumentCaptor.forClass(GameEvent.class);
        verify(listener, times(2)).onEvent(captor.capture());
        HeroMovedEvent moved = (HeroMovedEvent) captor.getAllValues().get(0);
        assertEquals(p(1, 1), moved.getFrom());
        assertEquals(p(2, 1), moved.getTo());
        assertEquals(Direction.RIGHT, moved.getDirection());
        assertSame(captor.getAllValues().get(1), s.getLastTurnEvents().get(1));
    }

    @Test
    @DisplayName("every subscribed observer is told every event; adding one needs no change to the engine")
    void everyObserverIsTold() {
        GameEventListener second = mock(GameEventListener.class);
        publisher.subscribe(second);
        engine.playTurn(TestDoubles.state(TestMazes.arena()), Direction.RIGHT);

        verify(listener, times(2)).onEvent(any(GameEvent.class));
        verify(second, times(2)).onEvent(any(GameEvent.class));
    }

    @Test
    @DisplayName("an observer that unsubscribes hears nothing from later turns")
    void unsubscribedObserverIsSilent() {
        GameState s = TestDoubles.state(TestMazes.arena());
        engine.playTurn(s, Direction.RIGHT);
        publisher.unsubscribe(listener);
        engine.playTurn(s, Direction.RIGHT);

        verify(listener, times(2)).onEvent(any(GameEvent.class));
        verifyNoMoreInteractions(listener);
    }

    @Test
    @DisplayName("a rejected move notifies nobody and asks nothing of the factory or the random source")
    void rejectedMoveTouchesNoCollaborator() {
        RandomSource rng = mock(RandomSource.class);
        GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.5, 3, List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> engine.playTurn(s, Direction.UP));

        verifyNoMoreInteractions(listener);
        verifyNoMoreInteractions(factory);
        verifyNoMoreInteractions(rng);
    }

    @Test
    @DisplayName("a game that ends delivers GameEnded to the observer exactly once")
    void gameEndedDeliveredOnce() {
        GameState s = TestDoubles.state(TestMazes.arena());
        s.getHero().moveTo(p(7, 8));
        engine.playTurn(s, Direction.RIGHT);

        verify(listener, times(1)).onEvent(ofType(GameEndedEvent.class));
        InOrder order = inOrder(listener);
        order.verify(listener).onEvent(ofType(HeroMovedEvent.class));
        order.verify(listener).onEvent(ofType(TurnCompletedEvent.class));
        order.verify(listener).onEvent(ofType(GameEndedEvent.class));
    }

    // ================================================================== factory and random source

    @Test
    @DisplayName("a successful gem roll draws the double, then one index over the free cells, then asks the factory once")
    void gemSpawnCallsTheFactoryOnce() {
        RandomSource rng = mock(RandomSource.class);
        when(rng.nextDouble()).thenReturn(0.0);
        when(rng.nextInt(61)).thenReturn(0);
        GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.15, 3, List.of(), List.of());
        engine.playTurn(s, Direction.RIGHT);

        InOrder draws = inOrder(rng);
        draws.verify(rng).nextDouble();
        draws.verify(rng).nextInt(61);
        verifyNoMoreInteractions(rng);

        ArgumentCaptor<Position> where = ArgumentCaptor.forClass(Position.class);
        verify(factory, times(1)).createGem(where.capture());
        assertEquals(p(3, 1), where.getValue());
        verify(listener).onEvent(ofType(GemSpawnedEvent.class));
        assertEquals(1, s.getActiveGems().size());
    }

    @Test
    @DisplayName("a failed roll draws only the double and never calls the factory")
    void failedRollSkipsTheFactory() {
        RandomSource rng = mock(RandomSource.class);
        when(rng.nextDouble()).thenReturn(0.99);
        GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.15, 3, List.of(), List.of());
        engine.playTurn(s, Direction.RIGHT);

        verify(rng, times(1)).nextDouble();
        verify(rng, never()).nextInt(anyInt());
        verify(factory, never()).createGem(any(Position.class));
        verify(listener, never()).onEvent(ofType(GemSpawnedEvent.class));
    }

    @Test
    @DisplayName("with the board at the gem cap the engine does not even roll")
    void capMeansNoRollAndNoFactoryCall() {
        RandomSource rng = mock(RandomSource.class);
        List<Gem> three = List.of(new Gem(p(5, 5)), new Gem(p(6, 5)), new Gem(p(7, 5)));
        GameState s = TestDoubles.state(TestMazes.arena(), rng, 1.0, 3, List.of(), three);
        engine.playTurn(s, Direction.RIGHT);

        verifyNoMoreInteractions(rng);
        verifyNoMoreInteractions(factory);
    }

    // ================================================================== enemy strategies

    @Test
    @DisplayName("the strategy is asked once per enemy, with its own cell, the maze, the hero's NEW cell, the others and the session RNG")
    void strategyReceivesTheRightArguments() {
        EnemyMovementStrategy strategy = mock(EnemyMovementStrategy.class);
        when(strategy.nextMove(any(Position.class), any(Maze.class), any(Position.class), anyList(), any(RandomSource.class)))
            .thenReturn(p(5, 6));
        RandomSource rng = mock(RandomSource.class);
        when(rng.nextDouble()).thenReturn(0.99);
        Enemy e = enemy("e1", 5, 5, strategy);
        GameState s = TestDoubles.state(TestMazes.arena(), rng, 0.0, 3, List.of(e), List.of());
        engine.playTurn(s, Direction.RIGHT);

        verify(strategy, times(1)).nextMove(eq(p(5, 5)), same(s.getMaze()), eq(p(2, 1)), eq(List.of()), same(rng));
        assertEquals(p(5, 6), e.getPosition());
        verify(listener).onEvent(argThat(ev -> ev instanceof EnemyMovedEvent
            && "e1".equals(((EnemyMovedEvent) ev).getEnemyId())
            && p(5, 6).equals(((EnemyMovedEvent) ev).getTo())));
    }

    @Test
    @DisplayName("a staggered enemy's strategy is never consulted that turn")
    void staggeredEnemyIsNotAsked() {
        EnemyMovementStrategy strategy = mock(EnemyMovementStrategy.class);
        Enemy e = enemy("e1", 5, 5, strategy);
        e.stagger(1);
        GameState s = TestDoubles.state(TestMazes.arena(), e);
        engine.playTurn(s, Direction.RIGHT);

        verifyNoMoreInteractions(strategy);
        verify(listener, never()).onEvent(ofType(EnemyMovedEvent.class));
    }

    @Test
    @DisplayName("enemies are consulted in list order, and the second sees where the first ended up")
    void strategiesAreConsultedInOrderWithLivePositions() {
        EnemyMovementStrategy first = mock(EnemyMovementStrategy.class);
        EnemyMovementStrategy second = mock(EnemyMovementStrategy.class);
        when(first.nextMove(any(Position.class), any(Maze.class), any(Position.class), anyList(), any(RandomSource.class)))
            .thenReturn(p(4, 4));
        when(second.nextMove(any(Position.class), any(Maze.class), any(Position.class), anyList(), any(RandomSource.class)))
            .thenReturn(p(6, 6));
        GameState s = TestDoubles.state(TestMazes.arena(), enemy("a", 3, 3, first), enemy("b", 6, 6, second));
        engine.playTurn(s, Direction.RIGHT);

        InOrder order = inOrder(first, second);
        order.verify(first).nextMove(eq(p(3, 3)), any(Maze.class), any(Position.class),
            argThat((List<Position> others) -> others.equals(List.of(p(6, 6)))), any(RandomSource.class));
        order.verify(second).nextMove(eq(p(6, 6)), any(Maze.class), any(Position.class),
            argThat((List<Position> others) -> others.equals(List.of(p(4, 4)))), any(RandomSource.class));
    }

    // ================================================================== mechanics (rule-set hooks)

    @Test
    @DisplayName("a mechanic's hooks fire in turn order: start, hero landed, turn end; the others stay silent")
    void mechanicHooksInOrder() {
        TurnMechanic mech = mock(TurnMechanic.class);
        GameState s = TestDoubles.state(TestMazes.arena());
        s.setRules(depthsWith(mech));
        engine.playAction(s, new ActionSpec("MOVE", Direction.RIGHT));

        InOrder order = inOrder(mech);
        order.verify(mech).onTurnStart(same(s), any(TurnContext.class));
        order.verify(mech).onHeroLanded(same(s), any(TurnContext.class));
        order.verify(mech).onTurnEnd(same(s), any(TurnContext.class));
        verify(mech, never()).onGemCollected(any(GameState.class), any(TurnContext.class));
        verify(mech, never()).onLifeLost(any(GameState.class), any(TurnContext.class), any(String.class));
    }

    @Test
    @DisplayName("onLifeLost receives the cause, and onGemCollected fires on a pick-up")
    void causeAndGemHooks() {
        TurnMechanic mech = mock(TurnMechanic.class);
        GameState well = TestDoubles.state(TestMazes.arenaWithWell());
        well.setRules(depthsWith(mech));
        engine.playAction(well, new ActionSpec("MOVE", Direction.RIGHT));
        verify(mech).onLifeLost(same(well), any(TurnContext.class), eq("WELL"));

        TurnMechanic gemMech = mock(TurnMechanic.class);
        GameState gem = TestDoubles.state(TestMazes.arena(), TestDoubles.ScriptedRandom.quiet(), 0.0, 3, List.of(),
                                          List.of(new Gem(p(2, 1))));
        gem.setRules(depthsWith(gemMech));
        engine.playAction(gem, new ActionSpec("MOVE", Direction.RIGHT));
        verify(gemMech, times(1)).onGemCollected(same(gem), any(TurnContext.class));
    }

    @Test
    @DisplayName("the TurnContext handed to a mechanic is wired to the session: what it emits reaches the observers")
    void contextEmitReachesObservers() {
        TurnMechanic mech = mock(TurnMechanic.class);
        GameState s = TestDoubles.state(TestMazes.arena());
        s.setRules(depthsWith(mech));
        engine.playAction(s, new ActionSpec("MOVE", Direction.RIGHT));

        ArgumentCaptor<TurnContext> ctx = ArgumentCaptor.forClass(TurnContext.class);
        verify(mech).onTurnStart(same(s), ctx.capture());
        GemSpawnedEvent probe = new GemSpawnedEvent(s.getGameId(), p(9, 9));
        ctx.getValue().emit(probe);

        verify(listener).onEvent(same(probe));
        assertTrue(s.getLastTurnEvents().contains(probe));
    }

    @Test
    @DisplayName("a mechanic that costs the last life through the context ends the game, and the observer hears GameEnded")
    void mechanicEndsTheGame() {
        TurnMechanic mech = mock(TurnMechanic.class);
        doAnswer(inv -> {
            inv.<TurnContext>getArgument(1).loseLife("CAVE_IN");
            return null;
        }).when(mech).onTurnEnd(any(GameState.class), any(TurnContext.class));
        GameState s = TestDoubles.state(TestMazes.arena());
        s.setRules(depthsWith(mech));
        s.getHero().loseLife();
        s.getHero().loseLife();
        engine.playAction(s, new ActionSpec("MOVE", Direction.RIGHT));

        assertEquals(GameStatus.LOST, s.getStatus());
        verify(listener).onEvent(argThat(e -> e instanceof LifeLostEvent && "CAVE_IN".equals(((LifeLostEvent) e).getCause())));
        verify(listener).onEvent(ofType(GameEndedEvent.class));
    }

    // ================================================================== contact resolver

    @ParameterizedTest
    @EnumSource(ContactOutcome.class)
    @DisplayName("the rule set's ContactResolver is consulted for the enemy on the hero's cell, and only HERO_HIT costs a life")
    void resolverDecidesTheLifeLoss(ContactOutcome outcome) {
        ContactResolver resolver = mock(ContactResolver.class);
        when(resolver.resolve(any(GameState.class), any(Enemy.class), any(TurnContext.class))).thenReturn(outcome);
        Enemy e = enemy("e", 2, 1);
        GameState s = TestDoubles.state(TestMazes.arena(), e);
        s.setRules(new RuleSet(RuleSet.CLASSIC, ActionRegistry.classic(), resolver, List.of(), TestDoubles.CFG));
        engine.playTurn(s, Direction.RIGHT);

        boolean hit = outcome == ContactOutcome.HERO_HIT;
        // Contact is checked when the hero lands (rule step 2) and again after the enemies move (step 4). A hit
        // sends the hero back to the entrance, so one consultation is enough. A mock resolver that only
        // "staggers" or "slays" does not really move the enemy away, so it is still on the hero's cell for step 4.
        verify(resolver, times(hit ? 1 : 2)).resolve(same(s), same(e), any(TurnContext.class));
        verify(listener, times(hit ? 1 : 0)).onEvent(ofType(LifeLostEvent.class));
        assertEquals(hit ? 2 : 3, s.getHero().getLives());
    }

    @Test
    @DisplayName("one contact check costs at most one life: after the first HERO_HIT the other enemies are not consulted")
    void firstHitStopsTheCheck() {
        ContactResolver resolver = mock(ContactResolver.class);
        when(resolver.resolve(any(GameState.class), any(Enemy.class), any(TurnContext.class))).thenReturn(ContactOutcome.HERO_HIT);
        GameState s = TestDoubles.state(TestMazes.arena(), enemy("a", 2, 1), enemy("b", 2, 1));
        s.setRules(new RuleSet(RuleSet.CLASSIC, ActionRegistry.classic(), resolver, List.of(), TestDoubles.CFG));
        engine.playTurn(s, Direction.RIGHT);

        verify(resolver, times(1)).resolve(any(GameState.class), any(Enemy.class), any(TurnContext.class));
        assertEquals(2, s.getHero().getLives());
    }

    @Test
    @DisplayName("when no enemy is on the hero's cell the resolver is never called")
    void resolverIdleWithoutContact() {
        ContactResolver resolver = mock(ContactResolver.class);
        GameState s = TestDoubles.state(TestMazes.arena(), enemy("far", 8, 8));
        s.setRules(new RuleSet(RuleSet.CLASSIC, ActionRegistry.classic(), resolver, List.of(), TestDoubles.CFG));
        engine.playTurn(s, Direction.RIGHT);

        verifyNoMoreInteractions(resolver);
    }

    // ================================================================== actions (the Command pattern)

    @Test
    @DisplayName("the engine validates an action before executing it, and an invalid one is never executed or started")
    void validateBeforeExecute() {
        HeroAction action = mock(HeroAction.class);
        TurnMechanic mech = mock(TurnMechanic.class);
        doThrow(new IllegalArgumentException("not now")).when(action).validate(any(GameState.class));
        GameState s = TestDoubles.state(TestMazes.arena());
        s.setRules(new RuleSet(RuleSet.DEPTHS, new ActionRegistry().register("X", spec -> action),
                               (st, e, c) -> ContactOutcome.HERO_HIT, List.of(mech), TestDoubles.CFG));

        assertThrows(IllegalArgumentException.class, () -> engine.playAction(s, new ActionSpec("X", null)));

        verify(action).validate(same(s));
        verify(action, never()).execute(any(GameState.class), any(TurnContext.class));
        verifyNoMoreInteractions(mech);
        assertEquals(0, s.getTurnNumber());
    }

    @Test
    @DisplayName("a valid action is validated, then executed with the session context; no landing means no onHeroLanded")
    void executeAfterValidate() {
        HeroAction action = mock(HeroAction.class);
        when(action.execute(any(GameState.class), any(TurnContext.class))).thenReturn(Optional.empty());
        TurnMechanic mech = mock(TurnMechanic.class);
        GameState s = TestDoubles.state(TestMazes.arena());
        s.setRules(new RuleSet(RuleSet.DEPTHS, new ActionRegistry().register("X", spec -> action),
                               (st, e, c) -> ContactOutcome.HERO_HIT, List.of(mech), TestDoubles.CFG));
        engine.playAction(s, new ActionSpec("X", null));

        InOrder order = inOrder(action, mech);
        order.verify(action).validate(same(s));
        order.verify(mech).onTurnStart(same(s), any(TurnContext.class));
        order.verify(action).execute(same(s), any(TurnContext.class));
        order.verify(mech).onTurnEnd(same(s), any(TurnContext.class));
        verify(mech, never()).onHeroLanded(any(GameState.class), any(TurnContext.class));
        assertEquals(1, s.getTurnNumber());
    }
}
