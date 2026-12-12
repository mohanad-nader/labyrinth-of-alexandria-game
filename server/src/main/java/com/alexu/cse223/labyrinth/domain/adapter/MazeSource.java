package com.alexu.cse223.labyrinth.domain.adapter;

import com.alexu.cse223.labyrinth.domain.model.Maze;

/**
 * Target interface in the Adapter pattern, abstracting how mazes are loaded from external
 * formats (JSON definitions, legacy text files, etc.).
 */
public interface MazeSource {

    /**
     * Loads and validates a maze from the given classpath resource path.
     *
     * @param resourcePath classpath-relative path (e.g. {@code "mazes/maze-1.json"})
     * @return validated {@link Maze}
     * @throws IllegalStateException if the resource cannot be found, parsed, or validated
     */
    Maze loadMaze(String resourcePath);
}
