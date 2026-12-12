package com.alexu.cse223.labyrinth.domain.strategy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Open-closed registry of difficulty levels. New difficulties register via {@link LevelProfile}
 * without modifying any existing domain class.
 */
public class StrategyRegistry {

    private final Map<String, LevelProfile> levels = new LinkedHashMap<>();

    /**
     * Registers or replaces a difficulty profile under its case-insensitive ID.
     *
     * @param profile difficulty definition, non-null
     * @return this registry for fluent chaining
     * @throws IllegalArgumentException if {@code profile} is null
     */
    public StrategyRegistry register(LevelProfile profile) {
        if (profile == null) {
            throw new IllegalArgumentException("LevelProfile must not be null");
        }
        levels.put(normalize(profile.getId()), profile);
        return this;
    }

    /**
     * Looks up a registered difficulty level (case-insensitive).
     *
     * @param levelId level identifier
     * @return matching {@link LevelProfile}
     * @throws IllegalArgumentException if {@code levelId} is null, blank, or unknown
     */
    public LevelProfile get(String levelId) {
        if (levelId == null || levelId.isBlank()) {
            throw new IllegalArgumentException("Difficulty level is required");
        }
        LevelProfile profile = levels.get(normalize(levelId));
        if (profile == null) {
            throw new IllegalArgumentException("Unknown difficulty level: " + levelId);
        }
        return profile;
    }

    /**
     * Returns all registered difficulty profiles in registration order.
     *
     * @return unmodifiable list of {@link LevelProfile}s
     */
    public List<LevelProfile> getAllLevels() {
        return List.copyOf(levels.values());
    }

    private static String normalize(String id) {
        return id.trim().toUpperCase(Locale.ROOT);
    }
}
