package com.alexu.cse223.labyrinth.domain.action;

import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestDoubles.CapturingContext;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.engine.SeededRandomSource;
import com.alexu.cse223.labyrinth.domain.events.HeroMovedEvent;
import com.alexu.cse223.labyrinth.domain.model.Compass;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class MoveActionTest {

    private final CapturingContext ctx = new CapturingContext(new SeededRandomSource(1L));

    private static MoveAction move(Direction d) {
        return new MoveAction(new ActionSpec("MOVE", d));
    }

    private static GameState stateAt(int x, int y) {
        GameState s = TestDoubles.state(TestMazes.arena());
        s.getHero().moveTo(p(x, y));
        return s;
    }

    @Test
    @DisplayName("the action type is MOVE")
    void type() {
        assertEquals("MOVE", move(Direction.UP).type());
    }

    @Test
    @DisplayName("a MOVE without a direction cannot even be created")
    void nullDirection() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
            () -> new MoveAction(new ActionSpec("MOVE", null)));
        assertEquals("Direction must not be null", ex.getMessage());
    }

    // ------------------------------------------------------------------ validate

    @ParameterizedTest
    @EnumSource(Direction.class)
    @DisplayName("every direction is legal from the middle of an open arena")
    void legalEverywhereInTheOpen(Direction d) {
        assertDoesNotThrow(() -> move(d).validate(stateAt(4, 4)));
    }

    @ParameterizedTest
    @CsvSource({"1,1,UP", "1,1,LEFT", "8,8,DOWN", "8,8,RIGHT", "4,1,UP", "1,4,LEFT"})
    @DisplayName("a step into the border wall is rejected, with from, to and direction in the message")
    void wallRejected(int x, int y, Direction d) {
        GameState s = stateAt(x, y);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> move(d).validate(s));
        assertTrue(ex.getMessage().startsWith("Illegal move " + d), ex.getMessage());
        assertTrue(ex.getMessage().contains("wall or off-grid"));
        assertTrue(ex.getMessage().contains(p(x, y).toString()));
        assertTrue(ex.getMessage().contains(p(x, y).move(d).toString()));
    }

    @Test
    @DisplayName("a step off the grid is rejected")
    void offGridRejected() {
        GameState s = stateAt(0, 0);
        assertThrows(IllegalArgumentException.class, () -> move(Direction.LEFT).validate(s));
        assertThrows(IllegalArgumentException.class, () -> move(Direction.UP).validate(s));
    }

    @Test
    @DisplayName("cracked walls and rubble are solid: the move is rejected")
    void solidV2TerrainRejected() {
        GameState cracked = TestDoubles.state(TestMazes.arenaWithCrackedWall());
        cracked.getHero().moveTo(p(2, 1));
        assertThrows(IllegalArgumentException.class, () -> move(Direction.DOWN).validate(cracked));
        GameState rubble = TestDoubles.state(TestMazes.arenaWithRubble());
        rubble.getHero().moveTo(p(4, 2));
        assertThrows(IllegalArgumentException.class, () -> move(Direction.DOWN).validate(rubble));
    }

    @Test
    @DisplayName("wells, loopholes, exits and the entrance are all legal to step onto")
    void walkableSpecialCells() {
        GameState well = TestDoubles.state(TestMazes.arenaWithWell());
        assertDoesNotThrow(() -> move(Direction.RIGHT).validate(well));
        GameState hole = TestDoubles.state(TestMazes.arenaWithLoopholes());
        hole.getHero().moveTo(p(3, 2));
        assertDoesNotThrow(() -> move(Direction.DOWN).validate(hole));
        assertDoesNotThrow(() -> move(Direction.RIGHT).validate(stateAt(7, 8)));
        assertDoesNotThrow(() -> move(Direction.LEFT).validate(stateAt(2, 1)));
    }

    @Test
    @DisplayName("validate changes nothing: not the hero, not the events")
    void validateIsReadOnly() {
        GameState s = stateAt(1, 1);
        assertThrows(IllegalArgumentException.class, () -> move(Direction.UP).validate(s));
        assertDoesNotThrow(() -> move(Direction.RIGHT).validate(s));
        assertEquals(p(1, 1), s.getHero().getPosition());
        assertEquals(Direction.RIGHT, s.getHero().getFacing());
        assertTrue(s.getLastTurnEvents().isEmpty());
        assertEquals(0, s.getTurnNumber());
    }

    // ------------------------------------------------------------------ execute

    @ParameterizedTest
    @CsvSource({"UP,4,3", "DOWN,4,5", "LEFT,3,4", "RIGHT,5,4"})
    @DisplayName("execute moves the hero one cell, turns it to face that way and reports the landing cell")
    void executeMoves(Direction d, int x, int y) {
        GameState s = stateAt(4, 4);
        Optional<com.alexu.cse223.labyrinth.domain.model.Position> landed = move(d).execute(s, ctx);
        assertEquals(Optional.of(p(x, y)), landed);
        assertEquals(p(x, y), s.getHero().getPosition());
        assertEquals(d, s.getHero().getFacing());
    }

    @Test
    @DisplayName("execute emits exactly one HeroMoved with from, to, direction and the compass for the new cell")
    void executeEmitsHeroMoved() {
        GameState s = stateAt(1, 1);
        move(Direction.RIGHT).execute(s, ctx);
        assertEquals(List.of("HeroMoved"), ctx.types());
        HeroMovedEvent e = ctx.first(HeroMovedEvent.class);
        assertEquals("game-1", e.getGameId());
        assertEquals(p(1, 1), e.getFrom());
        assertEquals(p(2, 1), e.getTo());
        assertEquals(Direction.RIGHT, e.getDirection());
        double bearing = Compass.computeNearestExitBearing(s.getMaze(), p(2, 1));
        assertEquals(bearing, e.getCompassBearing(), 1e-9);
        assertEquals(Compass.bearingToCardinal(bearing), e.getCompassDirection());
    }

    @Test
    @DisplayName("execute only moves: no cell effects, no life loss, no turn counting (that is the engine's job)")
    void executeLeavesRulesToTheEngine() {
        GameState s = TestDoubles.state(TestMazes.arenaWithWell());
        move(Direction.RIGHT).execute(s, ctx);
        assertEquals(p(2, 1), s.getHero().getPosition(), "the hero is standing on the well");
        assertEquals(3, s.getHero().getLives());
        assertEquals(0, s.getTurnNumber());
        assertTrue(ctx.lifeLossCauses.isEmpty());
    }

    // ------------------------------------------------------------------ via the registry

    @Test
    @DisplayName("the registry builds a MoveAction from a MOVE request, in any letter case")
    void createdByRegistry() {
        HeroAction a = ActionRegistry.classic().create(new ActionSpec("move", Direction.UP));
        assertNotNull(a);
        assertTrue(a instanceof MoveAction);
        assertEquals("MOVE", a.type());
    }
}
