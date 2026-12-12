package com.alexu.cse223.labyrinth.domain.rules;

import com.alexu.cse223.labyrinth.domain.events.EnemySlainEvent;
import com.alexu.cse223.labyrinth.domain.events.ParriedEvent;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.Optional;

/** DEPTHS contact rules: SUN_BLESSED slays, a braced hero parries, otherwise the hero is hit. */
public final class DepthsContactResolver implements ContactResolver {
    private final DepthsConfig cfg;

    /**
     * Creates a resolver using the DEPTHS balance numbers.
     *
     * @param cfg balance config, non-null
     */
    public DepthsContactResolver(DepthsConfig cfg) {
        this.cfg = cfg;
    }

    /**
     * {@inheritDoc}
     * A SUN_BLESSED hero slays the enemy. A braced hero knocks it to a free neighbour, staggers it
     * for 2 turns and gains 2 soul; with no free neighbour the enemy shatters instead.
     *
     * @param s     current game state
     * @param enemy enemy standing on the hero's cell
     * @param c     turn context
     * @return ENEMY_SLAIN, ENEMY_STAGGERED, or HERO_HIT
     */
    @Override
    public ContactOutcome resolve(GameState s, Enemy enemy, TurnContext c) {
        Hero h = s.getHero();
        if (h.hasEffect(Effects.SUN_BLESSED)) {
            return slay(s, enemy, c);
        }
        if (enemy.getStaggered() > 0) {
            return ContactOutcome.ENEMY_STAGGERED;   // stunned guardians cannot harm the hero; you can pass them
        }
        if (h.isBraced()) {
            Optional<Position> free = s.freeNeighbourFor(enemy);
            if (free.isEmpty()) {
                return slay(s, enemy, c);   // nowhere to knock back: it shatters
            }
            Position from = enemy.getPosition();
            enemy.moveTo(free.get());
            enemy.stagger(2);
            h.addSoul(2, cfg.soulMax());
            c.emit(new ParriedEvent(s.getGameId(), enemy.getId(), from, free.get(), 2));
            return ContactOutcome.ENEMY_STAGGERED;
        }
        return ContactOutcome.HERO_HIT;
    }

    private ContactOutcome slay(GameState s, Enemy e, TurnContext c) {
        s.slay(e, cfg.respawnDelay());
        s.getHero().addSoul(1, cfg.soulMax());
        c.emit(new EnemySlainEvent(s.getGameId(), e.getId(), e.getPosition()));
        return ContactOutcome.ENEMY_SLAIN;
    }
}
