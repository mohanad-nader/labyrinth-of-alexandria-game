package com.alexu.cse223.labyrinth.domain.rules;

/** v2: ids of the timed effects a hero can carry. */
public final class Effects {
    /** Buff: enemies are slain on contact, and a dash slays the enemy it jumps over. */
    public static final String SUN_BLESSED = "SUN_BLESSED";
    /** Debuff: tunnel vision after a nearby cave-in. */
    public static final String LAMP_GUTTER = "LAMP_GUTTER";
    /** Passive (Mohanad): all enemy locations are revealed before the next turn after losing a life. */
    public static final String REVEAL_ENEMIES = "REVEAL_ENEMIES";

    private Effects() {
    }
}
