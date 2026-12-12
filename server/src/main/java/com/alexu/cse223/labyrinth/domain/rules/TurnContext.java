package com.alexu.cse223.labyrinth.domain.rules;

import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.events.GameEvent;

/** What actions and mechanics may use during a turn; hides the engine's internals. */
public interface TurnContext {

    /**
     * Records the event on the game state and publishes it to observers.
     *
     * @param event event to emit, non-null
     */
    void emit(GameEvent event);

    /**
     * Returns the only randomness source allowed in the domain, so seeded games replay identically.
     *
     * @return the session's random source
     */
    RandomSource rng();

    /**
     * Runs the engine's life-loss path: one life lost, hero back at the ENTRANCE, hooks fired.
     *
     * @param cause what cost the life, e.g. CAVE_IN
     * @return true if that ended the game in LOST
     */
    boolean loseLife(String cause);
}
