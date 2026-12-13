package com.alexu.cse223.labyrinth.domain.rules;

import com.alexu.cse223.labyrinth.domain.events.EnemySlainEvent;
import com.alexu.cse223.labyrinth.domain.events.ParriedEvent;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;

/** DEPTHS contact rules: SUN_BLESSED slays, a braced hero parries (stuns the enemy on its own cell and turns to face it), otherwise the hero is hit. */
public final class DepthsContactResolver implements ContactResolver {
    /** Turns a parried enemy stays stunned. */
    private static final int PARRY_STUN_TURNS = 2;
    /** Soul a successful parry gives. */
    private static final int PARRY_SOUL = 2;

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
     * A SUN_BLESSED hero slays the enemy. A braced hero parries it (see {@link #parry}). An enemy that is
     * already stunned is harmless and is not parried again.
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
            return parry(s, enemy, c);
        }
        return ContactOutcome.HERO_HIT;
    }

    /**
     * {@inheritDoc}
     * A braced hero parries the enemy right away, so it never gets to stand on the hero's cell. A SUN_BLESSED
     * hero slays instead and an already stunned enemy is passed, so those are left to {@link #resolve}.
     */
    @Override
    public boolean repelsApproach(GameState s, Enemy enemy, TurnContext c) {
        Hero h = s.getHero();
        if (!h.isBraced() || h.hasEffect(Effects.SUN_BLESSED) || enemy.getStaggered() > 0) {
            return false;
        }
        parry(s, enemy, c);
        return true;
    }

    /**
     * Stuns the enemy on the cell it stepped in from (the step is undone) and turns the hero to face it.
     * If the enemy did not step in from a neighbouring cell there is nothing to undo, so it stays where it is
     * and the hero keeps its facing.
     */
    private ContactOutcome parry(GameState s, Enemy enemy, TurnContext c) {
        Hero h = s.getHero();
        if (h.getPosition().directionTo(enemy.getPreviousPosition()).isPresent()) {
            enemy.undoMove();
        }
        h.getPosition().directionTo(enemy.getPosition()).ifPresent(h::setFacing);
        enemy.stagger(PARRY_STUN_TURNS);
        h.addSoul(PARRY_SOUL, cfg.soulMax());
        c.emit(new ParriedEvent(s.getGameId(), enemy.getId(), h.getPosition(), h.getFacing(), PARRY_STUN_TURNS));
        return ContactOutcome.ENEMY_STAGGERED;
    }

    private ContactOutcome slay(GameState s, Enemy e, TurnContext c) {
        s.slay(e, cfg.respawnDelay());
        s.getHero().addSoul(1, cfg.soulMax());
        c.emit(new EnemySlainEvent(s.getGameId(), e.getId(), e.getPosition()));
        return ContactOutcome.ENEMY_SLAIN;
    }
}
