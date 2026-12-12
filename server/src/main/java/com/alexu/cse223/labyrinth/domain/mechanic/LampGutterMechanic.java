package com.alexu.cse223.labyrinth.domain.mechanic;

import com.alexu.cse223.labyrinth.domain.events.CaveInStruckEvent;
import com.alexu.cse223.labyrinth.domain.events.EffectAppliedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEvent;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;

/**
 * DEPTHS mechanic: inflicts {@link Effects#LAMP_GUTTER} whenever cave-in dust reaches the hero,
 * reducing lamp visibility for {@link DepthsConfig#gutterTurns()} turns.
 */
public class LampGutterMechanic implements TurnMechanic {

    private final DepthsConfig cfg;

    /**
     * Creates a lamp gutter mechanic configured with DEPTHS balance numbers.
     *
     * @param cfg balance config, non-null
     */
    public LampGutterMechanic(DepthsConfig cfg) {
        this.cfg = cfg;
    }

    /**
     * Returns the stable mechanic identifier used to distinguish the cave-in lamp-gutter rule
     * within a DEPTHS {@code RuleSet}. Guaranteed non-null and constant across instances,
     * assuming {@code CaveInMechanic} emits {@code CaveInStruckEvent} earlier in the same turn.
     *
     * @return the constant identifier {@code "LAMP_GUTTER"}
     */
    @Override
    public String id() {
        return "LAMP_GUTTER";
    }

    /**
     * Checks whether a {@link CaveInStruckEvent} with {@code dust == true} happened this turn and,
     * if the hero is still alive, applies {@link Effects#LAMP_GUTTER}.
     *
     * @param s current game state
     * @param c turn context
     */
    @Override
    public void onTurnEnd(GameState s, TurnContext c) {
        if (s.isFinished()) {
            return;
        }
        for (GameEvent event : s.getLastTurnEvents()) {
            if (event instanceof CaveInStruckEvent struck && struck.isDust()) {
                s.getHero().addEffect(Effects.LAMP_GUTTER, cfg.gutterTurns());
                c.emit(new EffectAppliedEvent(s.getGameId(), Effects.LAMP_GUTTER, cfg.gutterTurns()));
                return;
            }
        }
    }
}
