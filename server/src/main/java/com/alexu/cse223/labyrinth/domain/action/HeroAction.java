package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.Optional;

/** Command: one thing the hero can do in a turn. */
public interface HeroAction {

    /** @return action type string, e.g. "MOVE" */
    String type();

    /** @return true if this action advances the turn counter and moves enemies */
    default boolean consumesTurn() {
        return true;
    }

    /**
     * Checks legality. Must not mutate anything, so an illegal action costs no turn.
     *
     * @param state current game state
     * @throws IllegalArgumentException if the action is illegal (HTTP 400)
     */
    void validate(GameState state);

    /**
     * Mutates the hero and world and emits events through the context.
     *
     * @param state current game state
     * @param ctx   turn context
     * @return the landing cell if the hero moved, otherwise empty
     */
    Optional<Position> execute(GameState state, TurnContext ctx);
}
