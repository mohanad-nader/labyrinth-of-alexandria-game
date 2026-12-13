package com.alexu.cse223.labyrinth.domain.action;

import static com.alexu.cse223.labyrinth.TestDoubles.enemy;
import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.TestDoubles;
import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Shove;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class KnockbackTest {

    /** A state with the hero on (x, y) and the given enemies. */
    private static GameState at(Maze maze, int x, int y, Enemy... enemies) {
        GameState s = TestDoubles.depthsState(maze, enemies);
        s.getHero().moveTo(p(x, y));
        return s;
    }

    /** One horizontal corridor, closed at both ends, with nothing beside it. */
    private static Maze corridor() {
        return TestMazes.fromRows("corridor",
            "#######",
            "#S...X#",
            "#######");
    }

    /** A corridor that turns down at x = 5, then runs on to the exit. */
    private static Maze bend() {
        return TestMazes.fromRows("bend",
            "#######",
            "#S....#",
            "#####.#",
            "#X....#",
            "#######");
    }

    @Nested
    @DisplayName("open ground")
    class OpenGround {

        @Test
        @DisplayName("one enemy moves one cell straight away from the hero and is reported")
        void oneCell() {
            Enemy e = enemy("e", 5, 4);
            GameState s = at(TestMazes.arena(), 4, 4, e);
            assertEquals(List.of(new Shove("e", p(5, 4), p(6, 4))), Knockback.push(s, e, Direction.RIGHT));
            assertEquals(p(6, 4), e.getPosition());
        }

        @Test
        @DisplayName("it works in all four directions")
        void everyDirection() {
            for (Direction d : Direction.values()) {
                Enemy e = enemy("e", 4 + d.getDx(), 4 + d.getDy());
                GameState s = at(TestMazes.arena(), 4, 4, e);
                Knockback.push(s, e, d);
                assertEquals(p(4 + 2 * d.getDx(), 4 + 2 * d.getDy()), e.getPosition(), d.name());
            }
        }

        @Test
        @DisplayName("enemies in a line each move one cell, furthest first, and nobody ends up sharing a cell")
        void lineMovesTogether() {
            Enemy a = enemy("a", 5, 4);
            Enemy b = enemy("b", 6, 4);
            Enemy c = enemy("c", 7, 4);
            GameState s = at(TestMazes.arena(), 4, 4, a, b, c);
            List<Shove> shoves = Knockback.push(s, a, Direction.RIGHT);
            assertEquals(List.of("c", "b", "a"), shoves.stream().map(Shove::enemyId).toList());
            assertEquals(List.of(p(6, 4), p(7, 4), p(8, 4)), List.of(a.getPosition(), b.getPosition(), c.getPosition()));
        }

        @Test
        @DisplayName("an enemy beside the line, or with a gap behind it, is not disturbed")
        void bystandersStay() {
            Enemy a = enemy("a", 5, 4);
            Enemy beside = enemy("beside", 5, 5);
            Enemy gap = enemy("gap", 8, 4);
            GameState s = at(TestMazes.arena(), 4, 4, a, beside, gap);
            Knockback.push(s, a, Direction.RIGHT);
            assertEquals(p(5, 5), beside.getPosition());
            assertEquals(p(8, 4), gap.getPosition());
        }

        @Test
        @DisplayName("the last enemy of a line against a wall slips aside while the rest still move up")
        void lineAgainstWall() {
            Enemy a = enemy("a", 6, 4);
            Enemy b = enemy("b", 7, 4);
            Enemy c = enemy("c", 8, 4);
            GameState s = at(TestMazes.arena(), 5, 4, a, b, c);
            Knockback.push(s, a, Direction.RIGHT);
            assertEquals(List.of(p(7, 4), p(8, 4), p(8, 3)), List.of(a.getPosition(), b.getPosition(), c.getPosition()),
                         "(9,4) is a wall, so c goes UP, b takes its cell and a takes b's");
        }
    }

    @Nested
    @DisplayName("walls, dead ends and bends")
    class DeadEnds {

        @Test
        @DisplayName("a wall straight behind sends the enemy to the free side cell: UP before DOWN, LEFT before RIGHT")
        void sideOrder() {
            Enemy e = enemy("e", 8, 4);
            GameState s = at(TestMazes.arena(), 7, 4, e);
            Knockback.push(s, e, Direction.RIGHT);
            assertEquals(p(8, 3), e.getPosition());

            Enemy blockedUp = enemy("e", 8, 4);
            GameState t = at(TestMazes.arena(), 7, 4, blockedUp, enemy("above", 8, 3));
            Knockback.push(t, blockedUp, Direction.RIGHT);
            assertEquals(p(8, 5), blockedUp.getPosition(), "UP is taken, so DOWN");

            Enemy vertical = enemy("v", 4, 1);
            GameState u = at(TestMazes.arena(), 4, 2, vertical);
            Knockback.push(u, vertical, Direction.UP);
            assertEquals(p(3, 1), vertical.getPosition(), "(4,0) is a wall; LEFT is tried before RIGHT");
        }

        @Test
        @DisplayName("a corridor that bends carries the enemy round the corner")
        void aroundACorner() {
            Enemy e = enemy("e", 5, 1);
            GameState s = at(bend(), 4, 1, e);
            assertEquals(List.of(new Shove("e", p(5, 1), p(5, 2))), Knockback.push(s, e, Direction.RIGHT));
        }

        @Test
        @DisplayName("a line of enemies is carried round the corner one after the other")
        void lineAroundACorner() {
            Enemy a = enemy("a", 4, 1);
            Enemy b = enemy("b", 5, 1);
            GameState s = at(bend(), 3, 1, a, b);
            List<Shove> shoves = Knockback.push(s, a, Direction.RIGHT);
            assertEquals(p(5, 1), a.getPosition());
            assertEquals(p(5, 2), b.getPosition(), "b is at the wall and turns the corner, a follows into its cell");
            assertEquals(List.of("b", "a"), shoves.stream().map(Shove::enemyId).toList());
        }

        @Test
        @DisplayName("an enemy at the end of a dead-end corridor cannot move and nothing is reported")
        void deadEnd() {
            Enemy e = enemy("e", 5, 1);
            GameState s = at(corridor(), 4, 1, e);
            assertTrue(Knockback.push(s, e, Direction.RIGHT).isEmpty());
            assertEquals(p(5, 1), e.getPosition());
        }

        @Test
        @DisplayName("a line jammed against a dead end does not move at all")
        void jammedLine() {
            Enemy a = enemy("a", 3, 1);
            Enemy b = enemy("b", 4, 1);
            Enemy c = enemy("c", 5, 1);
            GameState s = at(corridor(), 2, 1, a, b, c);
            assertTrue(Knockback.push(s, a, Direction.RIGHT).isEmpty());
            assertEquals(List.of(p(3, 1), p(4, 1), p(5, 1)), List.of(a.getPosition(), b.getPosition(), c.getPosition()));
        }

        @Test
        @DisplayName("an enemy whose line is jammed slips to its own free side cell instead")
        void jammedLineSidestep() {
            Maze pocket = TestMazes.fromRows("pocket",
                "#######",
                "#S...X#",
                "###.###",
                "#######");
            Enemy a = enemy("a", 3, 1);
            Enemy b = enemy("b", 4, 1);
            Enemy c = enemy("c", 5, 1);
            GameState s = at(pocket, 2, 1, a, b, c);
            Knockback.push(s, a, Direction.RIGHT);
            assertEquals(p(3, 2), a.getPosition(), "b and c cannot move, but a can drop into the side cell");
            assertEquals(p(4, 1), b.getPosition());
            assertEquals(p(5, 1), c.getPosition());
        }

        @Test
        @DisplayName("an enemy is never pushed onto a well, a loophole, a wall or the hero")
        void neverOntoBadGround() {
            Enemy atWell = enemy("w", 2, 2);
            GameState s = at(TestMazes.arenaWithWell(), 2, 3, atWell);
            Knockback.push(s, atWell, Direction.UP);
            assertEquals(p(1, 2), atWell.getPosition());

            Enemy beside = enemy("l", 2, 3);
            GameState loop = at(TestMazes.arenaWithLoopholes(), 1, 3, beside);
            Knockback.push(loop, beside, Direction.RIGHT);
            assertTrue(loop.getMaze().getCell(beside.getPosition()).isWalkableByEnemy());
            assertTrue(!beside.getPosition().equals(loop.getHero().getPosition()));
        }
    }
}
