package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.events.DashedEvent;
import com.alexu.cse223.labyrinth.domain.events.StruckEvent;
import com.alexu.cse223.labyrinth.domain.events.TeleportedEvent;
import com.alexu.cse223.labyrinth.domain.events.WallBrokenEvent;
import com.alexu.cse223.labyrinth.domain.model.Cell;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Compass;
import com.alexu.cse223.labyrinth.domain.model.Decoy;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Obstacle;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Command SPECIAL (DEPTHS): activates the selected character's special ability (5-turn cooldown).
 */
public final class SpecialAction implements HeroAction {
    public static final int SPECIAL_COOLDOWN = 5;
    public static final int OBSTACLE_DURATION = 4;
    public static final int DECOY_DURATION = 6;

    private final ActionSpec spec;

    public SpecialAction(ActionSpec spec) {
        this.spec = spec;
    }

    @Override
    public String type() {
        return "SPECIAL";
    }

    @Override
    public void validate(GameState s) {
        Hero h = s.getHero();
        if (h.getCharacterId().isBlank()) {
            throw new IllegalArgumentException("No character special ability selected");
        }
        if (h.getSpecialCooldown() > 0) {
            throw new IllegalArgumentException("Special ability ready in " + h.getSpecialCooldown() + " turn(s)");
        }
        switch (h.getCharacterId()) {
            case "badr" -> validateBadr(s, h);
            case "ziad" -> validateZiad(s, h);
            case "smasher" -> validateMohanad(s, h);
            case "adham" -> { /* always valid at hero's current position */ }
            case "omar" -> validateOmar(s, h);
            default -> throw new IllegalArgumentException("Unknown character: " + h.getCharacterId());
        }
    }

    @Override
    public Optional<Position> execute(GameState s, TurnContext c) {
        Hero h = s.getHero();
        return switch (h.getCharacterId()) {
            case "badr" -> executeBadr(s, h, c);
            case "ziad" -> executeZiad(s, h);
            case "smasher" -> executeMohanad(s, h, c);
            case "adham" -> executeAdham(s, h);
            case "omar" -> executeOmar(s, h, c);
            default -> Optional.empty();
        };
    }

    private void validateBadr(GameState s, Hero h) {
        Direction dir = spec.direction() != null ? spec.direction() : h.getFacing();
        Position mid = h.getPosition().move(dir);
        Position to = mid.move(dir);
        Maze m = s.getMaze();
        if (!m.isInBounds(mid) || !m.isInBounds(to)) {
            throw new IllegalArgumentException("Jump blocked: off-grid");
        }
        CellType midType = m.getCell(mid).getType();
        if (midType == CellType.WALL || midType == CellType.CRACKED_WALL) {
            throw new IllegalArgumentException("Jump blocked: cannot jump through a wall");
        }
        if (!m.getCell(to).isWalkableByHero() || s.hasObstacleAt(to)) {
            throw new IllegalArgumentException("Jump blocked: landing cell must be open");
        }
    }

    private Optional<Position> executeBadr(GameState s, Hero h, TurnContext c) {
        Direction dir = spec.direction() != null ? spec.direction() : h.getFacing();
        Position from = h.getPosition();
        Position mid = from.move(dir);
        Position to = mid.move(dir);
        h.moveTo(to);
        h.setFacing(dir);
        h.setSpecialCooldown(SPECIAL_COOLDOWN);
        c.emit(new DashedEvent(s.getGameId(), from, to, mid, List.of()));
        return Optional.of(to);
    }

    private void validateZiad(GameState s, Hero h) {
        Position behind = h.getPosition().move(h.getFacing().opposite());
        Maze m = s.getMaze();
        if (!m.isInBounds(behind) || !m.getCell(behind).isWalkableByHero()
                || s.hasObstacleAt(behind) || s.enemyAt(behind).isPresent()) {
            throw new IllegalArgumentException("Cannot place obstacle behind you");
        }
    }

    private Optional<Position> executeZiad(GameState s, Hero h) {
        Position behind = h.getPosition().move(h.getFacing().opposite());
        s.getObstacles().add(new Obstacle(behind, OBSTACLE_DURATION));
        h.setSpecialCooldown(SPECIAL_COOLDOWN);
        return Optional.empty();
    }

    private void validateMohanad(GameState s, Hero h) {
        if (h.getRiftCharges() <= 0) {
            throw new IllegalArgumentException("Rift Gun is empty: collect a gem to teleport");
        }
        if (portalPositions(s, h.getPosition()).isEmpty()) {
            throw new IllegalArgumentException("No portals in this labyrinth");
        }
    }

    private Optional<Position> executeMohanad(GameState s, Hero h, TurnContext c) {
        List<Position> portals = portalPositions(s, h.getPosition());
        h.useRift();
        Position from = h.getPosition();
        Position dest = portals.get(c.rng().nextInt(portals.size()));
        h.moveTo(dest);
        h.setSpecialCooldown(SPECIAL_COOLDOWN);
        double bearing = Compass.computeNearestExitBearing(s.getMaze(), dest);
        c.emit(new TeleportedEvent(s.getGameId(), from, dest, bearing, Compass.bearingToCardinal(bearing)));
        return Optional.empty();
    }

    private List<Position> portalPositions(GameState s, Position heroPos) {
        Maze m = s.getMaze();
        List<Position> all = new ArrayList<>();
        List<Position> others = new ArrayList<>();
        for (int y = 0; y < m.getHeight(); y++) {
            for (int x = 0; x < m.getWidth(); x++) {
                Position p = new Position(x, y);
                if (m.getCell(p).getType() == CellType.LOOPHOLE) {
                    all.add(p);
                    if (!p.equals(heroPos)) {
                        others.add(p);
                    }
                }
            }
        }
        return others.isEmpty() ? all : others;
    }

    private Optional<Position> executeAdham(GameState s, Hero h) {
        s.setDecoy(new Decoy(h.getPosition(), DECOY_DURATION));
        h.setSpecialCooldown(SPECIAL_COOLDOWN);
        return Optional.empty();
    }

    private void validateOmar(GameState s, Hero h) {
        Position target = h.getPosition().move(h.getFacing());
        Maze m = s.getMaze();
        if (!m.isInBounds(target)) {
            throw new IllegalArgumentException("Nothing ahead to break");
        }
        CellType type = m.getCell(target).getType();
        if (type == CellType.CRACKED_WALL) {
            return;
        }
        if (type == CellType.WALL) {
            if (isBorder(m, target)) {
                throw new IllegalArgumentException("Cannot break outer perimeter wall");
            }
            if (h.getPickaxeCharges() <= 0) {
                throw new IllegalArgumentException("Solid wall needs a pickaxe");
            }
            return;
        }
        throw new IllegalArgumentException("Face a wall to break it");
    }

    private Optional<Position> executeOmar(GameState s, Hero h, TurnContext c) {
        Position target = h.getPosition().move(h.getFacing());
        Cell cell = s.getMaze().getCell(target);
        if (cell.getType() == CellType.WALL) {
            h.useCharge();
        }
        cell.breakToFloor();
        h.setSpecialCooldown(SPECIAL_COOLDOWN);
        c.emit(new WallBrokenEvent(s.getGameId(), target, h.getPickaxeCharges()));
        c.emit(new StruckEvent(s.getGameId(), h.getPosition(), target, "WALL", null, List.of()));
        return Optional.empty();
    }

    public static boolean isBorder(Maze m, Position p) {
        return p.getX() <= 0 || p.getY() <= 0 || p.getX() >= m.getWidth() - 1 || p.getY() >= m.getHeight() - 1;
    }
}
