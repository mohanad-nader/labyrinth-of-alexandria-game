package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Abstract base class for all immutable domain events emitted by {@code GameEngine}.
 * Subclasses carry only data; they never reference any presentation type.
 */
public abstract class GameEvent {
    private final String gameId;
    private final String type;
    private final long timestamp;

    /**
     * Initialises the common event header.
     *
     * @param gameId session the event belongs to
     * @param type   canonical discriminator, used as the JSON {@code type} string
     */
    protected GameEvent(String gameId, String type) {
        this.gameId = gameId;
        this.type = type;
        this.timestamp = System.currentTimeMillis();
    }

    /** @return session ID this event belongs to */
    public String getGameId() { return gameId; }

    /** @return canonical event discriminator name */
    public String getType() { return type; }

    /** @return epoch milliseconds when the event was created */
    public long getTimestamp() { return timestamp; }

    /**
     * v2: self-describing JSON payload so adding an event never edits the DTO mapper's if-chain.
     * Values are JSON-friendly: String, Number, Boolean, List or Map.
     *
     * @return payload entries; empty for the nine original events, which keep their existing mapping
     */
    public Map<String, Object> payload() { return Map.of(); }

    /**
     * Converts a position to its JSON form {@code {x, y}}.
     *
     * @param p position to convert, non-null
     * @return ordered map with keys {@code x} and {@code y}
     */
    protected static Map<String, Object> pos(Position p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("x", p.getX());
        m.put("y", p.getY());
        return m;
    }

    /**
     * Converts a list of positions to a list of {@code {x, y}} maps.
     *
     * @param ps positions to convert, non-null
     * @return JSON-friendly list in the same order
     */
    protected static List<Map<String, Object>> positions(List<Position> ps) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Position p : ps) {
            out.add(pos(p));
        }
        return out;
    }
}
