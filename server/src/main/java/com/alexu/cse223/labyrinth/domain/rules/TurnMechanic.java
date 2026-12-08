package com.alexu.cse223.labyrinth.domain.rules;

import com.alexu.cse223.labyrinth.domain.model.GameState;

/** World rule that hooks into every turn. Adding one means one class plus a registration. */
public interface TurnMechanic {

    /** @return unique mechanic id */
    String id();

    /**
     * Runs first in the turn, before the hero acts.
     *
     * @param s current game state
     * @param c turn context
     */
    default void onTurnStart(GameState s, TurnContext c) {}

    /**
     * Runs after cell effects, only if the hero moved this turn.
     *
     * @param s current game state
     * @param c turn context
     */
    default void onHeroLanded(GameState s, TurnContext c) {}

    /**
     * Runs after enemies move and collisions resolve, before gem spawning.
     *
     * @param s current game state
     * @param c turn context
     */
    default void onTurnEnd(GameState s, TurnContext c) {}

    /**
     * Runs right after the hero collects a gem.
     *
     * @param s current game state
     * @param c turn context
     */
    default void onGemCollected(GameState s, TurnContext c) {}

    /**
     * Runs after a life is lost and the hero is back at the ENTRANCE.
     *
     * @param s     current game state
     * @param c     turn context
     * @param cause what cost the life
     */
    default void onLifeLost(GameState s, TurnContext c, String cause) {}
}
