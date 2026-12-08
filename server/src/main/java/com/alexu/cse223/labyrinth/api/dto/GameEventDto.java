package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.events.EnemyMovedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEndedEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEvent;
import com.alexu.cse223.labyrinth.domain.events.GameStartedEvent;
import com.alexu.cse223.labyrinth.domain.events.GemCollectedEvent;
import com.alexu.cse223.labyrinth.domain.events.GemSpawnedEvent;
import com.alexu.cse223.labyrinth.domain.events.HeroMovedEvent;
import com.alexu.cse223.labyrinth.domain.events.LifeLostEvent;
import com.alexu.cse223.labyrinth.domain.events.TeleportedEvent;
import com.alexu.cse223.labyrinth.domain.events.TurnCompletedEvent;
import java.util.LinkedHashMap;
import java.util.Map;

/** JSON envelope for any domain {@link GameEvent}. */
public class GameEventDto {

    private final String type;
    private final long timestamp;
    private final Map<String, Object> data;

    /**
     * Creates an event envelope.
     *
     * @param type      event type name
     * @param timestamp creation time in epoch milliseconds
     * @param data      event payload
     */
    public GameEventDto(String type, long timestamp, Map<String, Object> data) {
        this.type = type;
        this.timestamp = timestamp;
        this.data = data;
    }

    /**
     * Converts a domain event. The nine v1 events are mapped field by field; every
     * other event supplies its own data through {@link GameEvent#payload()}.
     *
     * @param event domain event
     * @return event envelope
     */
    public static GameEventDto fromDomain(GameEvent event) {
        Map<String, Object> data = new LinkedHashMap<>();
        if (event instanceof GameStartedEvent e) {
            data.put("levelId", e.getLevelId());
            data.put("heroPosition", PositionDto.fromDomain(e.getHeroPosition()));
            data.put("lives", e.getLives());
            data.put("compassBearing", e.getCompassBearing());
            data.put("compassDirection", e.getCompassDirection());
        } else if (event instanceof HeroMovedEvent e) {
            data.put("from", PositionDto.fromDomain(e.getFrom()));
            data.put("to", PositionDto.fromDomain(e.getTo()));
            data.put("direction", e.getDirection().name());
            data.put("compassBearing", e.getCompassBearing());
            data.put("compassDirection", e.getCompassDirection());
        } else if (event instanceof LifeLostEvent e) {
            data.put("currentLives", e.getCurrentLives());
            data.put("cause", e.getCause());
            data.put("respawnPosition", PositionDto.fromDomain(e.getRespawnPosition()));
        } else if (event instanceof GemCollectedEvent e) {
            data.put("position", PositionDto.fromDomain(e.getPosition()));
            data.put("currentLives", e.getCurrentLives());
            data.put("totalGems", e.getTotalGems());
        } else if (event instanceof TeleportedEvent e) {
            data.put("from", PositionDto.fromDomain(e.getFrom()));
            data.put("to", PositionDto.fromDomain(e.getTo()));
        } else if (event instanceof EnemyMovedEvent e) {
            data.put("enemyId", e.getEnemyId());
            data.put("from", PositionDto.fromDomain(e.getFrom()));
            data.put("to", PositionDto.fromDomain(e.getTo()));
        } else if (event instanceof GemSpawnedEvent e) {
            data.put("position", PositionDto.fromDomain(e.getPosition()));
        } else if (event instanceof TurnCompletedEvent e) {
            data.put("turnNumber", e.getTurnNumber());
            data.put("status", e.getStatus().name());
            data.put("compassBearing", e.getCompassBearing());
            data.put("compassDirection", e.getCompassDirection());
        } else if (event instanceof GameEndedEvent e) {
            data.put("result", e.getResult().name());
            data.put("score", ScoreDto.fromDomain(e.getScore()));
        } else {
            data.putAll(event.payload());
        }
        return new GameEventDto(event.getType(), event.getTimestamp(), data);
    }

    /** @return event type name */
    public String getType() { return type; }

    /** @return creation time in epoch milliseconds */
    public long getTimestamp() { return timestamp; }

    /** @return event payload */
    public Map<String, Object> getData() { return data; }
}
