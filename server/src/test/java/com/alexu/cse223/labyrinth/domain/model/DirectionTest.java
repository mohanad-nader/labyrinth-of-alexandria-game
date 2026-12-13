package com.alexu.cse223.labyrinth.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DirectionTest {

    @Test
    @DisplayName("perpendiculars are the two right-angle directions in declaration order")
    void perpendiculars() {
        assertEquals(List.of(Direction.LEFT, Direction.RIGHT), Direction.UP.perpendiculars());
        assertEquals(List.of(Direction.LEFT, Direction.RIGHT), Direction.DOWN.perpendiculars());
        assertEquals(List.of(Direction.UP, Direction.DOWN), Direction.LEFT.perpendiculars());
        assertEquals(List.of(Direction.UP, Direction.DOWN), Direction.RIGHT.perpendiculars());
    }
}
