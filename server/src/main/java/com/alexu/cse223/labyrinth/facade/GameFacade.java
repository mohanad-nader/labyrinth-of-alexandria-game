package com.alexu.cse223.labyrinth.facade;

import com.alexu.cse223.labyrinth.api.dto.HudDto;
import com.alexu.cse223.labyrinth.domain.action.ActionSpec;
import com.alexu.cse223.labyrinth.domain.creation.EntityFactory;
import com.alexu.cse223.labyrinth.domain.creation.GameSessionBuilder;
import com.alexu.cse223.labyrinth.domain.creation.HazardPlacer;
import com.alexu.cse223.labyrinth.domain.engine.GameEngine;
import com.alexu.cse223.labyrinth.domain.events.EventLogObserver;
import com.alexu.cse223.labyrinth.domain.events.GameEventPublisher;
import com.alexu.cse223.labyrinth.domain.events.HeroStatusEvent;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.rules.RuleSetRegistry;
import com.alexu.cse223.labyrinth.domain.strategy.LevelProfile;
import com.alexu.cse223.labyrinth.domain.strategy.StrategyRegistry;
import com.alexu.cse223.labyrinth.repository.GameRegistry;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Facade pattern: the single entry point from the REST controllers into the labyrinth domain.
 *
 * <p>Turns and deletion lock on the session's {@link GameState}, so requests for one game
 * run one at a time while different games run in parallel.
 */
@Service
public class GameFacade {

    private final GameRegistry registry;
    private final StrategyRegistry strategyRegistry;
    private final RuleSetRegistry ruleSetRegistry;
    private final GameEngine engine;
    private final EntityFactory entityFactory;
    private final HazardPlacer hazardPlacer;
    private final GameEventPublisher publisher;
    private final HudProjector hudProjector;
    private final EventLogObserver eventLogObserver;
    private final double gemSpawnProbability;
    private final int maxGemsOnBoard;
    private final int initialLives;
    private final int maxLives;
    private final String defaultRuleSetId;

    /**
     * Constructs the facade with Spring-wired domain components and configuration.
     *
     * @param registry            singleton game and maze registry
     * @param strategyRegistry    registry of difficulty levels
     * @param ruleSetRegistry     registry of rule sets
     * @param engine              turn-based rule engine
     * @param entityFactory       factory for enemies and gems
     * @param hazardPlacer        places DEPTHS pickups and cracked walls
     * @param publisher           domain event publisher
     * @param hudProjector        event-driven HUD observer
     * @param eventLogObserver    audit trail observer
     * @param gemSpawnProbability per-turn gem spawn probability
     * @param maxGemsOnBoard      maximum simultaneous gems
     * @param initialLives        starting hero lives
     * @param maxLives            maximum life cap
     * @param defaultRuleSetId    rule set used when a request names none
     */
    public GameFacade(
            GameRegistry registry,
            StrategyRegistry strategyRegistry,
            RuleSetRegistry ruleSetRegistry,
            GameEngine engine,
            EntityFactory entityFactory,
            HazardPlacer hazardPlacer,
            GameEventPublisher publisher,
            HudProjector hudProjector,
            EventLogObserver eventLogObserver,
            @Value("${labyrinth.gem.spawn-probability:0.15}") double gemSpawnProbability,
            @Value("${labyrinth.gem.max-on-board:3}") int maxGemsOnBoard,
            @Value("${labyrinth.hero.initial-lives:3}") int initialLives,
            @Value("${labyrinth.hero.max-lives:5}") int maxLives,
            @Value("${labyrinth.rules.default:CLASSIC}") String defaultRuleSetId) {
        this.registry = registry;
        this.strategyRegistry = strategyRegistry;
        this.ruleSetRegistry = ruleSetRegistry;
        this.engine = engine;
        this.entityFactory = entityFactory;
        this.hazardPlacer = hazardPlacer;
        this.publisher = publisher;
        this.hudProjector = hudProjector;
        this.eventLogObserver = eventLogObserver;
        this.gemSpawnProbability = gemSpawnProbability;
        this.maxGemsOnBoard = maxGemsOnBoard;
        this.initialLives = initialLives;
        this.maxLives = maxLives;
        this.defaultRuleSetId = defaultRuleSetId;
    }

    /**
     * Starts a session with the default rule set.
     *
     * @param playerName explorer name, "Explorer" if blank
     * @param mazeId     ID of a registered maze
     * @param levelId    ID of a registered difficulty level
     * @param seed       deterministic seed, or {@code null} for a time-based one
     * @return new {@link GameState}
     * @throws NoSuchElementException   if the maze does not exist
     * @throws IllegalArgumentException if the level is unknown
     */
    public GameState startGame(String playerName, String mazeId, String levelId, Long seed) {
        return startGame(playerName, mazeId, levelId, seed, defaultRuleSetId);
    }

    /**
     * Starts a session on a private copy of the maze, so terrain changes never reach
     * the catalogue. The builder places hazards when the rule set is DEPTHS.
     *
     * @param playerName explorer name, "Explorer" if blank
     * @param mazeId     ID of a registered maze
     * @param levelId    ID of a registered difficulty level
     * @param seed       deterministic seed, or {@code null} for a time-based one
     * @param ruleSetId  rule set ID, or {@code null} or blank for the default
     * @return new {@link GameState}
     * @throws NoSuchElementException   if the maze does not exist
     * @throws IllegalArgumentException if the level or rule set is unknown
     */
    public GameState startGame(String playerName, String mazeId, String levelId, Long seed,
                               String ruleSetId) {
        return startGame(playerName, mazeId, levelId, seed, ruleSetId, null);
    }

    /**
     * Starts a session on a private copy of the maze, so terrain changes never reach
     * the catalogue. The builder places hazards when the rule set is DEPTHS.
     *
     * @param playerName  explorer name, "Explorer" if blank
     * @param mazeId      ID of a registered maze
     * @param levelId     ID of a registered difficulty level
     * @param seed        deterministic seed, or {@code null} for a time-based one
     * @param ruleSetId   rule set ID, or {@code null} or blank for the default
     * @param characterId selected character ID, or {@code null} for none
     * @return new {@link GameState}
     * @throws NoSuchElementException   if the maze does not exist
     * @throws IllegalArgumentException if the level or rule set is unknown
     */
    public GameState startGame(String playerName, String mazeId, String levelId, Long seed,
                               String ruleSetId, String characterId) {
        String requested = ruleSetId == null || ruleSetId.isBlank() ? defaultRuleSetId : ruleSetId;
        RuleSet rules = ruleSetRegistry.get(requested.trim().toUpperCase(Locale.ROOT));
        LevelProfile profile = strategyRegistry.get(levelId);
        Maze maze = registry.getMaze(mazeId).deepCopy();

        GameState state = new GameSessionBuilder()
            .playerName(playerName)
            .maze(maze)
            .levelProfile(profile)
            .seed(seed)
            .gemSpawnProbability(gemSpawnProbability)
            .maxGemsOnBoard(maxGemsOnBoard)
            .initialLives(initialLives)
            .maxLives(maxLives)
            .entityFactory(entityFactory)
            .ruleSet(rules)
            .hazardPlacer(hazardPlacer)
            .characterId(characterId)
            .build();

        engine.initializeSessionEvents(state);
        if (rules.isDepths()) {
            // The engine reports status only after a turn; this fills the HUD at turn 0.
            publisher.publish(
                new HeroStatusEvent(state.getGameId(), state.getHero(), rules.cfg()));
        }
        registry.saveGame(state);
        return state;
    }

    /**
     * Plays one MOVE turn.
     *
     * @param gameId    game identifier
     * @param direction movement direction
     * @return updated {@link GameState}
     * @throws NoSuchElementException   if the game does not exist
     * @throws IllegalStateException    if the game is finished
     * @throws IllegalArgumentException if the move is illegal
     */
    public GameState move(String gameId, Direction direction) {
        return withGame(gameId, state -> engine.playTurn(state, direction));
    }

    /**
     * Plays one turn with any action the session's rule set allows.
     *
     * @param gameId     game identifier
     * @param actionType action name, e.g. {@code DASH}; case-insensitive
     * @param direction  direction for MOVE and DASH, otherwise {@code null}
     * @return updated {@link GameState}
     * @throws NoSuchElementException   if the game does not exist
     * @throws IllegalStateException    if the game is finished
     * @throws IllegalArgumentException if the action is missing, unknown or illegal
     */
    public GameState act(String gameId, String actionType, Direction direction) {
        if (actionType == null || actionType.isBlank()) {
            throw new IllegalArgumentException("Action type is required");
        }
        return act(gameId, new ActionSpec(actionType.trim().toUpperCase(Locale.ROOT), direction));
    }

    /**
     * Plays one turn described by an {@link ActionSpec} (Blueprint §15.3 signature).
     *
     * @param gameId game identifier
     * @param spec   requested action
     * @return updated {@link GameState}
     * @throws NoSuchElementException   if the game does not exist
     * @throws IllegalStateException    if the game is finished
     * @throws IllegalArgumentException if the action is missing, unknown or illegal
     */
    public GameState act(String gameId, ActionSpec spec) {
        if (spec == null) {
            throw new IllegalArgumentException("Action is required");
        }
        return withGame(gameId, state -> engine.playAction(state, spec));
    }

    /**
     * Returns the state of a session.
     *
     * @param gameId game identifier
     * @return matching {@link GameState}
     * @throws NoSuchElementException if the game does not exist
     */
    public GameState getGameState(String gameId) {
        return registry.getGame(gameId);
    }

    /**
     * Returns the event-projected HUD of a session.
     *
     * @param gameId game identifier
     * @return HUD assembled by {@link HudProjector}
     * @throws NoSuchElementException if the game does not exist
     */
    public HudDto getHud(String gameId) {
        registry.getGame(gameId);
        return hudProjector.getHud(gameId);
    }

    /**
     * Starts a new session with the same player, maze, level, seed and rule set,
     * on a fresh copy of the catalogue maze. The old session is kept.
     *
     * @param gameId existing game identifier
     * @return new {@link GameState} with a new game ID
     * @throws NoSuchElementException if the original game does not exist
     */
    public GameState restart(String gameId) {
        GameState previous = registry.getGame(gameId);
        return startGame(
            previous.getPlayerName(),
            previous.getMaze().getId(),
            previous.getLevelId(),
            previous.getSeed(),
            previous.getRules().id(),
            previous.getHero().getCharacterId());
    }

    /**
     * Deletes a session with its HUD projection and event log.
     *
     * @param gameId session ID
     * @throws NoSuchElementException if the game does not exist
     */
    public void deleteGame(String gameId) {
        withGame(gameId, state -> {
            registry.removeGame(gameId);
            hudProjector.removeGame(gameId);
            eventLogObserver.clearLog(gameId);
        });
    }

    /**
     * Lists the mazes in the catalogue.
     *
     * @return mazes sorted by ID
     */
    public List<Maze> listMazes() {
        return registry.getAllMazes();
    }

    /**
     * Lists the registered difficulty levels.
     *
     * @return levels in registration order
     */
    public List<LevelProfile> listLevels() {
        return strategyRegistry.getAllLevels();
    }

    private GameState withGame(String gameId, Consumer<GameState> operation) {
        GameState state = registry.getGame(gameId);
        synchronized (state) {
            // Throws if another request deleted the game while this one waited.
            registry.getGame(gameId);
            operation.accept(state);
        }
        return state;
    }
}
