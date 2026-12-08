package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Score;

/** Emitted when a game reaches WON or LOST. */
public class GameEndedEvent extends GameEvent {
    private final GameStatus result;
    private final Score score;

    /**
     * Creates the event.
     *
     * @param gameId session this event belongs to
     * @param result final outcome
     * @param score final score summary
     */
    public GameEndedEvent(String gameId, GameStatus result, Score score) {
        super(gameId, "GameEnded");
        this.result = result;
        this.score = score;
    }

    /** @return final outcome */
    public GameStatus getResult() { return result; }

    /** @return final score summary */
    public Score getScore() { return score; }
}
