package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.events.EnemySlainEvent;
import com.alexu.cse223.labyrinth.domain.events.RubbleClearedEvent;
import com.alexu.cse223.labyrinth.domain.events.StruckEvent;
import com.alexu.cse223.labyrinth.domain.events.WallBrokenEvent;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.model.Shove;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.List;
import java.util.Optional;

/** Command STRIKE: hit the cell in front of the hero (its facing): an enemy, a cracked wall or rubble. */
public final class StrikeAction implements HeroAction {
    /** Turns a struck enemy stays staggered. */
    private static final int STRIKE_STAGGER_TURNS = 1;
    /** Soul a strike on an enemy gives. */
    private static final int STRIKE_SOUL = 1;

    private final DepthsConfig cfg;

    /**
     * Creates a strike; the target is always the cell the hero faces.
     *
     * @param cfg balance numbers
     */
    public StrikeAction(DepthsConfig cfg) {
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
        if (s.getMaze().getCell(t).getType() == CellType.CRACKED_WALL
                && !h.isCharacter("omar")
                && h.getPickaxeCharges() == 0) {
            throw new IllegalArgumentException("Cracked wall needs a pickaxe");
        }
    }

    /**
     * Strikes the faced cell. An enemy there gives the hero 1 soul and is staggered for 1 turn and knocked
     * back one cell, shoving any enemies behind it (see {@link Knockback}); an enemy that is already staggered
     * is slain instead. A cracked wall becomes FLOOR and costs a pickaxe charge. Rubble becomes FLOOR for
     * free, so the hero can never be soft-locked. Always emits {@code Struck}, after any other event the
     * strike caused.
     *
     * @param s current game state
     * @param c turn context
     * @return empty: a strike never moves the hero
     */
    @Override
    public Optional<Position> execute(GameState s, TurnContext c) {
        Hero h = s.getHero();
        Position from = h.getPosition();
        Position target = from.move(h.getFacing());
        StruckEvent struck = s.enemyAt(target)
            .map(enemy -> hitEnemy(s, c, enemy, target))
            .orElseGet(() -> hitTerrain(s, c, target));
        c.emit(struck);
        return Optional.empty();
    }

    private StruckEvent hitEnemy(GameState s, TurnContext c, Enemy enemy, Position target) {
        Hero h = s.getHero();
        h.addSoul(STRIKE_SOUL, cfg.soulMax());
        List<Shove> shoves = List.of();
        if (enemy.getStaggered() > 0) {
            s.slay(enemy, cfg.respawnDelay());
            c.emit(new EnemySlainEvent(s.getGameId(), enemy.getId(), target));
        } else {
            enemy.stagger(STRIKE_STAGGER_TURNS);
            shoves = Knockback.push(s, enemy, h.getFacing());
        }
        return new StruckEvent(s.getGameId(), h.getPosition(), target, "ENEMY", enemy.getId(), shoves);
    }

    private StruckEvent hitTerrain(GameState s, TurnContext c, Position target) {
        Hero h = s.getHero();
        CellType type = s.getMaze().getCell(target).getType();
        String result = "WHIFF";
        if (type == CellType.CRACKED_WALL) {
            s.getMaze().setCellType(target, CellType.FLOOR);
            if (!h.isCharacter("omar")) {
                h.useCharge();
            }
            c.emit(new WallBrokenEvent(s.getGameId(), target, h.getPickaxeCharges()));
            result = "WALL";
        } else if (type == CellType.WALL && h.isCharacter("omar")
                && h.getSpecialCooldown() == 0 && h.getPickaxeCharges() > 0
                && !SpecialAction.isBorder(s.getMaze(), target)) {
            s.getMaze().getCell(target).breakToFloor();
            h.useCharge();
            h.setSpecialCooldown(SpecialAction.SPECIAL_COOLDOWN);
            c.emit(new WallBrokenEvent(s.getGameId(), target, h.getPickaxeCharges()));
            result = "WALL";
        } else if (type == CellType.RUBBLE) {
            s.getMaze().setCellType(target, CellType.FLOOR);
            c.emit(new RubbleClearedEvent(s.getGameId(), target));
            result = "RUBBLE";
        }
        return new StruckEvent(s.getGameId(), h.getPosition(), target, result, null, List.of());
    }
}
