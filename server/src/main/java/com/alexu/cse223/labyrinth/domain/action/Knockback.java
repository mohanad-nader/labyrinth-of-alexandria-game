package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.model.Shove;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pushes an enemy one cell along a direction, shoving every enemy in the way one cell as well.
 *
 * <p>An enemy moves to the cell straight ahead when that cell is open ground and either empty or held by an
 * enemy that can itself be shoved. When the straight cell is blocked (a wall, a hazard, the edge of the map,
 * or a line of enemies jammed against one) the enemy slips into a free cell beside it instead, so a corridor
 * that bends still carries it round the corner. With no free side cell either, it stays where it is.
 */
public final class Knockback {

    private Knockback() {
    }

    /**
     * Knocks {@code target} one cell in {@code direction} and moves whoever stands in its way.
     * Enemies are moved from the front of the line to the back, so each lands on a cell that is already free.
     *
     * @param s         game state to change
     * @param target    the enemy that was hit
     * @param direction the way it is pushed (away from the hero)
     * @return every enemy that moved, furthest from the hero first; empty if the target could not move
     */
    public static List<Shove> push(GameState s, Enemy target, Direction direction) {
        List<Shove> shoves = new ArrayList<>();
        shove(s, target, direction, shoves);
        return shoves;
    }

    /** Moves one enemy, shoving the enemy ahead of it first when that is what frees its straight cell. */
    private static boolean shove(GameState s, Enemy e, Direction direction, List<Shove> shoves) {
        Position ahead = e.getPosition().move(direction);
        if (isOpen(s, ahead) && clearAhead(s, ahead, direction, shoves)) {
            relocate(e, ahead, shoves);
            return true;
        }
        for (Direction side : direction.perpendiculars()) {
            Position beside = e.getPosition().move(side);
            if (isOpen(s, beside) && s.enemyAt(beside).isEmpty()) {
                relocate(e, beside, shoves);
                return true;
            }
        }
        return false;
    }

    /** True if the cell is empty, or its enemy was shoved out of it. */
    private static boolean clearAhead(GameState s, Position cell, Direction direction, List<Shove> shoves) {
        Optional<Enemy> blocker = s.enemyAt(cell);
        return blocker.isEmpty() || shove(s, blocker.get(), direction, shoves);
    }

    /** A cell an enemy may be pushed onto: ordinary enemy ground that the hero is not standing on. */
    private static boolean isOpen(GameState s, Position p) {
        return s.getMaze().isInBounds(p)
            && s.getMaze().getCell(p).isWalkableByEnemy()
            && !p.equals(s.getHero().getPosition());
    }

    private static void relocate(Enemy e, Position to, List<Shove> shoves) {
        Position from = e.getPosition();
        e.moveTo(to);
        shoves.add(new Shove(e.getId(), from, to));
    }
}
