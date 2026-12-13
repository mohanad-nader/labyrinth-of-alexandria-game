package com.alexu.cse223.labyrinth.domain.mechanic;

import com.alexu.cse223.labyrinth.domain.events.CaveInStruckEvent;
import com.alexu.cse223.labyrinth.domain.events.CaveInWarnedEvent;
import com.alexu.cse223.labyrinth.domain.events.EnemySlainEvent;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Hazard;
import com.alexu.cse223.labyrinth.domain.model.Pickup;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * DEPTHS mechanic: telegraphs impending cave-ins with warning turns, collapses threatened
 * floor cells into {@link CellType#RUBBLE}, and inflicts life loss if the hero is caught underneath.
 */
public class CaveInMechanic implements TurnMechanic {

    private static final int DUST_RADIUS = 2;

    private final DepthsConfig cfg;

    /**
     * Creates a cave-in mechanic driven by {@link DepthsConfig}.
     *
     * @param cfg balance config, non-null
     */
    public CaveInMechanic(DepthsConfig cfg) {
        this.cfg = cfg;
    }

    /**
     * Returns the stable mechanic identifier used to distinguish the cave-in hazard rule
     * within a DEPTHS {@code RuleSet}. Guaranteed non-null and constant across instances;
     * assumes {@code LampGutterMechanic} (when active) runs after this mechanic in the same turn.
     *
     * @return the constant identifier {@code "CAVE_IN"}
     */
    @Override
    public String id() {
        return "CAVE_IN";
    }

    /**
     * Advances pending cave-in warnings, collapses hazards reaching zero, and schedules new
     * warnings when {@code turnNumber >= nextCaveInTurn}.
     *
     * @param s current game state
     * @param c turn context
     */
    @Override
    public void onTurnEnd(GameState s, TurnContext c) {
        if (s.getNextCaveInTurn() <= 0) {
            s.setNextCaveInTurn(cfg.caveInFirstTurn());
        }

        if (collapseDueHazards(s, c)) {
            return;
        }

        if (!s.isTutorial() && !s.isFinished() && s.getTurnNumber() >= s.getNextCaveInTurn() && s.getHazards().isEmpty()) {
            warnNewCaveIn(s, c);
        }
    }

    private boolean collapseDueHazards(GameState s, TurnContext c) {
        List<Hazard> due = new ArrayList<>();
        for (Hazard hazard : s.getHazards()) {
            hazard.tick();
            if (hazard.getTurnsLeft() <= 0) {
                due.add(hazard);
            }
        }
        if (due.isEmpty()) {
            return false;
        }

        s.getHazards().removeAll(due);

        Position heroPos = s.getHero().getPosition();
        List<Position> collapsedCells = new ArrayList<>();
        List<Position> rubbleCells = new ArrayList<>();
        boolean crushedHero = false;
        boolean dust = false;

        for (Hazard hazard : due) {
            Position pos = hazard.getPosition();
            collapsedCells.add(pos);
            if (heroPos.equals(pos)) {
                crushedHero = true;
            }
            if (heroPos.manhattanDistance(pos) <= DUST_RADIUS) {
                dust = true;
            }
            if (s.getMaze().getCell(pos).getType() == CellType.FLOOR) {
                s.getMaze().setCellType(pos, CellType.RUBBLE);
                rubbleCells.add(pos);
                displaceOrSlayEnemies(s, pos, c);
            }
        }

        c.emit(new CaveInStruckEvent(s.getGameId(), collapsedCells, rubbleCells, crushedHero, dust));

        if (crushedHero) {
            return c.loseLife("CAVE_IN");
        }
        return false;
    }

    private void displaceOrSlayEnemies(GameState s, Position pos, TurnContext c) {
        for (Enemy enemy : s.enemiesAt(pos)) {
            Optional<Position> free = s.freeNeighbourFor(enemy);
            if (free.isPresent()) {
                enemy.moveTo(free.get());
            } else {
                s.slay(enemy, cfg.respawnDelay());
                c.emit(new EnemySlainEvent(s.getGameId(), enemy.getId(), pos));
            }
        }
    }

    private void warnNewCaveIn(GameState s, TurnContext c) {
        Set<Position> excluded = new HashSet<>();
        for (Enemy enemy : s.getEnemies()) {
            excluded.add(enemy.getPosition());
        }
        for (Gem gem : s.getActiveGems()) {
            if (!gem.isCollected()) {
                excluded.add(gem.getPosition());
            }
        }
        for (Pickup pickup : s.getPickups()) {
            excluded.add(pickup.position());
        }
        for (Hazard hazard : s.getHazards()) {
            excluded.add(hazard.getPosition());
        }

        List<Position> wideCandidates = new ArrayList<>();
        List<Position> candidates = new ArrayList<>();
        for (Position floor : s.getMaze().getFloorPositions()) {
            if (!excluded.contains(floor)) {
                candidates.add(floor);
                if (s.getMaze().getWalkableNeighboursForEnemy(floor).size() >= 3) {
                    wideCandidates.add(floor);
                }
            }
        }
        List<Position> pool = !wideCandidates.isEmpty() ? wideCandidates : candidates;

        List<Position> selected = new ArrayList<>();
        int count = Math.min(cfg.caveInCells(), pool.size());
        for (int i = 0; i < count; i++) {
            selected.add(pool.remove(c.rng().nextInt(pool.size())));
        }

        if (!selected.isEmpty()) {
            for (Position pos : selected) {
                s.getHazards().add(new Hazard(pos, cfg.caveInWarning()));
            }
            c.emit(new CaveInWarnedEvent(s.getGameId(), selected, cfg.caveInWarning()));
            int span = Math.max(1, cfg.caveInIntervalMax() - cfg.caveInIntervalMin() + 1);
            int interval = cfg.caveInIntervalMin() + c.rng().nextInt(span);
            s.setNextCaveInTurn(s.getTurnNumber() + interval);
        }
    }
}
