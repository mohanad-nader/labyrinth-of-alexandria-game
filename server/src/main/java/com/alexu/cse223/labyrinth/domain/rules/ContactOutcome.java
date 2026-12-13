package com.alexu.cse223.labyrinth.domain.rules;

/** Result of an enemy sharing a cell with the hero. */
public enum ContactOutcome {
    /** The hero takes the hit and loses a life. */
    HERO_HIT,
    /** The enemy is stunned (parried, or already stunned) and cannot hurt the hero. */
    ENEMY_STAGGERED,
    /** The enemy was slain. */
    ENEMY_SLAIN
}
