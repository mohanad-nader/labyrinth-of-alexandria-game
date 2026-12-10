package com.alexu.cse223.labyrinth.domain.mechanic;

import com.alexu.cse223.labyrinth.domain.events.EffectAppliedEvent;
import com.alexu.cse223.labyrinth.domain.events.PickupCollectedEvent;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Pickup;
import com.alexu.cse223.labyrinth.domain.model.PickupKind;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;
import java.util.Iterator;

/**
 * DEPTHS mechanic: grants pickaxe charges or {@link Effects#SUN_BLESSED} when the hero lands on a pickup.
 */
public class PickupMechanic implements TurnMechanic {

    private final DepthsConfig cfg;

    /**
     * Creates a pickup mechanic using DEPTHS balance settings.
     *
     * @param cfg balance config, non-null
     */
    public PickupMechanic(DepthsConfig cfg) {
        this.cfg = cfg;
    }

    /**
     * Returns the stable mechanic identifier used to distinguish floor pickup collection
     * within a DEPTHS {@code RuleSet}. Guaranteed non-null and constant across instances,
     * assuming pickup collection is evaluated only when the hero lands on a cell.
     *
     * @return the constant identifier {@code "PICKUP"}
     */
    @Override
    public String id() {
        return "PICKUP";
    }

    /**
     * Collects any pickup standing on the hero's post-cell-effect position.
     *
     * @param s current game state
     * @param c turn context
     */
    @Override
    public void onHeroLanded(GameState s, TurnContext c) {
        Hero hero = s.getHero();
        Position pos = hero.getPosition();

        for (Iterator<Pickup> it = s.getPickups().iterator(); it.hasNext(); ) {
            Pickup pickup = it.next();
            if (!pickup.position().equals(pos)) {
                continue;
            }
            it.remove();
            if (pickup.kind() == PickupKind.PICKAXE) {
                hero.setPickaxeCharges(hero.getPickaxeCharges() + cfg.pickaxeCharges());
                c.emit(new PickupCollectedEvent(
                    s.getGameId(), PickupKind.PICKAXE.name(), pos, hero.getPickaxeCharges()));
            } else if (pickup.kind() == PickupKind.ANKH) {
                hero.addEffect(Effects.SUN_BLESSED, cfg.ankhTurns());
                c.emit(new PickupCollectedEvent(
                    s.getGameId(), PickupKind.ANKH.name(), pos, hero.getPickaxeCharges()));
                c.emit(new EffectAppliedEvent(
                    s.getGameId(), Effects.SUN_BLESSED, cfg.ankhTurns()));
            }
        }
    }
}
