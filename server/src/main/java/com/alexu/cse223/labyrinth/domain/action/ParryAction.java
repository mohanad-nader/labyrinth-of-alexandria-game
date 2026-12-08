package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.events.ParryStanceEvent;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.Optional;

/** Command PARRY: raise the lamp this turn; an enemy that reaches the hero is knocked back instead of hurting. */
public final class ParryAction implements HeroAction {
    private final DepthsConfig cfg;

    /**
     * Creates a parry.
     *
     * @param spec the player's request (its direction is ignored)
     * @param cfg  balance numbers (cooldown)
     */
    public ParryAction(ActionSpec spec, DepthsConfig cfg) {
        this.cfg = cfg;
    }

    /** @return "PARRY" */
    @Override
    public String type() {
        return "PARRY";
    }

    /**
     * Rejects a parry that is still on cooldown.
     *
     * @param s current game state
     * @throws IllegalArgumentException if the parry is on cooldown
     */
    @Override
    public void validate(GameState s) {
        Hero h = s.getHero();
        if (h.getParryCooldown() > 0) {
            throw new IllegalArgumentException("Parry on cooldown: " + h.getParryCooldown() + " turns");
        }
    }

    /**
     * Puts the hero in the parry stance for this turn and starts the cooldown; emits {@code ParryStance}.
     *
     * @param s current game state
     * @param c turn context
     * @return empty: a parry never moves the hero
     */
    @Override
    public Optional<Position> execute(GameState s, TurnContext c) {
        Hero h = s.getHero();
        h.setBraced(true);
        h.setParryCooldown(cfg.parryCooldown());
        c.emit(new ParryStanceEvent(s.getGameId()));
        return Optional.empty();
    }
}
