package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.Optional;

/** Command TURN (DEPTHS): changes the hero's facing direction without consuming a turn. */
public final class TurnAction implements HeroAction {
    private final Direction dir;

    /**
     * Creates a free turn/face action in the requested direction.
     *
     * @param spec the player's request; its direction must be non-null
     * @throws IllegalArgumentException if the direction is null
     */
    public TurnAction(ActionSpec spec) {
        if (spec.direction() == null) {
            throw new IllegalArgumentException("Direction must not be null");
        }
        this.dir = spec.direction();
    }

    /** @return "TURN" */
    @Override
    public String type() {
        return "TURN";
    }

    /** @return false — turning in place is free and does not advance the turn or move enemies */
    @Override
    public boolean consumesTurn() {
        return false;
    }

    @Override
    public void validate(GameState state) {
        if (state == null || state.getHero() == null) {
            throw new IllegalArgumentException("GameState and Hero must not be null");
        }
    }

    @Override
    public Optional<Position> execute(GameState state, TurnContext ctx) {
        state.getHero().setFacing(dir);
        return Optional.empty();
    }
}
