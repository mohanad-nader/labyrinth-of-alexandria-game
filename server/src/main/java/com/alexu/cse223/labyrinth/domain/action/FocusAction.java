package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.events.FocusedEvent;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.Optional;

/** Command FOCUS: spend soul to heal one life. */
public final class FocusAction implements HeroAction {
    private final DepthsConfig cfg;

    /**
     * Creates a focus.
     *
     * @param spec the player's request (its direction is ignored)
     * @param cfg  balance numbers (soul cost)
     */
    public FocusAction(ActionSpec spec, DepthsConfig cfg) {
        this.cfg = cfg;
    }

    /** @return "FOCUS" */
    @Override
    public String type() {
        return "FOCUS";
    }

    /**
     * Rejects a focus without enough soul, or when the hero already has full lives.
     *
     * @param s current game state
     * @throws IllegalArgumentException if soul is below the cost or lives are at the cap
     */
    @Override
    public void validate(GameState s) {
        Hero h = s.getHero();
        if (h.getSoul() < cfg.focusCost()) {
            throw new IllegalArgumentException("Not enough soul: need " + cfg.focusCost());
        }
        if (h.getLives() >= h.getMaxLives()) {
            throw new IllegalArgumentException("Already at full lives");
        }
    }

    /**
     * Spends the soul, heals one life and emits {@code Focused} carrying the new lives and soul,
     * because the HeroStatus snapshot has no lives field.
     *
     * @param s current game state
     * @param c turn context
     * @return empty: a focus never moves the hero
     */
    @Override
    public Optional<Position> execute(GameState s, TurnContext c) {
        Hero h = s.getHero();
        h.spendSoul(cfg.focusCost());
        h.gainLife();
        c.emit(new FocusedEvent(s.getGameId(), h.getLives(), h.getSoul()));
        return Optional.empty();
    }
}
