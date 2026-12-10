package com.alexu.cse223.labyrinth.repository;

import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GoF Singleton: thread-safe in-memory catalogue of loaded mazes and active game sessions.
 * Exposed to Spring dependency injection via {@code AppConfig}.
 *
 * <p>This class is a manual GoF singleton using a {@code private} constructor and an eagerly
 * initialised {@code static final} {@code INSTANCE}. Spring exposes this exact instance through a
 * {@code @Bean} method in {@code AppConfig}, so the bean's visibility in Spring DI is managed by
 * the container, while the one-instance guarantee comes from {@link GameRegistry} itself rather
 * than Spring's default singleton bean scope. Thread safety is achieved through JVM class
 * initialisation (which guarantees safe publication of {@code INSTANCE}) combined with
 * {@link ConcurrentHashMap} backing the maze and session maps.
 */
public final class GameRegistry {

    private static final GameRegistry INSTANCE = new GameRegistry();

    private final Map<String, Maze> mazes = new ConcurrentHashMap<>();
    private final Map<String, GameState> games = new ConcurrentHashMap<>();

    private GameRegistry() {
    }

    /**
     * Returns the single shared {@link GameRegistry} instance.
     *
     * @return singleton registry instance
     */
    public static GameRegistry getInstance() {
        return INSTANCE;
    }

    /**
     * Registers or replaces a maze in the catalogue.
     *
     * @param maze maze to store, must have a non-blank ID
     * @throws IllegalArgumentException if {@code maze} or its ID is null or blank
     */
    public void registerMaze(Maze maze) {
        if (maze == null || maze.getId() == null || maze.getId().isBlank()) {
            throw new IllegalArgumentException("Maze and maze ID must not be null or blank");
        }
        mazes.put(maze.getId(), maze);
    }

    /**
     * Looks up a registered maze by ID.
     *
     * @param mazeId maze identifier
     * @return matching {@link Maze}
     * @throws NoSuchElementException if no maze has that ID
     */
    public Maze getMaze(String mazeId) {
        Maze maze = mazeId == null ? null : mazes.get(mazeId);
        if (maze == null) {
            throw new NoSuchElementException("Maze not found: " + mazeId);
        }
        return maze;
    }

    /**
     * Returns all registered mazes sorted ascending by maze ID.
     *
     * @return unmodifiable list of mazes sorted by ID
     */
    public List<Maze> getAllMazes() {
        return mazes.values().stream()
            .sorted(Comparator.comparing(Maze::getId))
            .toList();
    }

    /**
     * Stores or updates a game session.
     *
     * @param state session state, must have a non-blank game ID
     * @throws IllegalArgumentException if {@code state} or its game ID is null or blank
     */
    public void saveGame(GameState state) {
        if (state == null || state.getGameId() == null || state.getGameId().isBlank()) {
            throw new IllegalArgumentException("GameState and game ID must not be null or blank");
        }
        games.put(state.getGameId(), state);
    }

    /**
     * Looks up a live or finished game session by ID.
     *
     * @param gameId session identifier
     * @return matching {@link GameState}
     * @throws NoSuchElementException if no session has that ID
     */
    public GameState getGame(String gameId) {
        GameState state = gameId == null ? null : games.get(gameId);
        if (state == null) {
            throw new NoSuchElementException("Game not found: " + gameId);
        }
        return state;
    }

    /**
     * Removes a game session from the registry.
     *
     * @param gameId session identifier
     * @return the removed {@link GameState}, or {@code null} if not present
     */
    public GameState removeGame(String gameId) {
        return gameId == null ? null : games.remove(gameId);
    }

    /**
     * Returns all stored game sessions.
     *
     * @return unmodifiable snapshot of stored sessions
     */
    public List<GameState> getAllGames() {
        return List.copyOf(games.values());
    }

    /**
     * Clears all registered mazes and stored games (primarily for test isolation).
     */
    public void clear() {
        mazes.clear();
        games.clear();
    }
}
