package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.Score;

/** Final score returned when a game ends. */
public class ScoreDto {

    private final int gemsCollected;
    private final int turnsTaken;
    private final int livesRemaining;
    private final long elapsedTimeMs;

    /**
     * Creates a score payload.
     *
     * @param gemsCollected  gems collected
     * @param turnsTaken     turns played
     * @param livesRemaining lives left
     * @param elapsedTimeMs  play time in milliseconds
     */
    public ScoreDto(int gemsCollected, int turnsTaken, int livesRemaining, long elapsedTimeMs) {
        this.gemsCollected = gemsCollected;
        this.turnsTaken = turnsTaken;
        this.livesRemaining = livesRemaining;
        this.elapsedTimeMs = elapsedTimeMs;
    }

    /**
     * Maps a domain score.
     *
     * @param score domain score, {@code null} while the game is running
     * @return score payload, or {@code null}
     */
    public static ScoreDto fromDomain(Score score) {
        if (score == null) {
            return null;
        }
        return new ScoreDto(score.getGemsCollected(), score.getTurnsTaken(),
            score.getLivesRemaining(), score.getElapsedTimeMs());
    }

    /** @return gems collected */
    public int getGemsCollected() { return gemsCollected; }

    /** @return turns played */
    public int getTurnsTaken() { return turnsTaken; }

    /** @return lives left */
    public int getLivesRemaining() { return livesRemaining; }

    /** @return play time in milliseconds */
    public long getElapsedTimeMs() { return elapsedTimeMs; }
}
