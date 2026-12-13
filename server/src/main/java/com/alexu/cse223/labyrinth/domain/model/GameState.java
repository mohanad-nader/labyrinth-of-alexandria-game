package com.alexu.cse223.labyrinth.domain.model;

import com.alexu.cse223.labyrinth.domain.engine.RandomSource;
import com.alexu.cse223.labyrinth.domain.events.GameEvent;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Aggregate root holding the complete state of a single game session.
 * All mutations during gameplay occur through {@code GameEngine}.
 */
public class GameState {
    private final String gameId;
    private final String playerName;
    private final Maze maze;
    private final Hero hero;
    private final List<Enemy> enemies;
    private final List<Gem> activeGems;
    private GameStatus status;
    private int turnNumber;
    private final String levelId;
    private final long seed;
    private final long startTimeMs;
    private final RandomSource randomSource;
    private final double gemSpawnProbability;
    private final int maxGemsOnBoard;
    private final List<GameEvent> lastTurnEvents;
    private Score finalScore;

    // v2 (DEPTHS) state. CLASSIC games leave these at their defaults.
    private RuleSet rules = RuleSet.classic();
    private final List<Hazard> hazards = new ArrayList<>();
    private final List<Pickup> pickups = new ArrayList<>();
    private final List<RespawnEntry> respawns = new ArrayList<>();
    private final List<Obstacle> obstacles = new ArrayList<>();
    private Decoy decoy;
    private int nextCaveInTurn;
    private int tutorialStep;

    /**
     * Constructs a complete GameState (typically invoked by {@code GameSessionBuilder}).
     * The enemy and gem lists are copied, so later changes to the caller's lists do not leak in.
     *
     * @param gameId              unique session ID
     * @param playerName          explorer display name
     * @param maze                validated labyrinth
     * @param hero                initialized hero at entrance
     * @param enemies             initial enemy list
     * @param activeGems          mutable list of gems currently on the board
     * @param status              initial lifecycle status
     * @param turnNumber          initial turn counter (starts at 0 before first move)
     * @param levelId             registered difficulty identifier (e.g. "EASY")
     * @param seed                RNG seed used for deterministic replay
     * @param startTimeMs         epoch millis when session began
     * @param randomSource        injected RNG abstraction
     * @param gemSpawnProbability per-turn spawn chance {@code [0.0, 1.0]}
     * @param maxGemsOnBoard      maximum simultaneous uncollected gems on the grid
     * @throws NullPointerException if {@code enemies} or {@code activeGems} is null
     */
    public GameState(String gameId, String playerName, Maze maze, Hero hero,
                     List<Enemy> enemies, List<Gem> activeGems, GameStatus status,
                     int turnNumber, String levelId, long seed, long startTimeMs,
                     RandomSource randomSource, double gemSpawnProbability, int maxGemsOnBoard) {
        this.gameId = gameId;
        this.playerName = playerName;
        this.maze = maze;
        this.hero = hero;
        this.enemies = new ArrayList<>(enemies);
        this.activeGems = new ArrayList<>(activeGems);
        this.status = status;
        this.turnNumber = turnNumber;
        this.levelId = levelId;
        this.seed = seed;
        this.startTimeMs = startTimeMs;
        this.randomSource = randomSource;
        this.gemSpawnProbability = gemSpawnProbability;
        this.maxGemsOnBoard = maxGemsOnBoard;
        this.lastTurnEvents = new ArrayList<>();
    }

    /**
     * Appends an event emitted during the current turn.
     *
     * @param event domain event to record
     */
    public void addEvent(GameEvent event) {
        this.lastTurnEvents.add(event);
    }

    /**
     * Clears recorded events at the start of a new valid turn.
     */
    public void clearEvents() {
        this.lastTurnEvents.clear();
    }

    /**
     * Updates the lifecycle status of this game session.
     *
     * @param status new {@link GameStatus}
     */
    public void setStatus(GameStatus status) {
        this.status = status;
    }

    /**
     * Increments the turn counter by one when a valid move is accepted.
     */
    public void incrementTurn() {
        this.turnNumber++;
    }

    /**
     * Stores the final score when the game transitions to WON or LOST.
     *
     * @param finalScore computed final score
     */
    public void setFinalScore(Score finalScore) {
        this.finalScore = finalScore;
    }

    /**
     * Indicates whether the game has reached a terminal state.
     *
     * @return true if status is WON or LOST
     */
    public boolean isFinished() {
        return status == GameStatus.WON || status == GameStatus.LOST;
    }

    /** @return unique session identifier */
    public String getGameId() { return gameId; }

    /** @return explorer display name */
    public String getPlayerName() { return playerName; }

    /** @return the session's maze (a private deep copy when created through the facade) */
    public Maze getMaze() { return maze; }

    /** @return the player's hero */
    public Hero getHero() { return hero; }

    /** @return the live, mutable enemy list; the engine adds, moves and removes entries in place */
    public List<Enemy> getEnemies() { return enemies; }

    /** @return the live, mutable list of uncollected gems currently on the board */
    public List<Gem> getActiveGems() { return activeGems; }

    /** @return current lifecycle status: IN_PROGRESS, WON or LOST */
    public GameStatus getStatus() { return status; }

    /** @return number of accepted turns so far; rejected moves do not count */
    public int getTurnNumber() { return turnNumber; }

    /** @return registered difficulty identifier, e.g. "EASY" */
    public String getLevelId() { return levelId; }

    /** @return RNG seed this session was created with, for deterministic replay */
    public long getSeed() { return seed; }

    /** @return epoch milliseconds at which the session began */
    public long getStartTimeMs() { return startTimeMs; }

    /** @return the injected randomness source shared by enemy movement and gem spawning */
    public RandomSource getRandomSource() { return randomSource; }

    /** @return per-turn gem spawn probability in {@code [0.0, 1.0]} */
    public double getGemSpawnProbability() { return gemSpawnProbability; }

    /** @return maximum number of simultaneous uncollected gems */
    public int getMaxGemsOnBoard() { return maxGemsOnBoard; }

    /** @return an immutable snapshot of the events emitted during the most recent turn */
    public List<GameEvent> getLastTurnEvents() { return List.copyOf(lastTurnEvents); }

    /** @return the final score, or null while the game is still in progress */
    public Score getFinalScore() { return finalScore; }

    // ---------------------------------------------------------------- v2 (DEPTHS)

    /**
     * Finds the first enemy standing on a cell.
     *
     * @param p cell to look at
     * @return the enemy there, or empty
     */
    public Optional<Enemy> enemyAt(Position p) {
        return enemies.stream().filter(e -> e.getPosition().equals(p)).findFirst();
    }

    /**
     * Finds every enemy standing on a cell.
     *
     * @param p cell to look at
     * @return the enemies there in list order; empty if none
     */
    public List<Enemy> enemiesAt(Position p) {
        return enemies.stream().filter(e -> e.getPosition().equals(p)).toList();
    }

    /**
     * Removes an enemy from play and queues it to respawn at its spawn cell.
     *
     * @param e            enemy to slay
     * @param respawnDelay turns before it may return
     */
    public void slay(Enemy e, int respawnDelay) {
        enemies.remove(e);
        respawns.add(new RespawnEntry(e, respawnDelay));
    }

    /**
     * Finds a walkable cell next to an enemy that no enemy and not the hero occupies (for knockback).
     *
     * @param e enemy to knock back
     * @return the first free neighbour in direction order, or empty if boxed in
     */
    public Optional<Position> freeNeighbourFor(Enemy e) {
        Set<Position> taken = new HashSet<>();
        enemies.forEach(o -> taken.add(o.getPosition()));
        taken.add(hero.getPosition());
        return maze.getWalkableNeighboursForEnemy(e.getPosition()).stream()
                   .filter(p -> !taken.contains(p))
                   .findFirst();
    }

    /** @return the active rule set; CLASSIC unless one was set */
    public RuleSet getRules() { return rules; }

    /**
     * Sets the rule set for this session.
     *
     * @param rules rule set to use, non-null
     * @throws IllegalArgumentException if rules is null
     */
    public void setRules(RuleSet rules) {
        if (rules == null) {
            throw new IllegalArgumentException("RuleSet must not be null");
        }
        this.rules = rules;
    }

    /** @return the live, mutable list of marked cave-in cells */
    public List<Hazard> getHazards() { return hazards; }

    /** @return the live, mutable list of pickups on the board */
    public List<Pickup> getPickups() { return pickups; }

    /** @return the live, mutable queue of slain enemies waiting to respawn */
    public List<RespawnEntry> getRespawns() { return respawns; }

    /** @return the turn number on which the next cave-in will be warned */
    public int getNextCaveInTurn() { return nextCaveInTurn; }

    /** @param turn turn number of the next cave-in warning */
    public void setNextCaveInTurn(int turn) { this.nextCaveInTurn = turn; }

    /** @return live, mutable list of temporary obstacles on the board */
    public List<Obstacle> getObstacles() { return obstacles; }

    /** @return true if an active obstacle occupies {@code p} */
    public boolean hasObstacleAt(Position p) {
        return obstacles.stream().anyMatch(o -> o.getPosition().equals(p) && o.getTurnsLeft() > 0);
    }

    /** @return active decoy on the board, or null if none */
    public Decoy getDecoy() { return decoy; }

    /** @param decoy active decoy, or null to clear */
    public void setDecoy(Decoy decoy) { this.decoy = decoy; }

    /** @return current tutorial wave (1..6), or 0 for normal levels */
    public int getTutorialStep() { return tutorialStep; }

    /** @param tutorialStep current tutorial wave (1..6), or 0 */
    public void setTutorialStep(int tutorialStep) { this.tutorialStep = tutorialStep; }

    /** @return true if this session is the interactive tutorial level */
    public boolean isTutorial() { return "tutorial".equals(maze.getId()); }
}
