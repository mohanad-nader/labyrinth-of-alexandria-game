package com.alexu.cse223.labyrinth.domain.mechanic;

import com.alexu.cse223.labyrinth.domain.model.Decoy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Obstacle;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;

/**
 * DEPTHS mechanic: ages temporary obstacles (Ziad) and decoys (Adham) at turn end,
 * removing them once their duration expires.
 */
public class SpecialAbilityMechanic implements TurnMechanic {

    @Override
    public String id() {
        return "SPECIAL_ABILITY";
    }

    @Override
    public void onTurnEnd(GameState s, TurnContext c) {
        for (Obstacle obstacle : s.getObstacles()) {
            obstacle.tick();
        }
        s.getObstacles().removeIf(o -> o.getTurnsLeft() <= 0);

        Decoy decoy = s.getDecoy();
        if (decoy != null) {
            decoy.tick();
            if (decoy.getTurnsLeft() <= 0) {
                s.setDecoy(null);
            }
        }
    }
}
