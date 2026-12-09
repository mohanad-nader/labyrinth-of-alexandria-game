package com.alexu.cse223.labyrinth.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class CellTest {

    private static final Position P = new Position(2, 2);

    private static Cell cell(CellType t) {
        return new Cell(t, P);
    }

    @Test
    @DisplayName("constructor stores type and position")
    void storesTypeAndPosition() {
        Cell c = cell(CellType.FLOOR);
        assertEquals(CellType.FLOOR, c.getType());
        assertEquals(P, c.getPosition());
        assertNull(c.getPairedLoophole());
    }

    @Test
    @DisplayName("null type or null position is rejected")
    void nullArgumentsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Cell(null, P));
        assertThrows(IllegalArgumentException.class, () -> new Cell(CellType.FLOOR, null));
    }

    @ParameterizedTest
    @CsvSource({
        "WALL,false", "CRACKED_WALL,false", "RUBBLE,false",
        "FLOOR,true", "ENTRANCE,true", "EXIT,true", "WELL,true", "LOOPHOLE,true"})
    @DisplayName("hero walkability: only the three solid types block; wells and loopholes are enterable")
    void heroWalkability(CellType t, boolean expected) {
        assertEquals(expected, cell(t).isWalkableByHero());
    }

    @ParameterizedTest
    @CsvSource({
        "FLOOR,true", "ENTRANCE,true", "EXIT,true",
        "WALL,false", "WELL,false", "LOOPHOLE,false", "CRACKED_WALL,false", "RUBBLE,false"})
    @DisplayName("enemy walkability: FLOOR, ENTRANCE, EXIT only (never WALL, WELL, LOOPHOLE)")
    void enemyWalkability(CellType t, boolean expected) {
        assertEquals(expected, cell(t).isWalkableByEnemy());
    }

    @Test
    @DisplayName("everything an enemy can enter, the hero can enter too")
    void enemyWalkableImpliesHeroWalkable() {
        for (CellType t : CellType.values()) {
            if (cell(t).isWalkableByEnemy()) {
                assertTrue(cell(t).isWalkableByHero(), t + " is enemy-walkable but not hero-walkable");
            }
        }
    }

    // ---------------------------------------------------------------- v2 terrain transitions

    @ParameterizedTest
    @CsvSource({"WALL,CRACKED_WALL", "CRACKED_WALL,FLOOR", "FLOOR,RUBBLE", "RUBBLE,FLOOR"})
    @DisplayName("the four legal terrain transitions succeed")
    void legalTransitions(CellType from, CellType to) {
        Cell c = cell(from);
        c.setType(to);
        assertEquals(to, c.getType());
    }

    @Test
    @DisplayName("every other transition throws and leaves the terrain unchanged")
    void illegalTransitions() {
        int checked = 0;
        for (CellType from : CellType.values()) {
            for (CellType to : CellType.values()) {
                boolean legal = (from == CellType.WALL && to == CellType.CRACKED_WALL)
                    || (from == CellType.CRACKED_WALL && to == CellType.FLOOR)
                    || (from == CellType.FLOOR && to == CellType.RUBBLE)
                    || (from == CellType.RUBBLE && to == CellType.FLOOR);
                if (legal) {
                    continue;
                }
                Cell c = cell(from);
                assertThrows(IllegalStateException.class, () -> c.setType(to), from + " -> " + to);
                assertEquals(from, c.getType(), from + " changed by a failed transition");
                checked++;
            }
        }
        assertEquals(CellType.values().length * CellType.values().length - 4, checked);
    }

    @Test
    @DisplayName("CRACKED_WALL turns walkable once broken; FLOOR turns solid when it becomes RUBBLE")
    void walkabilityFollowsTransitions() {
        Cell c = cell(CellType.CRACKED_WALL);
        assertFalse(c.isWalkableByHero());
        c.setType(CellType.FLOOR);
        assertTrue(c.isWalkableByHero());
        assertTrue(c.isWalkableByEnemy());
        c.setType(CellType.RUBBLE);
        assertFalse(c.isWalkableByHero());
        assertFalse(c.isWalkableByEnemy());
        c.setType(CellType.FLOOR);
        assertTrue(c.isWalkableByHero());
    }

    @ParameterizedTest
    @EnumSource(value = CellType.class, names = {"ENTRANCE", "EXIT", "WELL", "LOOPHOLE"})
    @DisplayName("special cells can never change terrain")
    void specialCellsAreFixed(CellType t) {
        for (CellType to : CellType.values()) {
            assertThrows(IllegalStateException.class, () -> cell(t).setType(to));
        }
    }

    // ---------------------------------------------------------------- loopholes

    @Test
    @DisplayName("two loopholes can be linked, and each points at the other")
    void pairLoopholes() {
        Cell a = new Cell(CellType.LOOPHOLE, new Position(1, 1));
        Cell b = new Cell(CellType.LOOPHOLE, new Position(5, 5));
        a.setPairedLoophole(b);
        b.setPairedLoophole(a);
        assertSame(b, a.getPairedLoophole());
        assertSame(a, b.getPairedLoophole());
    }

    @Test
    @DisplayName("only a LOOPHOLE can have a partner")
    void nonLoopholeCannotBePaired() {
        Cell floor = cell(CellType.FLOOR);
        Cell loop = new Cell(CellType.LOOPHOLE, new Position(5, 5));
        assertThrows(IllegalStateException.class, () -> floor.setPairedLoophole(loop));
        assertThrows(IllegalStateException.class, () -> floor.setPairedLoophole(null));
        assertNull(floor.getPairedLoophole());
    }

    @Test
    @DisplayName("a partner must be a different, non-null LOOPHOLE")
    void invalidPartnersRejected() {
        Cell loop = new Cell(CellType.LOOPHOLE, new Position(1, 1));
        assertThrows(IllegalArgumentException.class, () -> loop.setPairedLoophole(null));
        assertThrows(IllegalArgumentException.class, () -> loop.setPairedLoophole(loop));
        assertThrows(IllegalArgumentException.class,
            () -> loop.setPairedLoophole(new Cell(CellType.FLOOR, new Position(2, 2))));
        assertNull(loop.getPairedLoophole());
    }

    @Test
    @DisplayName("an unpaired loophole reports no partner")
    void unpairedLoophole() {
        assertNull(new Cell(CellType.LOOPHOLE, P).getPairedLoophole());
    }
}
