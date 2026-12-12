package com.alexu.cse223.labyrinth.domain.action;

import static com.alexu.cse223.labyrinth.TestDoubles.enemy;
import static com.alexu.cse223.labyrinth.TestDoubles.goTo;
import static com.alexu.cse223.labyrinth.TestDoubles.chase;
import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestDoubles.CapturingContext;
import com.alexu.cse223.labyrinth.TestDoubles.EventLog;
import com.alexu.cse223.labyrinth.TestDoubles.ScriptedRandom;
import com.alexu.cse223.labyrinth.TestDoubles.StubEntityFactory;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.engine.GameEngine;
import com.alexu.cse223.labyrinth.domain.engine.SeededRandomSource;
import com.alexu.cse223.labyrinth.domain.events.DashedEvent;
import com.alexu.cse223.labyrinth.domain.events.FocusedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEventPublisher;
import com.alexu.cse223.labyrinth.domain.events.HeroStatusEvent;
import com.alexu.cse223.labyrinth.domain.events.ParriedEvent;
import com.alexu.cse223.labyrinth.domain.events.RiftFiredEvent;
import com.alexu.cse223.labyrinth.domain.events.RubbleClearedEvent;
import com.alexu.cse223.labyrinth.domain.events.StruckEvent;
import com.alexu.cse223.labyrinth.domain.events.WallBrokenEvent;
import com.alexu.cse223.labyrinth.domain.model.Cell;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class DepthsActionsTest {

    private static final DepthsConfig CFG = TestDoubles.CFG;
    private final CapturingContext ctx = new CapturingContext(new SeededRandomSource(1L));

    private static HeroAction make(String type, Direction d) {
        return ActionRegistry.depths(CFG).create(new ActionSpec(type, d));
    }

    /** DEPTHS state with the hero moved to (x, y). */
    private static GameState at(Maze maze, int x, int y, Enemy... enemies) {
        GameState s = TestDoubles.depthsState(maze, enemies);
        s.getHero().moveTo(p(x, y));
        return s;
    }

    /** Arena whose right border cell (9,5) is FLOOR, so a step there can run off the grid. */
    private static Maze openEdge() {
        Cell[][] g = TestMazes.arenaGrid(10, 10);
        TestMazes.put(g, 1, 1, CellType.ENTRANCE);
        TestMazes.put(g, 8, 8, CellType.EXIT);
        TestMazes.put(g, 9, 5, CellType.FLOOR);
        return TestMazes.fromGrid("open-edge", g);
    }

    /** Corridor with exactly two floor cells, (2,1) and (3,1): entrance (1,1), exit (4,1). */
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

    private static String message(Runnable r) {
        return assertThrows(IllegalArgumentException.class, r::run).getMessage();
    }

    // ================================================================== registry

    @Nested
    @DisplayName("ActionRegistry")
    class Registry {

        @Test
        @DisplayName("the DEPTHS registry offers the six actions in the documented order")
        void depthsActions() {
            assertEquals(List.of("MOVE", "DASH", "STRIKE", "PARRY", "FOCUS", "FIRE"),
                         new ArrayList<>(ActionRegistry.depths(CFG).types()));
        }

        @Test
        @DisplayName("the CLASSIC registry offers MOVE only")
        void classicActions() {
            assertEquals(List.of("MOVE"), new ArrayList<>(ActionRegistry.classic().types()));
        }

        @Test
        @DisplayName("each type builds the right action class, whatever the letter case")
        void createsEachType() {
            ActionRegistry r = ActionRegistry.depths(CFG);
            assertTrue(r.create(new ActionSpec("move", Direction.UP)) instanceof MoveAction);
            assertTrue(r.create(new ActionSpec("Dash", Direction.UP)) instanceof DashAction);
            assertTrue(r.create(new ActionSpec("STRIKE", null)) instanceof StrikeAction);
            assertTrue(r.create(new ActionSpec("parry", null)) instanceof ParryAction);
            assertTrue(r.create(new ActionSpec("focus", null)) instanceof FocusAction);
            assertTrue(r.create(new ActionSpec("FiRe", null)) instanceof FireAction);
            for (String t : r.types()) {
                assertEquals(t, r.create(new ActionSpec(t, Direction.UP)).type());
            }
        }

        @Test
        @DisplayName("every create call returns a fresh action instance")
        void freshInstances() {
            ActionRegistry r = ActionRegistry.depths(CFG);
            assertNotSame(r.create(new ActionSpec("PARRY", null)), r.create(new ActionSpec("PARRY", null)));
        }

        @Test
        @DisplayName("unknown, blank or missing types are rejected with a clear message")
        void unknownTypes() {
            ActionRegistry r = ActionRegistry.depths(CFG);
            assertTrue(message(() -> r.create(new ActionSpec("TELEPORT", null))).contains("Unknown or disabled action"));
            assertTrue(message(() -> r.create(new ActionSpec("", null))).contains("Unknown or disabled action"));
            assertTrue(message(() -> r.create(new ActionSpec(null, null))).contains("Unknown or disabled action"));
        }

        @Test
        @DisplayName("register chains, adds new types and replaces an existing one")
        void registerBehaviour() {
            ActionRegistry r = new ActionRegistry();
            assertSame(r, r.register("a", s -> new ParryAction(s, CFG)));
            assertEquals("PARRY", r.create(new ActionSpec("A", null)).type());
            r.register("A", s -> new FocusAction(s, CFG));
            assertEquals("FOCUS", r.create(new ActionSpec("a", null)).type());
            assertEquals(List.of("A"), new ArrayList<>(r.types()));
        }

        @Test
        @DisplayName("the types view cannot be modified from outside")
        void typesUnmodifiable() {
            assertThrows(UnsupportedOperationException.class, () -> ActionRegistry.classic().types().add("X"));
        }

        @Test
        @DisplayName("the config handed to depths() reaches the actions it builds")
        void configReachesActions() {
            DepthsConfig custom = new DepthsConfig(6, 3, 7, 2, 3, 3, 3, 1, 6, 0.04, 6, 8, 6, 9, 14, 3, 2, 3, 8, 6);
            GameState s = at(TestMazes.arena(), 4, 4);
            ActionRegistry.depths(custom).create(new ActionSpec("DASH", Direction.RIGHT)).execute(s, ctx);
            assertEquals(7, s.getHero().getDashCooldown());
        }

        @Test
        @DisplayName("an ActionSpec is just its type and direction")
        void specRecord() {
            ActionSpec spec = new ActionSpec("DASH", Direction.UP);
            assertEquals("DASH", spec.type());
            assertEquals(Direction.UP, spec.direction());
            assertEquals(new ActionSpec("DASH", Direction.UP), spec);
        }
    }

    // ================================================================== dash

    @Nested
    @DisplayName("DASH")
    class Dash {

        @Test
        @DisplayName("a dash needs a direction")
        void needsDirection() {
            assertEquals("Dash needs a direction", message(() -> make("DASH", null)));
        }

        @Test
        @DisplayName("while on cooldown a dash is rejected, until the cooldown reaches 0")
        void cooldown() {
            GameState s = at(TestMazes.arena(), 4, 4);
            s.getHero().setDashCooldown(2);
            assertEquals("Dash on cooldown: 2 turns", message(() -> make("DASH", Direction.RIGHT).validate(s)));
            s.getHero().setDashCooldown(1);
            assertEquals("Dash on cooldown: 1 turns", message(() -> make("DASH", Direction.RIGHT).validate(s)));
            s.getHero().setDashCooldown(0);
            assertDoesNotThrow(() -> make("DASH", Direction.RIGHT).validate(s));
        }

        @Test
        @DisplayName("both cells ahead must be open: wall in the middle, wall at the landing, or off the grid")
        void blocked() {
            assertTrue(message(() -> make("DASH", Direction.UP).validate(at(TestMazes.arena(), 1, 1))).contains("Dash blocked"));
            assertTrue(message(() -> make("DASH", Direction.RIGHT).validate(at(TestMazes.arena(), 7, 1))).contains("Dash blocked"),
                       "middle cell (8,1) is open but the landing (9,1) is wall");
            assertTrue(message(() -> make("DASH", Direction.RIGHT).validate(at(TestMazes.arena(), 9, 5))).contains("Dash blocked"),
                       "middle cell is off the grid");
            assertTrue(message(() -> make("DASH", Direction.RIGHT).validate(at(openEdge(), 8, 5))).contains("Dash blocked"),
                       "middle cell (9,5) is open but the landing is off the grid");
        }

        @Test
        @DisplayName("a dash cannot pass a cracked wall or land on rubble")
        void solidTerrainBlocks() {
            GameState cracked = at(TestMazes.arenaWithCrackedWall(), 2, 1);
            assertThrows(IllegalArgumentException.class, () -> make("DASH", Direction.DOWN).validate(cracked));
            GameState rubble = at(TestMazes.arenaWithRubble(), 4, 1);
            assertThrows(IllegalArgumentException.class, () -> make("DASH", Direction.DOWN).validate(rubble),
                         "landing cell (4,3) is rubble");
        }

        @Test
        @DisplayName("a dash may jump over a well, a loophole or an enemy")
        void mayJumpOverThings() {
            assertDoesNotThrow(() -> make("DASH", Direction.RIGHT).validate(at(TestMazes.arenaWithWell(), 1, 1)));
            assertDoesNotThrow(() -> make("DASH", Direction.DOWN).validate(at(TestMazes.arenaWithLoopholes(), 3, 2)));
            assertDoesNotThrow(() -> make("DASH", Direction.RIGHT).validate(at(TestMazes.arena(), 4, 4, enemy("e", 5, 4))));
        }

        @Test
        @DisplayName("validate changes nothing")
        void validateReadOnly() {
            GameState s = at(TestMazes.arena(), 4, 4);
            make("DASH", Direction.RIGHT).validate(s);
            assertEquals(p(4, 4), s.getHero().getPosition());
            assertEquals(0, s.getHero().getDashCooldown());
        }

        @Test
        @DisplayName("execute lands two cells away, faces that way, starts the cooldown and reports the landing cell")
        void executeMoves() {
            GameState s = at(TestMazes.arena(), 4, 4);
            Optional<Position> landed = make("DASH", Direction.DOWN).execute(s, ctx);
            assertEquals(Optional.of(p(4, 6)), landed);
            assertEquals(p(4, 6), s.getHero().getPosition());
            assertEquals(Direction.DOWN, s.getHero().getFacing());
            assertEquals(CFG.dashCooldown(), s.getHero().getDashCooldown());
        }

        @Test
        @DisplayName("execute emits one Dashed with from, to and over, and no HeroMoved")
        void executeEmitsDashed() {
            GameState s = at(TestMazes.arena(), 4, 4);
            make("DASH", Direction.RIGHT).execute(s, ctx);
            assertEquals(List.of("Dashed"), ctx.types());
            DashedEvent e = ctx.first(DashedEvent.class);
            assertEquals(p(4, 4), e.getFrom());
            assertEquals(p(6, 4), e.getTo());
            assertEquals(p(5, 4), e.getOver());
            assertTrue(e.getSlain().isEmpty());
        }

        @Test
        @DisplayName("without SUN_BLESSED, enemies on the jumped or landing cell are left alone")
        void normalDashSlaysNobody() {
            GameState s = at(TestMazes.arena(), 4, 4, enemy("mid", 5, 4), enemy("land", 6, 4));
            make("DASH", Direction.RIGHT).execute(s, ctx);
            assertEquals(2, s.getEnemies().size());
            assertTrue(s.getRespawns().isEmpty());
            assertEquals(0, s.getHero().getSoul());
        }

        @Test
        @DisplayName("with SUN_BLESSED every enemy on the jumped cell is slain, with soul and respawns, but not the landing cell's")
        void sunBlessedDashSlays() {
            GameState s = at(TestMazes.arena(), 4, 4, enemy("m1", 5, 4), enemy("m2", 5, 4), enemy("land", 6, 4), enemy("far", 8, 8));
            s.getHero().addEffect(Effects.SUN_BLESSED, 4);
            make("DASH", Direction.RIGHT).execute(s, ctx);
            assertEquals(List.of("m1", "m2"), ctx.first(DashedEvent.class).getSlain());
            assertEquals(List.of("land", "far"), s.getEnemies().stream().map(Enemy::getId).toList());
            assertEquals(2, s.getRespawns().size());
            assertEquals(CFG.respawnDelay(), s.getRespawns().get(0).getTurnsLeft());
            assertEquals(2, s.getHero().getSoul());
        }

        @Test
        @DisplayName("dash soul is clamped to the capacity")
        void soulClamped() {
            GameState s = at(TestMazes.arena(), 4, 4, enemy("m", 5, 4));
            s.getHero().addEffect(Effects.SUN_BLESSED, 4);
            s.getHero().addSoul(CFG.soulMax(), CFG.soulMax());
            make("DASH", Direction.RIGHT).execute(s, ctx);
            assertEquals(CFG.soulMax(), s.getHero().getSoul());
        }
    }

    // ================================================================== strike

    @Nested
    @DisplayName("STRIKE")
    class Strike {

        @Test
        @DisplayName("striking off the edge of the map is rejected")
        void edgeOfMap() {
            GameState s = at(TestMazes.arena(), 0, 5);
            s.getHero().setFacing(Direction.LEFT);
            assertEquals("Nothing to strike: edge of the map", message(() -> make("STRIKE", null).validate(s)));
        }

        @Test
        @DisplayName("a cracked wall needs a pickaxe charge; with one the strike is legal")
        void crackedWallNeedsPickaxe() {
            GameState s = at(TestMazes.arenaWithCrackedWall(), 2, 1);
            s.getHero().setFacing(Direction.DOWN);
            assertEquals("Cracked wall needs a pickaxe", message(() -> make("STRIKE", null).validate(s)));
            s.getHero().setPickaxeCharges(1);
            assertDoesNotThrow(() -> make("STRIKE", null).validate(s));
        }

        @Test
        @DisplayName("striking an empty cell, a plain wall, rubble or an enemy needs no pickaxe")
        void otherTargetsAlwaysLegal() {
            GameState floor = at(TestMazes.arena(), 4, 4);
            assertDoesNotThrow(() -> make("STRIKE", null).validate(floor));
            GameState wall = at(TestMazes.arena(), 1, 1);
            wall.getHero().setFacing(Direction.UP);
            assertDoesNotThrow(() -> make("STRIKE", null).validate(wall));
            GameState rubble = at(TestMazes.arenaWithRubble(), 4, 2);
            rubble.getHero().setFacing(Direction.DOWN);
            assertDoesNotThrow(() -> make("STRIKE", null).validate(rubble));
        }

        @Test
        @DisplayName("an enemy is staggered for 1 turn, knocked back one cell and gives 1 soul; Struck says ENEMY")
        void strikeEnemy() {
            Enemy e = enemy("e1", 5, 4);
            GameState s = at(TestMazes.arena(), 4, 4, e);
            Optional<Position> result = make("STRIKE", null).execute(s, ctx);
            assertTrue(result.isEmpty(), "a strike never moves the hero");
            assertEquals(p(6, 4), e.getPosition());
            assertEquals(1, e.getStaggered());
            assertEquals(1, s.getHero().getSoul());
            assertEquals(List.of("Struck"), ctx.types());
            StruckEvent ev = ctx.first(StruckEvent.class);
            assertEquals("ENEMY", ev.getResult());
            assertEquals("e1", ev.getEnemyId());
            assertEquals(p(4, 4), ev.getFrom());
            assertEquals(p(5, 4), ev.getTarget());
            assertEquals(p(4, 4), s.getHero().getPosition());
        }

        @Test
        @DisplayName("the knockback is skipped when the cell behind the enemy is a wall, another enemy, a well or off the grid")
        void knockbackBlocked() {
            Enemy wall = enemy("w", 8, 4);
            GameState a = at(TestMazes.arena(), 7, 4, wall);
            make("STRIKE", null).execute(a, ctx);
            assertEquals(p(8, 4), wall.getPosition(), "wall behind (9,4)");
            assertEquals(1, wall.getStaggered());

            Enemy front = enemy("f", 5, 4);
            GameState b = at(TestMazes.arena(), 4, 4, front, enemy("back", 6, 4));
            make("STRIKE", null).execute(b, ctx);
            assertEquals(p(5, 4), front.getPosition(), "another enemy behind");

            Enemy atWell = enemy("x", 2, 2);
            GameState c = at(TestMazes.arenaWithWell(), 2, 3, atWell);
            c.getHero().setFacing(Direction.UP);
            make("STRIKE", null).execute(c, ctx);
            assertEquals(p(2, 2), atWell.getPosition(), "the well at (2,1) is not enemy-walkable");

            Enemy edge = enemy("edge", 9, 5);
            GameState d = at(openEdge(), 8, 5, edge);
            make("STRIKE", null).execute(d, ctx);
            assertEquals(p(9, 5), edge.getPosition(), "off the grid behind");
        }

        @Test
        @DisplayName("striking uses the hero's facing; the direction in the request is ignored")
        void usesFacing() {
            Enemy e = enemy("e", 4, 3);
            GameState s = at(TestMazes.arena(), 4, 4, e);
            s.getHero().setFacing(Direction.UP);
            make("STRIKE", Direction.RIGHT).execute(s, ctx);
            assertEquals("ENEMY", ctx.first(StruckEvent.class).getResult());
            assertEquals(Direction.UP, s.getHero().getFacing());
        }

        @Test
        @DisplayName("strike soul is clamped to the capacity")
        void soulClamped() {
            GameState s = at(TestMazes.arena(), 4, 4, enemy("e", 5, 4));
            s.getHero().addSoul(CFG.soulMax(), CFG.soulMax());
            make("STRIKE", null).execute(s, ctx);
            assertEquals(CFG.soulMax(), s.getHero().getSoul());
        }

        @Test
        @DisplayName("an empty cell or a plain wall is a WHIFF: Struck only, nothing else changes")
        void whiff() {
            GameState s = at(TestMazes.arena(), 4, 4);
            make("STRIKE", null).execute(s, ctx);
            StruckEvent ev = ctx.first(StruckEvent.class);
            assertEquals("WHIFF", ev.getResult());
            assertNull(ev.getEnemyId());
            assertEquals(List.of("Struck"), ctx.types());
            assertEquals(0, s.getHero().getSoul());

            CapturingContext other = new CapturingContext(new SeededRandomSource(1L));
            GameState w = at(TestMazes.arena(), 1, 1);
            w.getHero().setFacing(Direction.UP);
            make("STRIKE", null).execute(w, other);
            assertEquals("WHIFF", other.first(StruckEvent.class).getResult());
            assertEquals(CellType.WALL, w.getMaze().getCell(p(1, 0)).getType(), "a plain wall stays a wall");
        }

        @Test
        @DisplayName("a cracked wall becomes FLOOR, costs one pickaxe charge and emits WallBroken before Struck")
        void breakCrackedWall() {
            GameState s = at(TestMazes.arenaWithCrackedWall(), 2, 1);
            s.getHero().setFacing(Direction.DOWN);
            s.getHero().setPickaxeCharges(3);
            make("STRIKE", null).execute(s, ctx);
            assertEquals(CellType.FLOOR, s.getMaze().getCell(p(2, 2)).getType());
            assertEquals(2, s.getHero().getPickaxeCharges());
            assertEquals(List.of("WallBroken", "Struck"), ctx.types());
            WallBrokenEvent wb = ctx.first(WallBrokenEvent.class);
            assertEquals(p(2, 2), wb.getPos());
            assertEquals(2, wb.getChargesLeft());
            assertEquals("WALL", ctx.first(StruckEvent.class).getResult());
        }

        @Test
        @DisplayName("using the last pickaxe charge leaves 0")
        void lastCharge() {
            GameState s = at(TestMazes.arenaWithCrackedWall(), 2, 1);
            s.getHero().setFacing(Direction.DOWN);
            s.getHero().setPickaxeCharges(1);
            make("STRIKE", null).execute(s, ctx);
            assertEquals(0, ctx.first(WallBrokenEvent.class).getChargesLeft());
            assertEquals(0, s.getHero().getPickaxeCharges());
        }

        @Test
        @DisplayName("rubble becomes FLOOR for free, with RubbleCleared before Struck, so the hero can never be soft-locked")
        void clearRubble() {
            GameState s = at(TestMazes.arenaWithRubble(), 4, 2);
            s.getHero().setFacing(Direction.DOWN);
            make("STRIKE", null).execute(s, ctx);
            assertEquals(CellType.FLOOR, s.getMaze().getCell(p(4, 3)).getType());
            assertEquals(0, s.getHero().getPickaxeCharges());
            assertEquals(List.of("RubbleCleared", "Struck"), ctx.types());
            assertEquals(p(4, 3), ctx.first(RubbleClearedEvent.class).getPos());
            assertEquals("RUBBLE", ctx.first(StruckEvent.class).getResult());
        }
    }

    // ================================================================== parry

    @Nested
    @DisplayName("PARRY")
    class Parry {

        @Test
        @DisplayName("a parry on cooldown is rejected; at 0 it is legal")
        void cooldown() {
            GameState s = at(TestMazes.arena(), 4, 4);
            s.getHero().setParryCooldown(2);
            assertEquals("Parry on cooldown: 2 turns", message(() -> make("PARRY", null).validate(s)));
            s.getHero().setParryCooldown(0);
            assertDoesNotThrow(() -> make("PARRY", null).validate(s));
        }

        @Test
        @DisplayName("execute raises the stance, starts the cooldown, emits ParryStance and never moves the hero")
        void execute() {
            GameState s = at(TestMazes.arena(), 4, 4);
            Optional<Position> result = make("PARRY", null).execute(s, ctx);
            assertTrue(result.isEmpty());
            assertTrue(s.getHero().isBraced());
            assertEquals(CFG.parryCooldown(), s.getHero().getParryCooldown());
            assertEquals(List.of("ParryStance"), ctx.types());
            assertEquals(p(4, 4), s.getHero().getPosition());
        }

        @Test
        @DisplayName("the cooldown comes from the config")
        void customCooldown() {
            DepthsConfig custom = new DepthsConfig(6, 3, 3, 9, 3, 3, 3, 1, 6, 0.04, 6, 8, 6, 9, 14, 3, 2, 3, 8, 6);
            GameState s = at(TestMazes.arena(), 4, 4);
            new ParryAction(new ActionSpec("PARRY", null), custom).execute(s, ctx);
            assertEquals(9, s.getHero().getParryCooldown());
        }
    }

    // ================================================================== focus

    @Nested
    @DisplayName("FOCUS")
    class Focus {

        private GameState hurtWithSoul(int soul) {
            GameState s = at(TestMazes.arena(), 4, 4);
            s.getHero().loseLife();
            s.getHero().addSoul(soul, CFG.soulMax());
            return s;
        }

        @Test
        @DisplayName("without enough soul the focus is rejected; exactly the cost is enough")
        void soulBoundary() {
            GameState s = hurtWithSoul(CFG.focusCost() - 1);
            assertEquals("Not enough soul: need " + CFG.focusCost(), message(() -> make("FOCUS", null).validate(s)));
            GameState enough = hurtWithSoul(CFG.focusCost());
            assertDoesNotThrow(() -> make("FOCUS", null).validate(enough));
        }

        @Test
        @DisplayName("at full lives the focus is rejected even with plenty of soul")
        void fullLives() {
            GameState s = at(TestMazes.arena(), 4, 4);
            s.getHero().gainLife();
            s.getHero().gainLife();
            s.getHero().addSoul(CFG.soulMax(), CFG.soulMax());
            assertEquals("Already at full lives", message(() -> make("FOCUS", null).validate(s)));
        }

        @Test
        @DisplayName("when both conditions fail the soul message wins")
        void soulCheckedFirst() {
            GameState s = at(TestMazes.arena(), 4, 4);
            s.getHero().gainLife();
            s.getHero().gainLife();
            assertTrue(message(() -> make("FOCUS", null).validate(s)).startsWith("Not enough soul"));
        }

        @Test
        @DisplayName("execute spends the soul, heals one life and emits Focused with the new lives and soul")
        void execute() {
            GameState s = hurtWithSoul(5);
            Optional<Position> result = make("FOCUS", null).execute(s, ctx);
            assertTrue(result.isEmpty());
            assertEquals(3, s.getHero().getLives());
            assertEquals(5 - CFG.focusCost(), s.getHero().getSoul());
            FocusedEvent e = ctx.first(FocusedEvent.class);
            assertEquals(3, e.getLives());
            assertEquals(5 - CFG.focusCost(), e.getSoul());
            assertEquals(List.of("Focused"), ctx.types());
            assertEquals(p(4, 4), s.getHero().getPosition());
        }

        @Test
        @DisplayName("focus can heal up to the life cap of 5")
        void healsToCap() {
            GameState s = at(TestMazes.arena(), 4, 4);
            s.getHero().gainLife();
            s.getHero().addSoul(CFG.focusCost(), CFG.soulMax());
            make("FOCUS", null).execute(s, ctx);
            assertEquals(5, s.getHero().getLives());
        }

        @Test
        @DisplayName("the soul cost comes from the config")
        void customCost() {
            DepthsConfig custom = new DepthsConfig(6, 5, 3, 2, 3, 3, 3, 1, 6, 0.04, 6, 8, 6, 9, 14, 3, 2, 3, 8, 6);
            GameState s = hurtWithSoul(4);
            FocusAction f = new FocusAction(new ActionSpec("FOCUS", null), custom);
            assertEquals("Not enough soul: need 5", message(() -> f.validate(s)));
            s.getHero().addSoul(1, CFG.soulMax());
            f.validate(s);
            f.execute(s, ctx);
            assertEquals(0, s.getHero().getSoul());
        }
    }

    // ================================================================== fire

    @Nested
    @DisplayName("FIRE (the Rift Gun)")
    class Fire {

        private GameState armed(Maze maze, int x, int y, Enemy... enemies) {
            GameState s = at(maze, x, y, enemies);
            s.getHero().addRift(CFG.riftMax(), CFG.riftMax());
            return s;
        }

        /** Free floor cells at least {@code min} away from the hero, row-major, excluding occupied cells. */
        private List<Position> pool(GameState s, int min) {
            List<Position> taken = new ArrayList<>();
            s.getEnemies().forEach(e -> taken.add(e.getPosition()));
            taken.add(s.getHero().getPosition());
            s.getActiveGems().forEach(g -> taken.add(g.getPosition()));
            List<Position> out = new ArrayList<>();
            for (Position f : s.getMaze().getFloorPositions()) {
                if (!taken.contains(f) && s.getHero().getPosition().manhattanDistance(f) >= min) {
                    out.add(f);
                }
            }
            return out;
        }

        @Test
        @DisplayName("an empty gun cannot fire")
        void emptyGun() {
            GameState s = at(TestMazes.arena(), 4, 4);
            assertEquals("Rift Gun is empty: collect a gem", message(() -> make("FIRE", null).validate(s)));
            s.getHero().addRift(1, CFG.riftMax());
            assertDoesNotThrow(() -> make("FIRE", null).validate(s));
        }

        @Test
        @DisplayName("a miss is a FIZZLE: the bolt runs until the wall, the charge is still spent, no enemyId or dest")
        void fizzle() {
            GameState s = armed(TestMazes.arena(), 1, 1);
            Optional<Position> result = make("FIRE", null).execute(s, ctx);
            assertTrue(result.isEmpty());
            RiftFiredEvent e = ctx.first(RiftFiredEvent.class);
            assertEquals("FIZZLE", e.getResult());
            assertEquals(p(1, 1), e.getFrom());
            assertEquals(7, e.getPath().size(), "cells (2,1) to (8,1); (9,1) is wall");
            assertEquals(p(8, 1), e.getImpact());
            assertNull(e.getEnemyId());
            assertNull(e.getDest());
            assertEquals(CFG.riftMax() - 1, s.getHero().getRiftCharges());
            assertEquals(List.of("RiftFired"), ctx.types());
            assertEquals(p(1, 1), s.getHero().getPosition());
        }

        @Test
        @DisplayName("firing straight into a wall gives an empty path and the hero's own cell as impact")
        void intoWall() {
            GameState s = armed(TestMazes.arena(), 1, 1);
            s.getHero().setFacing(Direction.UP);
            make("FIRE", null).execute(s, ctx);
            RiftFiredEvent e = ctx.first(RiftFiredEvent.class);
            assertTrue(e.getPath().isEmpty());
            assertEquals(p(1, 1), e.getImpact());
            assertEquals("FIZZLE", e.getResult());
        }

        @Test
        @DisplayName("the bolt follows the hero's facing, whatever direction the request carries")
        void usesFacing() {
            GameState s = armed(TestMazes.arena(), 4, 4);
            s.getHero().setFacing(Direction.UP);
            make("FIRE", Direction.RIGHT).execute(s, ctx);
            assertEquals(List.of(p(4, 3), p(4, 2), p(4, 1)), ctx.first(RiftFiredEvent.class).getPath());
        }

        @Test
        @DisplayName("the bolt stops after riftRange cells")
        void range() {
            DepthsConfig shortRange = new DepthsConfig(6, 3, 3, 2, 3, 3, 3, 1, 6, 0.04, 6, 8, 6, 9, 14, 3, 2, 3, 3, 6);
            Enemy far = enemy("far", 6, 1);
            GameState s = armed(TestMazes.arena(), 1, 1, far);
            new FireAction(new ActionSpec("FIRE", null), shortRange).execute(s, ctx);
            RiftFiredEvent e = ctx.first(RiftFiredEvent.class);
            assertEquals("FIZZLE", e.getResult());
            assertEquals(List.of(p(2, 1), p(3, 1), p(4, 1)), e.getPath());
            assertEquals(p(6, 1), far.getPosition());
        }

        @Test
        @DisplayName("the bolt stops at a cracked wall or at rubble")
        void stopsAtSolidTerrain() {
            GameState cracked = armed(TestMazes.arenaWithCrackedWall(), 2, 6);
            cracked.getHero().setFacing(Direction.UP);
            make("FIRE", null).execute(cracked, ctx);
            assertEquals(List.of(p(2, 5), p(2, 4), p(2, 3)), ctx.first(RiftFiredEvent.class).getPath());

            CapturingContext other = new CapturingContext(new SeededRandomSource(1L));
            GameState rubble = armed(TestMazes.arenaWithRubble(), 4, 6);
            rubble.getHero().setFacing(Direction.UP);
            make("FIRE", null).execute(rubble, other);
            assertEquals(List.of(p(4, 5), p(4, 4)), other.first(RiftFiredEvent.class).getPath());
        }

        @Test
        @DisplayName("the bolt flies over wells and loopholes and still hits the enemy behind them")
        void flyesOverHazards() {
            GameState well = armed(TestMazes.arenaWithWell(), 1, 1, enemy("e", 4, 1));
            make("FIRE", null).execute(well, ctx);
            RiftFiredEvent e = ctx.first(RiftFiredEvent.class);
            assertEquals("BANISHED", e.getResult());
            assertEquals(List.of(p(2, 1), p(3, 1), p(4, 1)), e.getPath());

            CapturingContext other = new CapturingContext(new SeededRandomSource(1L));
            GameState hole = armed(TestMazes.arenaWithLoopholes(), 3, 1, enemy("e", 3, 5));
            hole.getHero().setFacing(Direction.DOWN);
            make("FIRE", null).execute(hole, other);
            assertEquals("BANISHED", other.first(RiftFiredEvent.class).getResult());
            assertTrue(other.first(RiftFiredEvent.class).getPath().contains(p(3, 3)));
        }

        @Test
        @DisplayName("a hit banishes the first enemy: impact on it, enemyId and dest set, 2 turns of stagger, charge spent")
        void banish() {
            Enemy target = enemy("t", 4, 1);
            ScriptedRandom rng = new ScriptedRandom(new double[0], new int[] {0});
            GameState s = armed(TestMazes.arena(), 1, 1, target);
            List<Position> expectedPool = pool(s, CFG.riftBanishMin());
            make("FIRE", null).execute(s, new CapturingContext(rng));
            assertEquals(p(7, 1), target.getPosition(), "the first free cell six or more away");
            assertEquals(expectedPool.get(0), target.getPosition());
            assertEquals(2, target.getStaggered());
            assertEquals(CFG.riftMax() - 1, s.getHero().getRiftCharges());
            assertEquals(List.of(expectedPool.size()), rng.bounds, "one seeded pick over the whole pool");
            assertEquals(1, rng.intCalls);
        }

        @Test
        @DisplayName("RiftFired reports the hit: BANISHED, the path ending on the enemy, enemyId and the destination")
        void banishEvent() {
            Enemy target = enemy("t", 4, 1);
            GameState s = armed(TestMazes.arena(), 1, 1, target);
            make("FIRE", null).execute(s, ctx);
            RiftFiredEvent e = ctx.first(RiftFiredEvent.class);
            assertEquals("BANISHED", e.getResult());
            assertEquals(List.of(p(2, 1), p(3, 1), p(4, 1)), e.getPath());
            assertEquals(p(4, 1), e.getImpact());
            assertEquals("t", e.getEnemyId());
            assertEquals(target.getPosition(), e.getDest());
            assertTrue(p(1, 1).manhattanDistance(e.getDest()) >= CFG.riftBanishMin());
            assertEquals(CellType.FLOOR, s.getMaze().getCell(e.getDest()).getType());
        }

        @Test
        @DisplayName("the scripted index picks the destination: index 1 is the second candidate")
        void banishIndex() {
            Enemy target = enemy("t", 4, 1);
            GameState s = armed(TestMazes.arena(), 1, 1, target);
            List<Position> expectedPool = pool(s, CFG.riftBanishMin());
            make("FIRE", null).execute(s, new CapturingContext(new ScriptedRandom(new double[0], new int[] {1})));
            assertEquals(expectedPool.get(1), target.getPosition());
        }

        @Test
        @DisplayName("the destination is never a cell held by another enemy, a gem or the hero")
        void destinationIsFree() {
            Enemy target = enemy("t", 4, 1);
            GameState s = armed(TestMazes.arena(), 1, 1, target, enemy("blocker", 7, 1));
            s.getActiveGems().add(new Gem(p(8, 1)));
            List<Position> expectedPool = pool(s, CFG.riftBanishMin());
            assertFalse(expectedPool.contains(p(7, 1)) || expectedPool.contains(p(8, 1)));
            make("FIRE", null).execute(s, new CapturingContext(new ScriptedRandom(new double[0], new int[] {0})));
            assertEquals(expectedPool.get(0), target.getPosition());
            assertEquals(p(6, 2), target.getPosition());
        }

        @Test
        @DisplayName("only the first enemy on the line is hit")
        void firstEnemyOnly() {
            Enemy first = enemy("first", 3, 1);
            Enemy second = enemy("second", 5, 1);
            GameState s = armed(TestMazes.arena(), 1, 1, first, second);
            make("FIRE", null).execute(s, ctx);
            assertNotSame(p(3, 1), first.getPosition());
            assertEquals(p(5, 1), second.getPosition());
            assertEquals(0, second.getStaggered());
            assertEquals("first", ctx.first(RiftFiredEvent.class).getEnemyId());
        }

        @Test
        @DisplayName("if no free cell is far enough, any free floor cell is used instead")
        void fallbackPool() {
            DepthsConfig farAway = new DepthsConfig(6, 3, 3, 2, 3, 3, 3, 1, 6, 0.04, 6, 8, 6, 9, 14, 3, 2, 3, 8, 100);
            Enemy target = enemy("t", 4, 1);
            GameState s = armed(TestMazes.arena(), 1, 1, target);
            List<Position> anyFree = pool(s, 0);
            ScriptedRandom rng = new ScriptedRandom(new double[0], new int[] {0});
            new FireAction(new ActionSpec("FIRE", null), farAway).execute(s, new CapturingContext(rng));
            assertEquals(List.of(anyFree.size()), rng.bounds);
            assertEquals(anyFree.get(0), target.getPosition());
        }

        @Test
        @DisplayName("with no free cell at all the enemy stays put, is still staggered, and no random number is drawn")
        void noFreeCellAnywhere() {
            Enemy a = enemy("a", 2, 1);
            Enemy b = enemy("b", 3, 1);
            ScriptedRandom rng = ScriptedRandom.quiet();
            GameState s = armed(tinyCorridor(), 1, 1, a, b);
            make("FIRE", null).execute(s, new CapturingContext(rng));
            assertEquals(p(2, 1), a.getPosition());
            assertEquals(2, a.getStaggered());
            assertEquals(0, rng.draws());
        }

        @Test
        @DisplayName("an enemy on the hero's own cell is not on the line of fire")
        void enemyOnHeroCellIgnored() {
            GameState s = armed(TestMazes.arena(), 4, 4, enemy("under", 4, 4));
            make("FIRE", null).execute(s, ctx);
            assertEquals("FIZZLE", ctx.first(RiftFiredEvent.class).getResult());
        }

        @Test
        @DisplayName("the same seed banishes to the same cell every time")
        void deterministic() {
            Position[] dest = new Position[2];
            for (int i = 0; i < 2; i++) {
                Enemy t = enemy("t", 4, 1);
                GameState s = armed(TestMazes.arena(), 1, 1, t);
                make("FIRE", null).execute(s, new CapturingContext(new SeededRandomSource(2024L)));
                dest[i] = t.getPosition();
            }
            assertEquals(dest[0], dest[1]);
        }
    }

    // ================================================================== through the engine

    @Nested
    @DisplayName("through GameEngine in DEPTHS mode")
    class ThroughTheEngine {

        private final GameEventPublisher publisher = new GameEventPublisher();
        private final EventLog log = new EventLog();
        private final GameEngine engine = new GameEngine(publisher, new StubEntityFactory());

        ThroughTheEngine() {
            publisher.subscribe(log);
        }

        private void act(GameState s, String type, Direction d) {
            engine.playAction(s, new ActionSpec(type, d));
        }

        @Test
        @DisplayName("a dash over a well costs no life; it emits Dashed (no HeroMoved) and ends with HeroStatus, TurnCompleted")
        void dashOverWell() {
            GameState s = TestDoubles.depthsState(TestMazes.arenaWithWell());
            act(s, "DASH", Direction.RIGHT);
            assertEquals(p(3, 1), s.getHero().getPosition());
            assertEquals(3, s.getHero().getLives());
            assertEquals(List.of("Dashed", "HeroStatus", "TurnCompleted"), log.types());
            assertEquals(1, s.getTurnNumber());
        }

        @Test
        @DisplayName("a dash that lands on a well still falls in: landing effects apply")
        void dashLandsOnWell() {
            GameState s = at(TestMazes.arenaWithWell(), 4, 1);
            s.setRules(TestDoubles.depthsRules());
            act(s, "DASH", Direction.LEFT);
            assertEquals(2, s.getHero().getLives());
            assertEquals(p(1, 1), s.getHero().getPosition());
            assertEquals("WELL", log.all(com.alexu.cse223.labyrinth.domain.events.LifeLostEvent.class).get(0).getCause());
        }

        @Test
        @DisplayName("a dash that lands on the exit wins")
        void dashWins() {
            GameState s = at(TestMazes.arena(), 8, 6);
            s.setRules(TestDoubles.depthsRules());
            act(s, "DASH", Direction.DOWN);
            assertEquals(GameStatus.WON, s.getStatus());
        }

        @Test
        @DisplayName("a dash that lands on a loophole is teleported")
        void dashIntoLoophole() {
            GameState s = at(TestMazes.arenaWithLoopholes(), 3, 1);
            s.setRules(TestDoubles.depthsRules());
            act(s, "DASH", Direction.DOWN);
            assertEquals(p(6, 6), s.getHero().getPosition());
            assertTrue(log.types().contains("TeleportedThroughLoophole"));
        }

        @Test
        @DisplayName("a dash that lands on an enemy is a contact: the hero is hit, unless SUN_BLESSED, which slays it")
        void dashOntoEnemy() {
            GameState hit = at(TestMazes.arena(), 4, 4, enemy("e", 6, 4));
            hit.setRules(TestDoubles.depthsRules());
            act(hit, "DASH", Direction.RIGHT);
            assertEquals(2, hit.getHero().getLives());

            GameState blessed = at(TestMazes.arena(), 4, 4, enemy("e", 6, 4));
            blessed.setRules(TestDoubles.depthsRules());
            blessed.getHero().addEffect(Effects.SUN_BLESSED, 3);
            act(blessed, "DASH", Direction.RIGHT);
            assertEquals(3, blessed.getHero().getLives());
            assertTrue(blessed.getEnemies().isEmpty());
        }

        @Test
        @DisplayName("a struck enemy skips its move this turn, because enemies move after the hero acts, then moves again")
        void struckEnemyLosesItsMove() {
            Enemy e = enemy("e", 5, 4, goTo(p(5, 5)));
            GameState s = at(TestMazes.arena(), 4, 4, e);
            s.setRules(TestDoubles.depthsRules());
            act(s, "STRIKE", null);
            assertEquals(p(6, 4), e.getPosition(), "knocked back, and its move was skipped");
            assertEquals(0, e.getStaggered());
            act(s, "PARRY", null);
            assertEquals(p(5, 5), e.getPosition(), "free again");
        }

        @Test
        @DisplayName("parry then an enemy walking into the hero: Parried, no life lost")
        void parryThenContact() {
            GameState s = at(TestMazes.arena(), 4, 4, enemy("e", 4, 6, chase()));
            s.setRules(TestDoubles.depthsRules());
            act(s, "PARRY", null);
            assertEquals(3, s.getHero().getLives());
            assertTrue(log.types().contains("Parried"));
            ParriedEvent pe = log.first(ParriedEvent.class);
            assertEquals("e", pe.getEnemyId());
            assertEquals(p(4, 4), pe.getFrom());
            assertEquals(2, s.getHero().getSoul());
        }

        @Test
        @DisplayName("focus heals through the engine and the HeroStatus that follows carries soul but no lives")
        void focusThroughEngine() {
            GameState s = at(TestMazes.arena(), 4, 4);
            s.setRules(TestDoubles.depthsRules());
            s.getHero().loseLife();
            s.getHero().addSoul(4, CFG.soulMax());
            act(s, "FOCUS", null);
            assertEquals(List.of("Focused", "HeroStatus", "TurnCompleted"), log.types());
            assertEquals(3, log.first(FocusedEvent.class).getLives());
            HeroStatusEvent status = log.first(HeroStatusEvent.class);
            assertEquals(1, status.getSoul());
            assertFalse(status.payload().containsKey("lives"));
        }

        @Test
        @DisplayName("a rift shot through the engine banishes the enemy, and the enemy then skips its move (staggered)")
        void fireThroughEngine() {
            Enemy t = enemy("t", 4, 1, goTo(p(4, 2)));
            GameState s = at(TestMazes.arena(), 1, 1, t);
            s.setRules(TestDoubles.depthsRules());
            s.getHero().addRift(1, CFG.riftMax());
            act(s, "FIRE", null);
            assertEquals(List.of("RiftFired", "HeroStatus", "TurnCompleted"), log.types());
            assertTrue(p(1, 1).manhattanDistance(t.getPosition()) >= CFG.riftBanishMin());
            assertEquals(1, t.getStaggered(), "2 turns of stagger, one spent right after the shot");
        }

        @Test
        @DisplayName("every refused action costs no turn and leaves no events")
        void refusedActionsAreFree() {
            GameState s = at(TestMazes.arena(), 4, 4);
            s.setRules(TestDoubles.depthsRules());
            s.getHero().setDashCooldown(2);
            s.getHero().setParryCooldown(1);
            s.getHero().gainLife();
            s.getHero().gainLife();
            for (String type : List.of("DASH", "PARRY", "FOCUS", "FIRE")) {
                assertThrows(IllegalArgumentException.class, () -> act(s, type, Direction.RIGHT), type);
            }
            s.getHero().moveTo(p(0, 5));
            s.getHero().setFacing(Direction.LEFT);
            assertThrows(IllegalArgumentException.class, () -> act(s, "STRIKE", null));
            assertEquals(0, s.getTurnNumber());
            assertTrue(log.events.isEmpty());
        }
    }
}
