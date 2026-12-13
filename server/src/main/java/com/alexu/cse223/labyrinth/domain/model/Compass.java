package com.alexu.cse223.labyrinth.domain.model;

/**
 * Domain service/helper representing the explorer's small brass compass.
 * The needle is absolute: it always reports the true, straight-line bearing to the
 * nearest exit, as the crow flies. It never routes around walls, hazards or dead
 * ends, and it never changes meaning depending on which way the hero is facing.
 */
public final class Compass {

    private static final String[] CARDINALS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private Compass() {
    }

    /**
     * Computes the compass bearing in degrees from the hero's position straight toward the
     * nearest exit. "Nearest" is the exit with the smallest Manhattan distance from the hero
     * (ties keep the first exit in the maze's exit list); the bearing to it is then the true,
     * unobstructed direction, regardless of any wall standing between the hero and that exit.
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

        Position nearestExit = null;
        int bestDistance = Integer.MAX_VALUE;
        for (Position exit : maze.getExits()) {
            if (heroPosition.equals(exit)) {
                return 0.0;
            }
            int distance = heroPosition.manhattanDistance(exit);
            if (distance < bestDistance) {
                bestDistance = distance;
                nearestExit = exit;
            }
        }
        return heroPosition.bearingTo(nearestExit);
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