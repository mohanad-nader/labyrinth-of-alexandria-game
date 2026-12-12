package com.alexu.cse223.labyrinth.domain.events;

/**
 * Observer interface in the Observer pattern.
 * Any component interested in domain events (HUD projector, event log, achievement tracker)
 * implements this interface without the engine holding references to it.
 */
public interface GameEventListener {

    /**
     * Handles an emitted domain event.
     *
     * @param event non-null event published by {@link GameEventPublisher}
     */
    void onEvent(GameEvent event);
}
