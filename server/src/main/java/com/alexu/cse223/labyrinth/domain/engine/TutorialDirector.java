package com.alexu.cse223.labyrinth.domain.engine;

import com.alexu.cse223.labyrinth.domain.action.HeroAction;
import com.alexu.cse223.labyrinth.domain.creation.EntityFactory;
import com.alexu.cse223.labyrinth.domain.events.CaveInWarnedEvent;
import com.alexu.cse223.labyrinth.domain.events.StruckEvent;
import com.alexu.cse223.labyrinth.domain.model.Cell;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Hazard;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Pickup;
import com.alexu.cse223.labyrinth.domain.model.PickupKind;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.TurnContext;
import com.alexu.cse223.labyrinth.domain.strategy.ShortestPathChaseStrategy;
import java.util.List;

/**
 * Orchestrates the 8-wave interactive tutorial level ("tutorial" maze) inside the standard
 * {@link GameEngine} loop, resetting a wave on death and advancing when each objective is met.
 */
public final class TutorialDirector {
    private static final int W = 11;
    private static final int H = 8;

    private TutorialDirector() {}

    /**
     * Clears previous wave entities/terrain and configures {@code state} for tutorial {@code step} (1..8).
     */
    public static void initStep(GameState state, int step, EntityFactory factory) {
        state.setTutorialStep(step);
        state.getEnemies().clear();
        state.getActiveGems().clear();
        state.getPickups().clear();
        state.getHazards().clear();
        state.getRespawns().clear();
        state.getObstacles().clear();
        state.setDecoy(null);

        Hero hero = state.getHero();
        if (hero.getCharacterId().isBlank()) {
            hero.setCharacterId("ziad");
        }
        hero.setPickaxeCharges(0);
        while (hero.getRiftCharges() > 0) {
            hero.useRift();
        }
        hero.setDashCooldown(0);
        hero.setParryCooldown(0);
        hero.setSpecialCooldown(5);
        hero.setBraced(false);
        hero.getEffects().clear();
        while (hero.getLives() < 3) {
            hero.gainLife();
        }

        Maze maze = state.getMaze();
        for (int y = 1; y < H - 1; y++) {
            for (int x = 1; x < W - 1; x++) {
                maze.getCell(new Position(x, y)).resetType(CellType.FLOOR);
            }
        }
        maze.getCell(new Position(1, 1)).resetType(CellType.ENTRANCE);

        if (step == 1) {
            applyLayout(maze, new String[] {
                "WWWWWWWWWWW",
                "WE.P....W.W",
                "W.WWWWWWW.W",
                "W.....W.W.W",
                "WWW.WWWWW.W",
                "W.......W.W",
                "W.WWWWW.CXW",
                "WWWWWWWWWWW"
            });
            hero.moveTo(new Position(1, 1));
            hero.setFacing(Direction.RIGHT);
            state.getPickups().add(new Pickup(PickupKind.PICKAXE, new Position(3, 3)));
            return;
        }

        if (step == 2) {
            // Portal Escape: left trapped chamber with Portal A (4,3) -> right exit chamber Portal B (8,3) toward EXIT (9,5)
            applyLayout(maze, new String[] {
                "WWWWWWWWWWW",
                "W.....W...W",
                "W.W.W.W...W",
                "W...LWW.L.W",
                "W.W.W.W...W",
                "W.....W..XW",
                "W.....W...W",
                "WWWWWWWWWWW"
            });
            Cell portalA = maze.getCell(new Position(4, 3));
            Cell portalB = maze.getCell(new Position(8, 3));
            portalA.setPairedLoophole(portalB);
            portalB.setPairedLoophole(portalA);
            hero.moveTo(new Position(3, 3));
            hero.setFacing(Direction.RIGHT);
            state.getEnemies().add(factory.createEnemy("tut-e2-1", new Position(1, 3), new ShortestPathChaseStrategy()));
            state.getEnemies().add(factory.createEnemy("tut-e2-2", new Position(3, 1), new ShortestPathChaseStrategy()));
            state.getEnemies().add(factory.createEnemy("tut-e2-3", new Position(3, 5), new ShortestPathChaseStrategy()));
            state.getEnemies().add(factory.createEnemy("tut-e2-4", new Position(1, 1), new ShortestPathChaseStrategy()));
            state.getEnemies().add(factory.createEnemy("tut-e2-5", new Position(1, 5), new ShortestPathChaseStrategy()));
            state.getEnemies().add(factory.createEnemy("tut-e2-exit", new Position(7, 1), new ShortestPathChaseStrategy()));
            return;
        }

        // Thin-corridor labyrinth layout for combat & item waves (steps 3-8)
        applyLayout(maze, new String[] {
            "WWWWWWWWWWW",
            "W.W.W.W.W.W",
            "W.W.W.W.W.W",
            "W.........W",
            "W.W.W.W.W.W",
            "W.W.W.W.W.W",
            "W.........W",
            "WWWWWWWWWWW"
        });
        maze.getCell(new Position(1, 1)).resetType(CellType.ENTRANCE);

        switch (step) {
            case 3 -> {
                hero.moveTo(new Position(3, 3));
                hero.setFacing(Direction.RIGHT);
                state.getEnemies().add(factory.createEnemy("tut-e3", new Position(4, 3), new ShortestPathChaseStrategy()));
            }
            case 4 -> {
                hero.moveTo(new Position(3, 3));
                hero.setFacing(Direction.RIGHT);
                state.getEnemies().add(factory.createEnemy("tut-e4", new Position(4, 3), new ShortestPathChaseStrategy()));
            }
            case 5 -> {
                hero.moveTo(new Position(3, 3));
                hero.setFacing(Direction.RIGHT);
                state.getEnemies().add(factory.createEnemy("tut-e5", new Position(5, 3), new ShortestPathChaseStrategy()));
            }
            case 6 -> {
                hero.moveTo(new Position(5, 3));
                hero.setFacing(Direction.RIGHT);
                state.getActiveGems().add(factory.createGem(new Position(6, 3)));
                state.getEnemies().add(factory.createEnemy("tut-e6-1", new Position(3, 3), new ShortestPathChaseStrategy()));
                state.getEnemies().add(factory.createEnemy("tut-e6-2", new Position(8, 3), new ShortestPathChaseStrategy()));
            }
            case 7 -> {
                hero.moveTo(new Position(2, 3));
                hero.setFacing(Direction.RIGHT);
                state.getEnemies().add(factory.createEnemy("tut-e7", new Position(7, 3), new ShortestPathChaseStrategy()));
            }
            case 8 -> {
                hero.moveTo(new Position(3, 3));
                hero.setFacing(Direction.RIGHT);
                state.getPickups().add(new Pickup(PickupKind.ANKH, new Position(4, 3)));
                state.getEnemies().add(factory.createEnemy("tut-e8", new Position(6, 3), new ShortestPathChaseStrategy()));
            }
            case 9 -> {
                hero.moveTo(new Position(3, 3));
                hero.setFacing(Direction.RIGHT);
                hero.setSpecialCooldown(0);
                hero.setPickaxeCharges(1);
                hero.addRift(1, 3);
                if (hero.isCharacter("omar")) {
                    maze.getCell(new Position(4, 3)).resetType(CellType.WALL);
                }
                maze.getCell(new Position(7, 3)).resetType(CellType.LOOPHOLE);
                maze.getCell(new Position(9, 5)).resetType(CellType.LOOPHOLE);
                maze.getCell(new Position(7, 3)).setPairedLoophole(maze.getCell(new Position(9, 5)));
                maze.getCell(new Position(9, 5)).setPairedLoophole(maze.getCell(new Position(7, 3)));
            }
            default -> {
                // No-op
            }
        }
    }

    private static void applyLayout(Maze maze, String[] rows) {
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                CellType t = switch (rows[y].charAt(x)) {
                    case 'W' -> CellType.WALL;
                    case 'E' -> CellType.ENTRANCE;
                    case 'X' -> CellType.EXIT;
                    case 'P' -> CellType.WELL;
                    case 'C' -> CellType.CRACKED_WALL;
                    case 'L' -> CellType.LOOPHOLE;
                    default -> CellType.FLOOR;
                };
                maze.getCell(new Position(x, y)).resetType(t);
            }
        }
    }

    /**
     * Triggers the Step 1 falling-rock warning at (7, 6) when the hero steps onto (6, 5)
     * (two tiles before the rock spot), matching real cave-in mechanics.
     */
    public static void onHeroLanded(GameState state, TurnContext ctx) {
        if (state.getTutorialStep() != 1) {
            return;
        }
        Position rockPos = new Position(7, 6);
        if (state.getHero().getPosition().equals(new Position(6, 5))
                && state.getHazards().isEmpty()
                && state.getMaze().getCell(rockPos).getType() == CellType.FLOOR) {
            state.getHazards().add(new Hazard(rockPos, 3));
            ctx.emit(new CaveInWarnedEvent(state.getGameId(), List.of(rockPos), 3));
        }
    }

    /**
     * Checks if the current tutorial wave's objective has been met, advancing to the next wave
     * or resetting if the player used the wrong combat action in Step 3 or Step 4.
     *
     * @return true only when the final wave (step 8) is completed and the tutorial is WON
     */
    public static boolean checkStepCompletion(GameState state, HeroAction action, EntityFactory factory) {
        int step = state.getTutorialStep();
        switch (step) {
            case 1 -> {
                if (state.getHero().getPosition().equals(new Position(9, 6))) {
                    initStep(state, 2, factory);
                }
            }
            case 2 -> {
                if (state.getHero().getPosition().equals(new Position(9, 5))) {
                    initStep(state, 3, factory);
                }
            }
            case 3 -> {
                if ("PARRY".equals(action.type())) {
                    initStep(state, 3, factory);
                }
            }
            case 4 -> {
                if (state.getEnemies().isEmpty()) {
                    initStep(state, 5, factory);
                    return false;
                }
                boolean knockedBack = "STRIKE".equals(action.type())
                    && state.getLastTurnEvents().stream()
                        .anyMatch(ev -> ev instanceof StruckEvent se && "ENEMY".equals(se.getResult()));
                if (knockedBack) {
                    initStep(state, 4, factory);
                }
            }
            case 5 -> {
                if (state.getEnemies().isEmpty()) {
                    initStep(state, 6, factory);
                }
            }
            case 6 -> {
                boolean fired = state.getLastTurnEvents().stream()
                    .anyMatch(ev -> "RiftFired".equals(ev.getType()));
                if (fired) {
                    initStep(state, 7, factory);
                }
            }
            case 7 -> {
                if (state.getEnemies().isEmpty()) {
                    initStep(state, 8, factory);
                }
            }
            case 8 -> {
                if (state.getEnemies().isEmpty()) {
                    initStep(state, 9, factory);
                }
            }
            case 9 -> {
                if ("SPECIAL".equals(action.type())) {
                    return true;
                }
            }
            default -> {
                // No-op
            }
        }
        return false;
    }
}
