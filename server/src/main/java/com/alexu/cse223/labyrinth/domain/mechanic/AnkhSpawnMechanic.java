package com.alexu.cse223.labyrinth.domain.mechanic;

import com.alexu.cse223.labyrinth.domain.events.PickupSpawnedEvent;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Hazard;
import com.alexu.cse223.labyrinth.domain.model.Pickup;
import com.alexu.cse223.labyrinth.domain.model.PickupKind;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * DEPTHS mechanic: occasionally spawns an {@link PickupKind#ANKH} pickup on a free floor cell.
 */
public class AnkhSpawnMechanic implements TurnMechanic {

    private final DepthsConfig cfg;

    /**
     * Creates an Ankh spawn mechanic.
     *
     * @param cfg balance config supplying spawn probability
     */
    public AnkhSpawnMechanic(DepthsConfig cfg) {
        this.cfg = cfg;
    }

    /**
     * Returns the stable mechanic identifier used to distinguish the Ankh spawning rule
     * within a DEPTHS {@code RuleSet}. Guaranteed non-null and invariant across instances,
     * assuming the rule set contains at most one Ankh-spawning mechanic.
     *
     * @return the constant identifier {@code "ANKH_SPAWN"}
     */
    @Override
    public String id() {
        return "ANKH_SPAWN";
    }

    /**
     * Attempts to spawn one Ankh pickup on an unoccupied floor cell if none is currently on the board.
     *
     * @param s current game state
     * @param c turn context
     */
    @Override
    public void onTurnEnd(GameState s, TurnContext c) {
        if (s.isFinished() || s.isTutorial()) {
            return;
        }
        boolean ankhOnBoard = s.getPickups().stream().anyMatch(p -> p.kind() == PickupKind.ANKH);
        if (ankhOnBoard || c.rng().nextDouble() >= cfg.ankhP()) {
            return;
        }

        Set<Position> occupied = new HashSet<>();
        occupied.add(s.getHero().getPosition());
        for (Enemy enemy : s.getEnemies()) {
            occupied.add(enemy.getPosition());
        }
        for (Gem gem : s.getActiveGems()) {
            if (!gem.isCollected()) {
                occupied.add(gem.getPosition());
            }
        }
        for (Pickup pickup : s.getPickups()) {
            occupied.add(pickup.position());
        }
        for (Hazard hazard : s.getHazards()) {
            occupied.add(hazard.getPosition());
        }

        List<Position> candidates = new ArrayList<>();
        for (Position floor : s.getMaze().getFloorPositions()) {
            if (!occupied.contains(floor)) {
                candidates.add(floor);
            }
        }

        if (!candidates.isEmpty()) {
            Position pos = candidates.get(c.rng().nextInt(candidates.size()));
            s.getPickups().add(new Pickup(PickupKind.ANKH, pos));
            c.emit(new PickupSpawnedEvent(s.getGameId(), PickupKind.ANKH.name(), pos));
        }
    }
}
