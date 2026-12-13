package com.alexu.cse223.labyrinth.config;

import com.alexu.cse223.labyrinth.domain.adapter.JsonMazeSource;
import com.alexu.cse223.labyrinth.domain.adapter.MazeSource;
import com.alexu.cse223.labyrinth.domain.adapter.TextMazeAdapter;
import com.alexu.cse223.labyrinth.repository.GameRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

/**
 * Loads all bundled JSON and legacy TXT mazes into {@link GameRegistry} on startup.
 */
@Component
public class MazeBootstrap {

    private final GameRegistry registry;
    private final ObjectMapper objectMapper;

    /**
     * Injects the singleton registry and the Jackson mapper.
     *
     * @param registry     game and maze registry
     * @param objectMapper Jackson mapper
     */
    public MazeBootstrap(GameRegistry registry, ObjectMapper objectMapper) {
        this.registry = registry;
        this.objectMapper = objectMapper;
    }

    /**
     * Loads the four shipped mazes: three JSON files, and one legacy TXT file
     * through {@link TextMazeAdapter}.
     */
    @PostConstruct
    public void loadShippedMazes() {
        MazeSource jsonSource = new JsonMazeSource(objectMapper);
        MazeSource legacySource = new TextMazeAdapter();

        registry.registerMaze(jsonSource.loadMaze("mazes/tutorial.json"));
        registry.registerMaze(jsonSource.loadMaze("mazes/maze-1.json"));
        registry.registerMaze(jsonSource.loadMaze("mazes/maze-2.json"));
        registry.registerMaze(jsonSource.loadMaze("mazes/maze-3.json"));
        registry.registerMaze(legacySource.loadMaze("mazes/maze-legacy.txt"));
    }
}
