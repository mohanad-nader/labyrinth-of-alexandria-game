package com.alexu.cse223.labyrinth.config;

import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Maps a maze ID to its presentation theme, keeping the domain theme-free.
 * Adding a themed maze takes one map entry.
 */
@Component
public class ThemeRegistry {

    private static final String DEFAULT_THEME = "CATACOMB";

    private final Map<String, String> themes = Map.of(
        "catacombs-1", "PHARAONIC",
        "catacombs-2", "GREEK",
        "catacombs-3", "LIBRARY");

    /**
     * Returns the theme of a maze.
     *
     * @param mazeId maze identifier, may be {@code null}
     * @return theme name, or {@code CATACOMB} for {@code null} and unmapped IDs
     */
    public String themeOf(String mazeId) {
        if (mazeId == null) {
            return DEFAULT_THEME;
        }
        return themes.getOrDefault(mazeId, DEFAULT_THEME);
    }
}
