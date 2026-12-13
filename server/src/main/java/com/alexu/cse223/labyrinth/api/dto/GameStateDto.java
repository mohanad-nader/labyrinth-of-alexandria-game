package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.GameState;
import java.util.List;

/** Session state, last turn's events and the event-fed HUD. */
public class GameStateDto {

    private final String gameId;
    private final String playerName;
    private final MazeDto maze;
    private final HeroDto hero;
    private final List<EnemyDto> enemies;
    private final List<GemDto> gems;
    private final String status;
    private final int turnNumber;
    private final String level;
    private final long seed;
    private final HudDto hud;
    private final List<GameEventDto> events;
    private final ScoreDto score;
    private final String ruleSet;
    private final List<PickupDto> pickups;
    private final List<HazardDto> hazards;
    private final List<ObstacleDto> obstacles;
    private final DecoyDto decoy;
    private final int tutorialStep;

    private GameStateDto(GameState state, HudDto hud, String theme) {
        this.gameId = state.getGameId();
        this.playerName = state.getPlayerName();
        this.maze = MazeDto.fromDomain(state.getMaze(), theme);
        this.hero = HeroDto.fromDomain(state.getHero(), state.getRules().cfg());
        this.enemies = state.getEnemies().stream().map(EnemyDto::fromDomain).toList();
        this.gems = state.getActiveGems().stream()
            .filter(g -> !g.isCollected())
            .map(GemDto::fromDomain)
            .toList();
        this.status = state.getStatus().name();
        this.turnNumber = state.getTurnNumber();
        this.level = state.getLevelId();
        this.seed = state.getSeed();
        this.hud = hud;
        this.events = state.getLastTurnEvents().stream().map(GameEventDto::fromDomain).toList();
        this.score = ScoreDto.fromDomain(state.getFinalScore());
        this.ruleSet = state.getRules().id();
        this.pickups = state.getPickups().stream().map(PickupDto::fromDomain).toList();
        this.hazards = state.getHazards().stream().map(HazardDto::fromDomain).toList();
        this.obstacles = state.getObstacles().stream().map(ObstacleDto::fromDomain).toList();
        this.decoy = state.getDecoy() != null ? DecoyDto.fromDomain(state.getDecoy()) : null;
        this.tutorialStep = state.getTutorialStep();
    }

    /**
     * Maps a session and its HUD.
     *
     * @param state domain state
     * @param hud   HUD projected from events
     * @param theme presentation theme of the maze
     * @return response payload
     */
    public static GameStateDto fromDomain(GameState state, HudDto hud, String theme) {
        return new GameStateDto(state, hud, theme);
    }

    /** @return session ID */
    public String getGameId() { return gameId; }

    /** @return explorer name */
    public String getPlayerName() { return playerName; }

    /** @return maze grid */
    public MazeDto getMaze() { return maze; }

    /** @return hero snapshot */
    public HeroDto getHero() { return hero; }

    /** @return living enemies */
    public List<EnemyDto> getEnemies() { return enemies; }

    /** @return uncollected gems */
    public List<GemDto> getGems() { return gems; }

    /** @return game status name */
    public String getStatus() { return status; }

    /** @return current turn */
    public int getTurnNumber() { return turnNumber; }

    /** @return difficulty level ID */
    public String getLevel() { return level; }

    /** @return seed of this session */
    public long getSeed() { return seed; }

    /** @return event-fed HUD */
    public HudDto getHud() { return hud; }

    /** @return events of the last turn */
    public List<GameEventDto> getEvents() { return events; }

    /** @return final score, or {@code null} while running */
    public ScoreDto getScore() { return score; }

    /** @return rule set ID */
    public String getRuleSet() { return ruleSet; }

    /** @return items on the board */
    public List<PickupDto> getPickups() { return pickups; }

    /** @return pending cave-ins */
    public List<HazardDto> getHazards() { return hazards; }

    /** @return temporary obstacles on the board */
    public List<ObstacleDto> getObstacles() { return obstacles; }

    /** @return active decoy on the board, or {@code null} */
    public DecoyDto getDecoy() { return decoy; }

    /** @return current tutorial wave (1..6), or 0 for normal levels */
    public int getTutorialStep() { return tutorialStep; }
}
