package com.alexu.cse223.labyrinth.domain.mechanic;

import com.alexu.cse223.labyrinth.domain.events.EffectExpiredEvent;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;
import java.util.List;

/**
 * DEPTHS mechanic: ticks ability cooldowns, drops the parry stance, and ages timed hero effects at turn start,
 * emitting {@link EffectExpiredEvent} for any effect that finishes.
 */
public class CooldownAndEffectMechanic implements TurnMechanic {

    /**
     * Returns the stable mechanic identifier used to distinguish hero cooldown and timed-effect
     * ticking within a DEPTHS {@code RuleSet}. Guaranteed non-null and constant across instances,
     * assuming it runs once per turn at turn start before hero actions execute.
     *
     * @return the constant identifier {@code "COOLDOWN_AND_EFFECT"}
     */
    @Override
    public String id() {
        return "COOLDOWN_AND_EFFECT";
    }

    /**
     * Advances hero cooldowns and timed effects once at the start of every DEPTHS turn.
     *
     * @param s current game state
     * @param c turn context
     */
    @Override
    public void onTurnStart(GameState s, TurnContext c) {
        List<String> expired = s.getHero().tickEffectsAndCooldowns();
        for (String effectId : expired) {
            c.emit(new EffectExpiredEvent(s.getGameId(), effectId));
        }
    }
}
