package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.events.RubbleClearedEvent;
import com.alexu.cse223.labyrinth.domain.events.StruckEvent;
import com.alexu.cse223.labyrinth.domain.events.WallBrokenEvent;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.Optional;

/** Command STRIKE: hit the cell in front of the hero (its facing): an enemy, a cracked wall or rubble. */
public final class StrikeAction implements HeroAction {
    private final DepthsConfig cfg;

    /**
     * Creates a strike; the target is always the cell the hero faces.
     *
     * @param spec the player's request (its direction is ignored)
     * @param cfg  balance numbers
     */
    public StrikeAction(ActionSpec spec, DepthsConfig cfg) {
        this.cfg = cfg;
    }

    /** @return "STRIKE" */
    @Override
    public String type() {
        return "STRIKE";
    }

    /**
     * Rejects a strike off the grid, or at a cracked wall when no pickaxe charge is left.
     *
     * @param s current game state
     * @throws IllegalArgumentException if there is nothing to strike or a pickaxe is needed
     */
    @Override
    public void validate(GameState s) {
        Hero h = s.getHero();
        Position t = h.getPosition().move(h.getFacing());
        if (!s.getMaze().isInBounds(t)) {
            throw new IllegalArgumentException("Nothing to strike: edge of the map");
        }
        if (s.getMaze().getCell(t).getType() == CellType.CRACKED_WALL && h.getPickaxeCharges() == 0) {
            throw new IllegalArgumentException("Cracked wall needs a pickaxe");
        }
    }

    /**
     * Strikes the faced cell. An enemy there is staggered for 1 turn, knocked back one cell if that
     * cell is free, and the hero gains 1 soul. A cracked wall becomes FLOOR and costs a pickaxe charge.
     * Rubble becomes FLOOR for free, so the hero can never be soft-locked. Always emits {@code Struck}.
     *
     * @param s current game state
     * @param c turn context
     * @return empty: a strike never moves the hero
     */
    @Override
    public Optional<Position> execute(GameState s, TurnContext c) {
        Hero h = s.getHero();
        Position from = h.getPosition();
        Position t = from.move(h.getFacing());
        Maze m = s.getMaze();
        Optional<Enemy> hit = s.enemyAt(t);
        String result = "WHIFF";
        String enemyId = null;
        if (hit.isPresent()) {
            Enemy e = hit.get();
            enemyId = e.getId();
            result = "ENEMY";
            h.addSoul(1, cfg.soulMax());
            if (e.getStaggered() > 0) {
                s.slay(e, cfg.respawnDelay());
                c.emit(new com.alexu.cse223.labyrinth.domain.events.EnemySlainEvent(s.getGameId(), e.getId(), t));
            } else {
                e.stagger(1);
                Position back = t.move(h.getFacing());              // knockback one cell if free
                if (m.isInBounds(back) && m.getCell(back).isWalkableByEnemy() && s.enemyAt(back).isEmpty()) {
                    e.moveTo(back);
                }
            }
        } else if (m.getCell(t).getType() == CellType.CRACKED_WALL) {
            m.setCellType(t, CellType.FLOOR);
            h.useCharge();
            result = "WALL";
            c.emit(new WallBrokenEvent(s.getGameId(), t, h.getPickaxeCharges()));
        } else if (m.getCell(t).getType() == CellType.RUBBLE) {
            m.setCellType(t, CellType.FLOOR);
            result = "RUBBLE";
            c.emit(new RubbleClearedEvent(s.getGameId(), t));
        }
        c.emit(new StruckEvent(s.getGameId(), from, t, result, enemyId));
        return Optional.empty();
    }
}
