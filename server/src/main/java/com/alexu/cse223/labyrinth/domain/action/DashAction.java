package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.events.DashedEvent;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Command DASH: the hero leaps exactly two cells, skipping the middle one (wells and loopholes included). */
public final class DashAction implements HeroAction {
    private final Direction dir;
    private final DepthsConfig cfg;

    /**
     * Creates a dash in the requested direction.
     *
     * @param spec the player's request; its direction must be non-null
     * @param cfg  balance numbers (cooldown, respawn delay, soul cap)
     * @throws IllegalArgumentException if the direction is null
     */
    public DashAction(ActionSpec spec, DepthsConfig cfg) {
        if (spec.direction() == null) {
            throw new IllegalArgumentException("Dash needs a direction");
        }
        this.dir = spec.direction();
        this.cfg = cfg;
    }

    /** @return "DASH" */
    @Override
    public String type() {
        return "DASH";
    }

    /**
     * Rejects a dash that is on cooldown, or whose middle or landing cell is off-grid or solid.
     *
     * @param s current game state
     * @throws IllegalArgumentException if the dash is on cooldown or blocked
     */
    @Override
    public void validate(GameState s) {
        Hero h = s.getHero();
        if (h.getDashCooldown() > 0) {
            throw new IllegalArgumentException("Dash on cooldown: " + h.getDashCooldown() + " turns");
        }
        Position mid = h.getPosition().move(dir);
        Position to = mid.move(dir);
        Maze m = s.getMaze();
        if (!m.isInBounds(mid) || !m.isInBounds(to)
                || !m.getCell(mid).isWalkableByHero() || !m.getCell(to).isWalkableByHero()) {
            throw new IllegalArgumentException("Dash blocked: both cells ahead must be open");
        }
    }

    /**
     * Moves the hero two cells and starts the cooldown. A SUN_BLESSED hero slays every enemy on the
     * jumped cell. Emits {@code Dashed} instead of {@code HeroMoved}; the engine then applies the
     * landing cell's effects.
     *
     * @param s current game state
     * @param c turn context
     * @return the landing cell
     */
    @Override
    public Optional<Position> execute(GameState s, TurnContext c) {
        Hero h = s.getHero();
        Position from = h.getPosition();
        Position mid = from.move(dir);
        Position to = mid.move(dir);
        List<String> slain = new ArrayList<>();
        if (h.hasEffect(Effects.SUN_BLESSED)) {
            for (Enemy e : s.enemiesAt(mid)) {
                s.slay(e, cfg.respawnDelay());
                h.addSoul(1, cfg.soulMax());
                slain.add(e.getId());
            }
        }
        h.moveTo(to);
        h.setFacing(dir);
        h.setDashCooldown(cfg.dashCooldown());
        c.emit(new DashedEvent(s.getGameId(), from, to, mid, slain));
        return Optional.of(to);
    }
}
