package com.alexu.cse223.labyrinth.domain.creation;

import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Enemy;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Pickup;
import com.alexu.cse223.labyrinth.domain.model.PickupKind;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Places initial DEPTHS world elements (cracked shortcut walls and a pickaxe pickup)
 * on a session's private maze copy using the session's seeded {@link RandomSource}.
 */
public class HazardPlacer {

    /**
     * Cracks up to {@code cfg.crackedWalls()} interior walls and places one {@link PickupKind#PICKAXE}
     * pickup on an unoccupied floor cell.
     *
     * @param state session state whose maze copy and pickup list are initialized
     * @param cfg   DEPTHS balance settings
     * @throws IllegalArgumentException if {@code state} or {@code cfg} is null
     */
    public void place(GameState state, DepthsConfig cfg) {
        if (state == null || cfg == null) {
            throw new IllegalArgumentException("GameState and DepthsConfig must not be null");
        }
        Maze maze = state.getMaze();
        RandomSource rng = state.getRandomSource();

        crackInteriorWalls(maze, rng, cfg.crackedWalls());
        placeInitialPickaxe(state, rng);
    }

    private void crackInteriorWalls(Maze maze, RandomSource rng, int targetCount) {
        if (targetCount <= 0) {
            return;
        }
        List<Position> bridgeWalls = new ArrayList<>();
        List<Position> fallbackWalls = new ArrayList<>();

        for (int y = 1; y < maze.getHeight() - 1; y++) {
            for (int x = 1; x < maze.getWidth() - 1; x++) {
                Position pos = new Position(x, y);
                if (maze.getCell(pos).getType() != CellType.WALL) {
                    continue;
                }
                if (isBridgeWall(maze, x, y)) {
                    bridgeWalls.add(pos);
                } else {
                    fallbackWalls.add(pos);
                }
            }
        }

        int cracked = crackFromPool(maze, rng, bridgeWalls, targetCount);
        if (cracked < targetCount) {
            crackFromPool(maze, rng, fallbackWalls, targetCount - cracked);
        }
    }

    private static boolean isBridgeWall(Maze maze, int x, int y) {
        boolean horizontal = maze.getCell(new Position(x - 1, y)).isWalkableByHero()
            && maze.getCell(new Position(x + 1, y)).isWalkableByHero();
        boolean vertical = maze.getCell(new Position(x, y - 1)).isWalkableByHero()
            && maze.getCell(new Position(x, y + 1)).isWalkableByHero();
        return horizontal || vertical;
    }

    private static int crackFromPool(Maze maze, RandomSource rng, List<Position> pool, int limit) {
        int placed = 0;
        while (placed < limit && !pool.isEmpty()) {
            Position chosen = pool.remove(rng.nextInt(pool.size()));
            maze.setCellType(chosen, CellType.CRACKED_WALL);
            placed++;
        }
        return placed;
    }

    private void placeInitialPickaxe(GameState state, RandomSource rng) {
        Set<Position> occupied = new HashSet<>();
        occupied.add(state.getHero().getPosition());
        for (Enemy enemy : state.getEnemies()) {
            occupied.add(enemy.getPosition());
        }
        for (Gem gem : state.getActiveGems()) {
            occupied.add(gem.getPosition());
        }
        for (Pickup pickup : state.getPickups()) {
            occupied.add(pickup.position());
        }

        List<Position> candidates = new ArrayList<>();
        for (Position floor : state.getMaze().getFloorPositions()) {
            if (!occupied.contains(floor)) {
                candidates.add(floor);
            }
        }
        if (!candidates.isEmpty()) {
            Position pos = candidates.get(rng.nextInt(candidates.size()));
            state.getPickups().add(new Pickup(PickupKind.PICKAXE, pos));
        }
    }
}
