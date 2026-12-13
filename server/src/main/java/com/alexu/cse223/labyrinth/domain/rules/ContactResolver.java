package com.alexu.cse223.labyrinth.domain.rules;

import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;

/** Strategy deciding what happens when an enemy and the hero share a cell. */
public interface ContactResolver {

    /**
     * Resolves one contact. May mutate state and emit events through the context.
     *
     * @param s     current game state
     * @param enemy enemy standing on the hero's cell
     * @param c     turn context
     * @return the outcome; only {@link ContactOutcome#HERO_HIT} costs the hero a life
     */
    ContactOutcome resolve(GameState s, Enemy enemy, TurnContext c);

    /**
     * Called the moment an enemy has stepped onto the hero's cell, before any other enemy moves. A rule set can
     * repel the step here (for example a parry), so the enemy stays on its own cell and nobody can take it.
     * The default repels nothing, and the contact is then resolved by {@link #resolve} after all enemies moved.
     *
     * @param s     current game state
     * @param enemy enemy that just stepped onto the hero's cell
     * @param c     turn context
     * @return true if the step was repelled and the enemy no longer shares the hero's cell
     */
    default boolean repelsApproach(GameState s, Enemy enemy, TurnContext c) {
        return false;
    }
}
