package com.alexu.cse223.labyrinth.domain.model;

import java.util.List;

/**
 * Domain service/helper representing the explorer's small brass compass.
 * Computes path-aware bearing toward the nearest reachable exit (falling back to
 * straight-line bearing if already on the exit or if no path exists).
 */
public final class Compass {

    private static final String[] CARDINALS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private Compass() {
    }

    /**
     * Computes the compass bearing in degrees from the hero's position toward the nearest exit.
     * Uses path-aware BFS so the arrow guides the explorer around walls rather than pointing
     * blindly into solid stone: it aims at the first step of the shortest path. If no exit is
     * reachable it falls back to the straight-line bearing to the closest exit by Manhattan distance.
     *
     * @param maze         current labyrinth
     * @param heroPosition hero's current coordinate
     * @return bearing in {@code [0.0, 360.0)} where 0 = North and 90 = East; 0.0 if either
     *         argument is null, the maze has no exits, or the hero already stands on an exit
     */
    public static double computeNearestExitBearing(Maze maze, Position heroPosition) {
        if (maze == null || heroPosition == null || maze.getExits().isEmpty()) {
            return 0.0;
        }

        List<Position> bestPath = null;
        Position fallbackTarget = maze.getExits().get(0);
        int bestManhattan = Integer.MAX_VALUE;

        for (Position exit : maze.getExits()) {
            if (heroPosition.equals(exit)) {
                return 0.0;
            }
            int manhattan = heroPosition.manhattanDistance(exit);
            if (manhattan < bestManhattan) {
                bestManhattan = manhattan;
                fallbackTarget = exit;
            }
            List<Position> path = maze.findShortestPathForHero(heroPosition, exit);
            if (!path.isEmpty() && (bestPath == null || path.size() < bestPath.size())) {
                bestPath = path;
            }
        }

        Position aimTarget = (bestPath != null && !bestPath.isEmpty())
                ? bestPath.get(0)
                : fallbackTarget;
        return heroPosition.bearingTo(aimTarget);
    }

    /**
     * Converts a continuous bearing angle in degrees into an 8-point cardinal label.
     * Each label covers a 45-degree sector centred on its direction (N covers 337.5 to 22.5).
     *
     * @param bearing angle in degrees; values outside {@code [0.0, 360.0)} are normalised
     * @return one of "N", "NE", "E", "SE", "S", "SW", "W", "NW"
     */
    public static String bearingToCardinal(double bearing) {
        double normalized = ((bearing % 360.0) + 360.0) % 360.0;
        int index = (int) Math.round(normalized / 45.0) % 8;
        return CARDINALS[index];
    }
}