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

    @Nested
    @DisplayName("parry: the enemy is knocked back")
    class Parry {

        @Test
        @DisplayName("a braced hero knocks the enemy to a free neighbour, staggers it for 2 turns and gains 2 soul")
        void parried() {
            GameState s = contact(TestMazes.arena(), 4, 4);
            s.getHero().setBraced(true);
            Enemy e = hit(s);
            assertEquals(ContactOutcome.ENEMY_STAGGERED, resolver.resolve(s, e, ctx));
            assertNotEquals(p(4, 4), e.getPosition());
            assertEquals(1, p(4, 4).manhattanDistance(e.getPosition()), "knocked back exactly one cell");
            assertEquals(2, e.getStaggered());
            assertEquals(2, s.getHero().getSoul());
            assertEquals(3, s.getHero().getLives());
            assertEquals(List.of(e), s.getEnemies(), "a parried enemy stays in play");
            assertTrue(s.getRespawns().isEmpty());
        }

        @Test
        @DisplayName("Parried carries the enemy id, where it was, where it went, and the 2 stagger turns")
        void parriedEvent() {
            GameState s = contact(TestMazes.arena(), 4, 4);
            s.getHero().setBraced(true);
            resolver.resolve(s, hit(s), ctx);
            ParriedEvent e = ctx.first(ParriedEvent.class);
            assertEquals("hit", e.getEnemyId());
            assertEquals(p(4, 4), e.getFrom());
            assertEquals(hit(s).getPosition(), e.getTo());
            assertEquals(2, e.getTurns());
            assertEquals(List.of("Parried"), ctx.types());
        }

        @Test
        @DisplayName("the knockback cell is the first free neighbour in UP, DOWN, LEFT, RIGHT order")
        void knockbackOrder() {
            GameState up = contact(TestMazes.arena(), 4, 4);
            up.getHero().setBraced(true);
            resolver.resolve(up, hit(up), ctx);
            assertEquals(p(4, 3), hit(up).getPosition(), "UP is free, so UP wins");

            GameState down = contact(TestMazes.arena(), 4, 4, enemy("blocker", 4, 3));
            down.getHero().setBraced(true);
            resolver.resolve(down, hit(down), ctx);
            assertEquals(p(4, 5), hit(down).getPosition(), "UP is taken, so DOWN");

            GameState left = contact(TestMazes.arena(), 4, 4, enemy("u", 4, 3), enemy("d", 4, 5));
            left.getHero().setBraced(true);
            resolver.resolve(left, hit(left), ctx);
            assertEquals(p(3, 4), hit(left).getPosition(), "UP and DOWN are taken, so LEFT");

            GameState right = contact(TestMazes.arena(), 4, 4, enemy("u", 4, 3), enemy("d", 4, 5), enemy("l", 3, 4));
            right.getHero().setBraced(true);
            resolver.resolve(right, hit(right), ctx);
            assertEquals(p(5, 4), hit(right).getPosition(), "only RIGHT is left");
        }

        @Test
        @DisplayName("the knockback never lands on a wall, a well or a loophole")
        void knockbackAvoidsHazards() {
            // Hero and enemy at (3,2): UP (3,1) taken, DOWN (3,3) is a loophole, so the first valid cell is LEFT.
            GameState s = contact(TestMazes.arenaWithLoopholes(), 3, 2, enemy("blocker", 3, 1));
            s.getHero().setBraced(true);
            resolver.resolve(s, hit(s), ctx);
            assertEquals(p(2, 2), hit(s).getPosition());

            // Enemy in the corner (1,1): UP and LEFT are walls, RIGHT (2,1) is a well, so only DOWN is open.
            GameState corner = contact(TestMazes.arenaWithWell(), 1, 1);
            corner.getHero().setBraced(true);
            resolver.resolve(corner, hit(corner), ctx);
            assertEquals(p(1, 2), hit(corner).getPosition());
        }

        @Test
        @DisplayName("an enemy with nowhere to go shatters instead")
        void boxedInEnemyShatters() {
            GameState s = contact(TestMazes.arena(), 1, 1, enemy("a", 1, 2), enemy("b", 2, 1));
            s.getHero().setBraced(true);
            Enemy e = hit(s);
            assertEquals(ContactOutcome.ENEMY_SLAIN, resolver.resolve(s, e, ctx));
            assertFalse(s.getEnemies().contains(e));
            assertEquals(1, s.getRespawns().size());
            assertEquals(1, s.getHero().getSoul(), "a shatter gives the slay reward, not the parry reward");
            assertEquals(List.of("EnemySlain"), ctx.types());
        }

        @Test
        @DisplayName("parry soul is clamped to the capacity")
        void parrySoulClamped() {
            GameState s = contact(TestMazes.arena(), 4, 4);
            s.getHero().setBraced(true);
            s.getHero().addSoul(CFG.soulMax() - 1, CFG.soulMax());
            resolver.resolve(s, hit(s), ctx);
            assertEquals(CFG.soulMax(), s.getHero().getSoul());
        }

        @Test
        @DisplayName("a longer existing stagger is never shortened by a parry")
        void staggerNotShortened() {
            GameState s = contact(TestMazes.arena(), 4, 4);
            s.getHero().setBraced(true);
            hit(s).stagger(5);
            resolver.resolve(s, hit(s), ctx);
            assertEquals(5, hit(s).getStaggered());
        }
    }
}
