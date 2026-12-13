package com.alexu.cse223.labyrinth.domain.mechanic;

import com.alexu.cse223.labyrinth.domain.events.EnemyRespawnedEvent;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.model.RespawnEntry;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.rules.TurnMechanic;
import java.util.ArrayList;
import java.util.List;

/**
 * DEPTHS mechanic: ticks down slain enemies in the respawn queue and returns them to their spawn
 * coordinate once the delay expires and the spawn cell is free.
 */
public class EnemyRespawnMechanic implements TurnMechanic {

    /**
     * Returns the stable mechanic identifier used to distinguish slain guardian respawning
     * within a DEPTHS {@code RuleSet}. Guaranteed non-null and constant across instances;
     * respawn timers decrement each turn down to zero without going negative.
     *
     * @return the constant identifier {@code "ENEMY_RESPAWN"}
     */
    @Override
    public String id() {
        return "ENEMY_RESPAWN";
    }

    /**
     * Ticks each pending respawn and returns ready enemies whose spawn cells are open and unoccupied.
     *
     * @param s current game state
     * @param c turn context
     */
    @Override
    public void onTurnEnd(GameState s, TurnContext c) {
        if (s.isFinished() || s.isTutorial()) {
            return;
        }
        List<RespawnEntry> ready = new ArrayList<>();
        for (RespawnEntry entry : s.getRespawns()) {
            entry.tick();
            if (entry.getTurnsLeft() <= 0) {
                ready.add(entry);
            }
        }

        for (RespawnEntry entry : ready) {
            Enemy enemy = entry.getEnemy();
            Position spawn = enemy.getSpawnPosition();
            if (canRespawnAt(s, spawn)) {
                while (enemy.consumeStagger()) {
                    // Freshly respawned enemies start without leftover stagger.
                }
                enemy.moveTo(spawn);
                s.getEnemies().add(enemy);
                s.getRespawns().remove(entry);
                c.emit(new EnemyRespawnedEvent(s.getGameId(), enemy.getId(), spawn));
            }
        }
    }

    private static boolean canRespawnAt(GameState s, Position spawn) {
        return s.getMaze().getCell(spawn).isWalkableByEnemy()
            && !s.getHero().getPosition().equals(spawn)
            && s.enemyAt(spawn).isEmpty();
    }
}
