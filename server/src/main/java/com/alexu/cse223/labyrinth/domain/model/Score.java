package com.alexu.cse223.labyrinth.domain.model;

/**
 * Immutable end-of-game summary metrics displayed when the session ends in WON or LOST.
 */
public class Score {
    private final int gemsCollected;
    private final int turnsTaken;
    private final int livesRemaining;
    private final long elapsedTimeMs;

    /**
     * Constructs a final expedition score snapshot.
     *
     * @param gemsCollected  total gems gathered
     * @param turnsTaken     total valid turns played
     * @param livesRemaining hero lives left when the game terminated
     * @param elapsedTimeMs  wall-clock duration in milliseconds since session creation;
     *                       a negative value is clamped to zero
     */
    public Score(int gemsCollected, int turnsTaken, int livesRemaining, long elapsedTimeMs) {
        this.gemsCollected = gemsCollected;
        this.turnsTaken = turnsTaken;
        this.livesRemaining = livesRemaining;
        this.elapsedTimeMs = Math.max(0L, elapsedTimeMs);
    }

    /** @return gems gathered */
    public int getGemsCollected() { return gemsCollected; }

    /** @return turns taken */
    public int getTurnsTaken() { return turnsTaken; }

    /** @return lives remaining */
    public int getLivesRemaining() { return livesRemaining; }

    /** @return elapsed duration in milliseconds, never negative */
    public long getElapsedTimeMs() { return elapsedTimeMs; }
}