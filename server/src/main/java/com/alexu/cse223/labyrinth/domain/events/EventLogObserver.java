package com.alexu.cse223.labyrinth.domain.events;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Concrete Observer that retains a chronological audit log of domain events per game session.
 */
public class EventLogObserver implements GameEventListener {

    private final Map<String, List<GameEvent>> logsByGame = new ConcurrentHashMap<>();

    /**
     * Appends the received event to the log for its session ID.
     *
     * @param event domain event to record; ignored if {@code null} or missing a game ID
     */
    @Override
    public void onEvent(GameEvent event) {
        if (event == null || event.getGameId() == null) {
            return;
        }
        logsByGame
            .computeIfAbsent(event.getGameId(), ignored -> new CopyOnWriteArrayList<>())
            .add(event);
    }

    /**
     * Returns an immutable snapshot of all events logged for a session in arrival order.
     *
     * @param gameId session identifier
     * @return chronological list of events, empty if none were recorded
     */
    public List<GameEvent> getEvents(String gameId) {
        if (gameId == null) {
            return List.of();
        }
        List<GameEvent> events = logsByGame.get(gameId);
        return events == null ? List.of() : List.copyOf(events);
    }

    /**
     * Clears the audit log for a single game session (typically on session deletion).
     *
     * @param gameId session identifier, ignored if {@code null}
     */
    public void clearLog(String gameId) {
        if (gameId != null) {
            logsByGame.remove(gameId);
        }
    }

    /**
     * Clears all stored event logs across all sessions.
     */
    public void clearAll() {
        logsByGame.clear();
    }
}
