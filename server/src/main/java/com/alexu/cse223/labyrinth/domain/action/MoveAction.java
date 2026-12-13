package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.events.HeroMovedEvent;
import com.alexu.cse223.labyrinth.domain.model.Compass;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.Optional;

/** Command: the hero steps one cell. The only action in the CLASSIC rule set. */
public final class MoveAction implements HeroAction {
    private final Direction dir;

    /**
     * Creates a move in the requested direction.
     *
     * @param spec the player's request; its direction must be non-null
     * @throws IllegalArgumentException if the direction is null
     */
    public MoveAction(ActionSpec spec) {
        if (spec.direction() == null) {
            throw new IllegalArgumentException("Direction must not be null");
        }
        this.dir = spec.direction();
    }

    /** @return "MOVE" */
    @Override
    public String type() {
        return "MOVE";
    }

    /**
     * Rejects a step off the grid or into solid terrain (WALL, CRACKED_WALL, RUBBLE) without mutating anything.
     *
     * @param s current game state
     * @throws IllegalArgumentException if the destination is off-grid or solid
     */
    @Override
    public void validate(GameState s) {
        Position from = s.getHero().getPosition();
        Position to = from.move(dir);
        Maze maze = s.getMaze();
        if (!maze.isInBounds(to) || !maze.getCell(to).isWalkableByHero() || s.hasObstacleAt(to)) {
            throw new IllegalArgumentException(
                "Illegal move " + dir + " from " + from + " to " + to + ": wall or off-grid");
        }
    }

    /**
     * Moves the hero one cell, turns it to face the direction and emits {@code HeroMoved}.
     *
     * @param s current game state
     * @param c turn context
     * @return the cell the hero landed on
     */
    @Override
    public Optional<Position> execute(GameState s, TurnContext c) {
        Hero h = s.getHero();
        Position from = h.getPosition();
        Position to = from.move(dir);
        h.moveTo(to);
        h.setFacing(dir);
        double bearing = Compass.computeNearestExitBearing(s.getMaze(), to);
        c.emit(new HeroMovedEvent(s.getGameId(), from, to, dir, bearing, Compass.bearingToCardinal(bearing)));
        return Optional.of(to);
    }
}
