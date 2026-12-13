package com.alexu.cse223.labyrinth.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HazardTest {

    @Test
    void startsWithTheFullWarningLength() {
        Hazard hazard = new Hazard(new Position(2, 3), 2);

        assertEquals(2, hazard.getTurnsLeft());
        assertEquals(2, hazard.getWarningTurns());
    }

    @Test
    void tickCountsDownButKeepsTheOriginalWarningLength() {
        Hazard hazard = new Hazard(new Position(2, 3), 2);

        hazard.tick();

        assertEquals(1, hazard.getTurnsLeft());
        assertEquals(2, hazard.getWarningTurns());
    }

    @Test
    void tickNeverGoesBelowZero() {
        Hazard hazard = new Hazard(new Position(2, 3), 1);

        hazard.tick();
        hazard.tick();

        assertEquals(0, hazard.getTurnsLeft());
    }
}
