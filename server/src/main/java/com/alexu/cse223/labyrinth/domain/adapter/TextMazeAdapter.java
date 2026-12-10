package com.alexu.cse223.labyrinth.domain.adapter;

import com.alexu.cse223.labyrinth.domain.creation.MazeBuilder;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.io.IOException;
import java.io.InputStream;

/**
 * GoF Adapter: adapts {@link LegacyTextMazeReader} into the {@link MazeSource} interface,
 * converting legacy text mazes into validated {@link Maze} instances with format {@code "LEGACY_TXT"}.
 */
public class TextMazeAdapter implements MazeSource {

    private final LegacyTextMazeReader reader;

    /**
     * Creates an adapter backed by a default {@link LegacyTextMazeReader}.
     */
    public TextMazeAdapter() {
        this(new LegacyTextMazeReader());
    }

    /**
     * Creates an adapter wrapping the given {@link LegacyTextMazeReader}.
     *
     * @param reader legacy text reader, non-null
     * @throws IllegalArgumentException if {@code reader} is null
     */
    public TextMazeAdapter(LegacyTextMazeReader reader) {
        if (reader == null) {
            throw new IllegalArgumentException("LegacyTextMazeReader must not be null");
        }
        this.reader = reader;
    }

    /**
     * Loads and adapts a legacy text maze resource from the classpath.
     *
     * @param resourcePath classpath resource path (e.g. {@code "mazes/maze-legacy.txt"})
     * @return validated {@link Maze} with source format {@code "LEGACY_TXT"}
     * @throws IllegalStateException if the resource cannot be found, parsed, or validated
     */
    @Override
    public Maze loadMaze(String resourcePath) {
        if (resourcePath == null || resourcePath.isBlank()) {
            throw new IllegalStateException("Maze resource path must not be null or blank");
        }
        String normalized = resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath;
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(normalized)) {
            if (is == null) {
                throw new IllegalStateException("Maze resource not found: " + resourcePath);
            }
            return adapt(reader.read(is));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load legacy maze: " + resourcePath, e);
        }
    }

    /**
     * Adapts parsed {@link LegacyTextMazeReader.LegacyMazeData} into a validated {@link Maze}.
     *
     * @param data raw legacy maze data, non-null
     * @return validated {@link Maze}
     */
    public Maze adapt(LegacyTextMazeReader.LegacyMazeData data) {
        if (data == null) {
            throw new IllegalArgumentException("LegacyMazeData must not be null");
        }
        MazeBuilder builder = new MazeBuilder()
            .id(data.id())
            .name(data.name())
            .sourceFormat("LEGACY_TXT")
            .grid(data.grid());

        for (int[] pair : data.loopholes()) {
            builder.addLoopholePair(
                new Position(pair[0], pair[1]),
                new Position(pair[2], pair[3]));
        }
        return builder.build();
    }
}
