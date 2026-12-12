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
}
