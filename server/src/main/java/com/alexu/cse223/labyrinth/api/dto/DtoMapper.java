package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.config.ThemeRegistry;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.strategy.LevelProfile;
import org.springframework.stereotype.Component;

/** Maps domain objects to DTOs, adding the presentation theme the domain does not know. */
@Component
public class DtoMapper {

    private final ThemeRegistry themes;

    /**
     * Creates the mapper.
     *
     * @param themes maze theme lookup
     */
    public DtoMapper(ThemeRegistry themes) {
        this.themes = themes;
    }

    /**
     * Maps a session. Locks on the state, as {@code GameFacade} does for turns, so a
     * concurrent turn cannot change it halfway through the mapping.
     *
     * @param state domain state
     * @param hud   HUD projected from events
     * @return response payload
     */
    public GameStateDto toGameState(GameState state, HudDto hud) {
        synchronized (state) {
            return GameStateDto.fromDomain(state, hud, themes.themeOf(state.getMaze().getId()));
        }
    }

    /**
     * Maps a catalogue maze to its summary.
     *
     * @param maze domain maze
     * @return maze summary
     */
    public MazeSummaryDto toMazeSummary(Maze maze) {
        return new MazeSummaryDto(maze.getId(), maze.getName(), maze.getSourceFormat(),
            maze.getWidth(), maze.getHeight(), themes.themeOf(maze.getId()));
    }

    /**
     * Maps a difficulty profile to its summary.
     *
     * @param profile domain profile
     * @return level summary
     */
    public LevelSummaryDto toLevelSummary(LevelProfile profile) {
        return new LevelSummaryDto(profile.getId(), profile.getDisplayName(),
            profile.getDescription(), profile.getEnemyCount());
    }
}
