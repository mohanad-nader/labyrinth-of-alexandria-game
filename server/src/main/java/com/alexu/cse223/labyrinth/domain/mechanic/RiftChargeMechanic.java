package com.alexu.cse223.labyrinth.domain.mechanic;

import com.alexu.cse223.labyrinth.domain.events.ArtifactChargedEvent;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;

/**
 * DEPTHS mechanic: collecting a gem charges the Rift Gun up to {@link DepthsConfig#riftMax()}.
 */
public class RiftChargeMechanic implements TurnMechanic {

    private final DepthsConfig cfg;

    /**
     * Creates the Rift Gun charging mechanic.
     *
     * @param cfg balance config, non-null
     */
    public RiftChargeMechanic(DepthsConfig cfg) {
        this.cfg = cfg;
    }

    /**
     * Returns the stable mechanic identifier used to distinguish Rift Gun charging on gem pickup
     * within a DEPTHS {@code RuleSet}. Guaranteed non-null and constant across instances;
     * charges cap at {@code DepthsConfig.riftMax()} without overflowing.
     *
     * @return the constant identifier {@code "RIFT_CHARGE"}
     */
    @Override
    public String id() {
        return "RIFT_CHARGE";
    }

    /**
     * Adds one Rift Gun charge (up to capacity) and emits {@link ArtifactChargedEvent}.
     *
     * @param s current game state
     * @param c turn context
     */
    @Override
    public void onGemCollected(GameState s, TurnContext c) {
        Hero hero = s.getHero();
        if (hero.getRiftCharges() < cfg.riftMax()) {
            hero.addRift(1, cfg.riftMax());
            c.emit(new ArtifactChargedEvent(
                s.getGameId(),
                hero.getRiftCharges(),
                cfg.riftMax(),
                hero.getPosition()));
        }
    }
}
