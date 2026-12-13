package com.alexu.cse223.labyrinth.api.dto;

/** Request payload for {@code POST /api/games}. */
public class CreateGameRequest {

    private String playerName;
    private String mazeId;
    private String level;
    private Long seed;
    private String ruleSet;
    private String characterId;

    /** Creates an empty request for JSON binding. */
    public CreateGameRequest() {
    }

    /**
     * Creates a request that uses the default rule set.
     *
     * @param playerName explorer name
     * @param mazeId     maze ID
     * @param level      difficulty level ID
     * @param seed       deterministic seed, may be {@code null}
     */
    public CreateGameRequest(String playerName, String mazeId, String level, Long seed) {
        this.playerName = playerName;
        this.mazeId = mazeId;
        this.level = level;
        this.seed = seed;
    }

    /** @return explorer name */
    public String getPlayerName() { return playerName; }

    /** @param playerName explorer name */
    public void setPlayerName(String playerName) { this.playerName = playerName; }

    /** @return maze ID */
    public String getMazeId() { return mazeId; }

    /** @param mazeId maze ID */
    public void setMazeId(String mazeId) { this.mazeId = mazeId; }

    /** @return difficulty level ID */
    public String getLevel() { return level; }

    /** @param level difficulty level ID */
    public void setLevel(String level) { this.level = level; }

    /** @return deterministic seed, may be {@code null} */
    public Long getSeed() { return seed; }

    /** @param seed deterministic seed */
    public void setSeed(Long seed) { this.seed = seed; }

    /** @return rule set ID, {@code null} for the default */
    public String getRuleSet() { return ruleSet; }

    /** @param ruleSet {@code CLASSIC} or {@code DEPTHS} */
    public void setRuleSet(String ruleSet) { this.ruleSet = ruleSet; }

    /** @return selected character ID, may be {@code null} */
    public String getCharacterId() { return characterId; }

    /** @param characterId selected character ID */
    public void setCharacterId(String characterId) { this.characterId = characterId; }
}
