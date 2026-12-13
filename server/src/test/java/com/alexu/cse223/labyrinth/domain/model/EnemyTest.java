package com.alexu.cse223.labyrinth.domain.model;

import static com.alexu.cse223.labyrinth.TestDoubles.enemy;
import static com.alexu.cse223.labyrinth.TestDoubles.goTo;
import static com.alexu.cse223.labyrinth.TestDoubles.p;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.alexu.cse223.labyrinth.TestMazes;
import com.alexu.cse223.labyrinth.domain.engine.SeededRandomSource;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EnemyTest {

    @Test
    @DisplayName("a new enemy has not moved: its previous cell is its own cell")
    void previousStartsAtSpawn() {
        assertEquals(p(3, 3), enemy("e", 3, 3).getPreviousPosition());
    }

    @Test
    @DisplayName("a strategy move remembers the cell it left")
    void moveRemembersPreviousCell() {
        Enemy e = enemy("e", 3, 3, goTo(p(3, 4)));
        e.move(TestMazes.arena(), p(8, 8), List.of(), new SeededRandomSource(1L));
        assertEquals(p(3, 4), e.getPosition());
        assertEquals(p(3, 3), e.getPreviousPosition());
    }

    @Test
    @DisplayName("a teleport remembers the cell it left too")
    void moveToRemembersPreviousCell() {
        Enemy e = enemy("e", 3, 3);
        e.moveTo(p(6, 6));
        assertEquals(p(6, 6), e.getPosition());
        assertEquals(p(3, 3), e.getPreviousPosition());
    }

    @Test
    @DisplayName("undoMove puts the enemy back on the cell it stood on before its last step")
    void undoMoveRestoresThePreviousCell() {
        Enemy e = enemy("e", 5, 5);
        e.moveTo(p(5, 6));

        e.undoMove();

        assertEquals(p(5, 5), e.getPosition());
        assertEquals(p(5, 5), e.getPreviousPosition(), "it counts as not having moved");
    }

    @Test
    @DisplayName("undoMove on an enemy that never moved changes nothing")
    void undoMoveWithoutAMoveIsHarmless() {
        Enemy e = enemy("e", 5, 5);

        e.undoMove();

        assertEquals(p(5, 5), e.getPosition());
    }

    @Test
    @DisplayName("standing still leaves the previous cell equal to the current one")
    void standingStill() {
        Enemy e = enemy("e", 3, 3, goTo(p(3, 4)));
        e.move(TestMazes.arena(), p(8, 8), List.of(), new SeededRandomSource(1L));
        e.setStrategy((cur, maze, hero, others, rng) -> cur);
        e.move(TestMazes.arena(), p(8, 8), List.of(), new SeededRandomSource(1L));
        assertEquals(p(3, 4), e.getPreviousPosition());
    }
}
