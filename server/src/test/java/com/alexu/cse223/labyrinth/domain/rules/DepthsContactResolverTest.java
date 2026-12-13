package com.alexu.cse223.labyrinth.domain.rules;

import static com.alexu.cse223.labyrinth.TestDoubles.enemy;
import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestDoubles.CapturingContext;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.engine.SeededRandomSource;
import com.alexu.cse223.labyrinth.domain.events.EnemySlainEvent;
import com.alexu.cse223.labyrinth.domain.events.ParriedEvent;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class DepthsContactResolverTest {

    private static final DepthsConfig CFG = TestDoubles.CFG;
    private final DepthsContactResolver resolver = new DepthsContactResolver(CFG);
    private final CapturingContext ctx = new CapturingContext(new SeededRandomSource(1L));

    /** Hero and the first enemy share the cell (x, y); extra enemies are placed as given. */
    private GameState contact(Maze maze, int x, int y, Enemy... others) {
        Enemy hit = enemy("hit", x, y);
        Enemy[] all = new Enemy[others.length + 1];
        all[0] = hit;
        System.arraycopy(others, 0, all, 1, others.length);
        GameState s = TestDoubles.depthsState(maze, all);
        s.getHero().moveTo(p(x, y));
        return s;
    }

    private static Enemy hit(GameState s) {
        return s.getEnemies().get(0);
    }

    // ================================================================== plain contact

    @Nested
    @DisplayName("no protection: the hero is hit")
    class Hit {

        @Test
        @DisplayName("contact with no effect and no parry stance is HERO_HIT and changes nothing")
        void heroHit() {
            GameState s = contact(TestMazes.arena(), 4, 4);
            Enemy e = hit(s);
            assertEquals(ContactOutcome.HERO_HIT, resolver.resolve(s, e, ctx));
            assertEquals(p(4, 4), e.getPosition());
            assertEquals(0, e.getStaggered());
            assertEquals(0, s.getHero().getSoul());
            assertEquals(3, s.getHero().getLives());
            assertEquals(1, s.getEnemies().size());
            assertTrue(s.getRespawns().isEmpty());
            assertTrue(ctx.events.isEmpty());
            assertTrue(ctx.lifeLossCauses.isEmpty(), "costing the life is the engine's job, not the resolver's");
        }

        @Test
        @DisplayName("an unrelated effect (LAMP_GUTTER) does not protect the hero")
        void otherEffectsDoNotProtect() {
            GameState s = contact(TestMazes.arena(), 4, 4);
            s.getHero().addEffect(Effects.LAMP_GUTTER, 5);
            assertEquals(ContactOutcome.HERO_HIT, resolver.resolve(s, hit(s), ctx));
        }
    }

    // ================================================================== SUN_BLESSED

    @Nested
    @DisplayName("SUN_BLESSED: the enemy is slain")
    class Slay {

        @Test
        @DisplayName("the enemy leaves the board, waits in the respawn queue, and the hero gains 1 soul")
        void slain() {
            GameState s = contact(TestMazes.arena(), 4, 4);
            s.getHero().addEffect(Effects.SUN_BLESSED, 3);
            Enemy e = hit(s);
            assertEquals(ContactOutcome.ENEMY_SLAIN, resolver.resolve(s, e, ctx));
            assertTrue(s.getEnemies().isEmpty());
            assertEquals(1, s.getRespawns().size());
            assertSame(e, s.getRespawns().get(0).getEnemy());
            assertEquals(CFG.respawnDelay(), s.getRespawns().get(0).getTurnsLeft());
            assertEquals(1, s.getHero().getSoul());
            assertEquals(3, s.getHero().getLives());
        }

        @Test
        @DisplayName("EnemySlain carries the enemy id and the cell it died on")
        void slainEvent() {
            GameState s = contact(TestMazes.arena(), 4, 4);
            s.getHero().addEffect(Effects.SUN_BLESSED, 3);
            resolver.resolve(s, hit(s), ctx);
            EnemySlainEvent e = ctx.first(EnemySlainEvent.class);
            assertEquals("hit", e.getEnemyId());
            assertEquals(p(4, 4), e.getPos());
            assertEquals("EnemySlain", e.getType());
            assertEquals(List.of("EnemySlain"), ctx.types());
        }

        @Test
        @DisplayName("soul gained is clamped to the soul capacity")
        void soulClamped() {
            GameState s = contact(TestMazes.arena(), 4, 4);
            s.getHero().addEffect(Effects.SUN_BLESSED, 3);
            s.getHero().addSoul(CFG.soulMax(), CFG.soulMax());
            resolver.resolve(s, hit(s), ctx);
            assertEquals(CFG.soulMax(), s.getHero().getSoul());
        }

        @Test
        @DisplayName("SUN_BLESSED beats the parry stance: the enemy is slain, not knocked back")
        void sunBeatsParry() {
            GameState s = contact(TestMazes.arena(), 4, 4);
            s.getHero().addEffect(Effects.SUN_BLESSED, 3);
            s.getHero().setBraced(true);
            assertEquals(ContactOutcome.ENEMY_SLAIN, resolver.resolve(s, hit(s), ctx));
            assertTrue(s.getEnemies().isEmpty());
        }

        @Test
        @DisplayName("only the enemy in contact is slain; the others stay")
        void othersUntouched() {
            Enemy bystander = enemy("b", 7, 7);
            GameState s = contact(TestMazes.arena(), 4, 4, bystander);
            s.getHero().addEffect(Effects.SUN_BLESSED, 3);
            resolver.resolve(s, hit(s), ctx);
            assertEquals(List.of(bystander), s.getEnemies());
        }

        @Test
        @DisplayName("the respawn delay comes from the config it was built with")
        void usesGivenConfig() {
            DepthsConfig custom = new DepthsConfig(9, 3, 3, 2, 3, 3, 3, 1, 6, 0.04, 6, 21, 6, 9, 14, 3, 2, 3, 8, 6);
            GameState s = contact(TestMazes.arena(), 4, 4);
            s.getHero().addEffect(Effects.SUN_BLESSED, 3);
            new DepthsContactResolver(custom).resolve(s, hit(s), ctx);
            assertEquals(21, s.getRespawns().get(0).getTurnsLeft());
            s.getHero().addSoul(50, 9);
            assertEquals(9, s.getHero().getSoul());
        }
    }

    // ================================================================== parry

    /** The hero stands on (x, y) and the first enemy has just stepped onto it from (fromX, fromY). */
    private GameState contactFrom(Maze maze, int fromX, int fromY, int x, int y, Enemy... others) {
        GameState s = contact(maze, fromX, fromY, others);
        s.getHero().moveTo(p(x, y));
        hit(s).moveTo(p(x, y));
        return s;
    }

    @Nested
    @DisplayName("parry: the enemy is stunned on the cell it came from and the hero turns to it")
    class Parry {

        @Test
        @DisplayName("a braced hero stuns the enemy for 2 turns on the cell it came from and gains 2 soul")
        void parried() {
            GameState s = contactFrom(TestMazes.arena(), 4, 3, 4, 4);
            s.getHero().setBraced(true);
            Enemy e = hit(s);
            assertEquals(ContactOutcome.ENEMY_STAGGERED, resolver.resolve(s, e, ctx));
            assertEquals(p(4, 3), e.getPosition(), "the enemy goes back to the cell it stepped in from");
            assertNotEquals(s.getHero().getPosition(), e.getPosition(), "and never shares the hero's cell");
            assertEquals(2, e.getStaggered());
            assertEquals(2, s.getHero().getSoul());
            assertEquals(3, s.getHero().getLives());
            assertEquals(List.of(e), s.getEnemies(), "a parried enemy stays in play");
            assertTrue(s.getRespawns().isEmpty());
        }

        @Test
        @DisplayName("Parried carries the enemy id, the hero's cell, the hero's new facing and the 2 stun turns")
        void parriedEvent() {
            GameState s = contactFrom(TestMazes.arena(), 5, 4, 4, 4);
            s.getHero().setBraced(true);
            resolver.resolve(s, hit(s), ctx);
            ParriedEvent e = ctx.first(ParriedEvent.class);
            assertEquals("hit", e.getEnemyId());
            assertEquals(p(4, 4), e.getPos());
            assertEquals(Direction.RIGHT, e.getFacing());
            assertEquals(2, e.getTurns());
            assertEquals(List.of("Parried"), ctx.types());
        }

        @Test
        @DisplayName("the hero turns to face the side the enemy came from, whichever of the four it was")
        void heroFacesTheEnemy() {
            for (Direction side : Direction.values()) {
                Position from = p(4, 4).move(side);
                GameState s = contactFrom(TestMazes.arena(), from.getX(), from.getY(), 4, 4);
                s.getHero().setFacing(side == Direction.UP ? Direction.DOWN : Direction.UP);
                s.getHero().setBraced(true);
                resolver.resolve(s, hit(s), ctx);
                assertEquals(side, s.getHero().getFacing(), "enemy came from " + side);
            }
        }

        @Test
        @DisplayName("the facing is kept and the enemy stays when it did not step in from a neighbouring cell")
        void facingKeptWithoutApproach() {
            GameState unmoved = contact(TestMazes.arena(), 4, 4);
            unmoved.getHero().setFacing(Direction.LEFT);
            unmoved.getHero().setBraced(true);
            resolver.resolve(unmoved, hit(unmoved), ctx);
            assertEquals(Direction.LEFT, unmoved.getHero().getFacing(), "the enemy was already here");
            assertEquals(p(4, 4), hit(unmoved).getPosition());

            GameState teleported = contactFrom(TestMazes.arena(), 8, 8, 4, 4);
            teleported.getHero().setFacing(Direction.LEFT);
            teleported.getHero().setBraced(true);
            resolver.resolve(teleported, hit(teleported), ctx);
            assertEquals(Direction.LEFT, teleported.getHero().getFacing(), "it came from far away, not from a side");
            assertEquals(p(4, 4), hit(teleported).getPosition());
        }

        @Test
        @DisplayName("an enemy boxed in on every side is stunned like any other, never shattered")
        void boxedInEnemyIsStillStunned() {
            GameState s = contactFrom(TestMazes.arena(), 1, 2, 1, 1, enemy("b", 2, 1));
            s.getHero().setBraced(true);
            Enemy e = hit(s);
            assertEquals(ContactOutcome.ENEMY_STAGGERED, resolver.resolve(s, e, ctx));
            assertTrue(s.getEnemies().contains(e));
            assertEquals(p(1, 2), e.getPosition(), "back on the cell it came from");
            assertEquals(2, e.getStaggered());
            assertEquals(List.of("Parried"), ctx.types());
        }

        @Test
        @DisplayName("other enemies are untouched by a parry")
        void othersUntouched() {
            Enemy bystander = enemy("b", 4, 5);
            GameState s = contactFrom(TestMazes.arena(), 4, 3, 4, 4, bystander);
            s.getHero().setBraced(true);
            resolver.resolve(s, hit(s), ctx);
            assertEquals(p(4, 5), bystander.getPosition());
            assertEquals(0, bystander.getStaggered());
        }

        @Test
        @DisplayName("parry soul is clamped to the capacity")
        void parrySoulClamped() {
            GameState s = contactFrom(TestMazes.arena(), 4, 3, 4, 4);
            s.getHero().setBraced(true);
            s.getHero().addSoul(CFG.soulMax() - 1, CFG.soulMax());
            resolver.resolve(s, hit(s), ctx);
            assertEquals(CFG.soulMax(), s.getHero().getSoul());
        }

        @Test
        @DisplayName("an enemy that is already stunned is passed: no new parry, no soul, the facing stays")
        void alreadyStunned() {
            GameState s = contactFrom(TestMazes.arena(), 4, 3, 4, 4);
            s.getHero().setFacing(Direction.LEFT);
            s.getHero().setBraced(true);
            hit(s).stagger(5);
            assertEquals(ContactOutcome.ENEMY_STAGGERED, resolver.resolve(s, hit(s), ctx));
            assertEquals(5, hit(s).getStaggered(), "a longer stun is never shortened");
            assertEquals(0, s.getHero().getSoul());
            assertEquals(Direction.LEFT, s.getHero().getFacing());
            assertTrue(ctx.types().isEmpty());
        }
    }

    // ================================================================== repelling the step itself

    @Nested
    @DisplayName("repelsApproach: a parry cancels the step before anyone can take the cell")
    class RepelsApproach {

        @Test
        @DisplayName("a braced hero repels: the enemy is back on its own cell, stunned, and the hero faces it")
        void bracedHeroRepels() {
            GameState s = contactFrom(TestMazes.arena(), 5, 4, 4, 4);
            s.getHero().setBraced(true);
            Enemy e = hit(s);

            assertTrue(resolver.repelsApproach(s, e, ctx));

            assertEquals(p(5, 4), e.getPosition());
            assertEquals(2, e.getStaggered());
            assertEquals(Direction.RIGHT, s.getHero().getFacing());
            assertEquals(2, s.getHero().getSoul());
            assertEquals(List.of("Parried"), ctx.types());
        }

        @Test
        @DisplayName("without the parry stance nothing is repelled and nothing changes")
        void notBraced() {
            GameState s = contactFrom(TestMazes.arena(), 5, 4, 4, 4);
            Enemy e = hit(s);

            assertFalse(resolver.repelsApproach(s, e, ctx));

            assertEquals(p(4, 4), e.getPosition());
            assertEquals(0, e.getStaggered());
            assertTrue(ctx.types().isEmpty());
        }

        @Test
        @DisplayName("a SUN_BLESSED hero is not parrying: the contact is left to resolve, which slays")
        void sunBlessedIsLeftToResolve() {
            GameState s = contactFrom(TestMazes.arena(), 5, 4, 4, 4);
            s.getHero().setBraced(true);
            s.getHero().addEffect(Effects.SUN_BLESSED, 3);
            Enemy e = hit(s);

            assertFalse(resolver.repelsApproach(s, e, ctx));
            assertEquals(ContactOutcome.ENEMY_SLAIN, resolver.resolve(s, e, ctx));
        }

        @Test
        @DisplayName("an already stunned enemy is not parried again")
        void stunnedEnemyIsNotRepelled() {
            GameState s = contactFrom(TestMazes.arena(), 5, 4, 4, 4);
            s.getHero().setBraced(true);
            hit(s).stagger(3);

            assertFalse(resolver.repelsApproach(s, hit(s), ctx));
            assertEquals(0, s.getHero().getSoul());
        }
    }
}
