package com.alexu.cse223.labyrinth.domain.events;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Subject in the Observer pattern. Thread-safe listener registration and event dispatch.
 * The engine depends only on this class, so adding an observer never changes the engine.
 */
public class GameEventPublisher {
    private final List<GameEventListener> listeners = new CopyOnWriteArrayList<>();

    /**
     * Registers an observer to receive future domain events.
     *
     * @param listener observer implementation (ignored if null or already subscribed)
     */
    public void subscribe(GameEventListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    /**
     * Unregisters a previously subscribed observer.
     *
     * @param listener observer to remove (no effect if not subscribed)
     */
    public void unsubscribe(GameEventListener listener) {
        listeners.remove(listener);
    }

    /**
     * Dispatches an event to all registered observers in subscription order.
     *
     * @param event event to broadcast (ignored if null)
     */
    public void publish(GameEvent event) {
        if (event == null) {
            return;
        }
        for (GameEventListener listener : listeners) {
            listener.onEvent(event);
        }
    }

    /**
     * Returns the count of currently subscribed observers.
     *
     * @return listener count
     */
    public int getListenerCount() {
        return listeners.size();
    }
}
