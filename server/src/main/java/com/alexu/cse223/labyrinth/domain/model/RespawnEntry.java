package com.alexu.cse223.labyrinth.domain.model;

/** v2: a slain enemy waiting to return to its spawn cell. */
public class RespawnEntry {
    private final Enemy enemy;
    private int turnsLeft;

    /**
     * Creates an entry.
     *
     * @param enemy     the slain enemy
     * @param turnsLeft turns until it may respawn
     */
    public RespawnEntry(Enemy enemy, int turnsLeft) {
        this.enemy = enemy;
        this.turnsLeft = turnsLeft;
    }

    /** Counts down one turn; never goes below zero. */
    public void tick() {
        if (turnsLeft > 0) {
            turnsLeft--;
        }
    }

    /** @return the slain enemy */
    public Enemy getEnemy() { return enemy; }

    /** @return turns until it may respawn; 0 means due */
    public int getTurnsLeft() { return turnsLeft; }

    /** @return the slain enemy (record-style alias of {@link #getEnemy()}) */
    public Enemy enemy() { return enemy; }

    /** @return turns until it may respawn (record-style alias of {@link #getTurnsLeft()}) */
    public int turnsLeft() { return turnsLeft; }
}
