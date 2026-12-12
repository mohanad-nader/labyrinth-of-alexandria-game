package com.alexu.cse223.labyrinth.domain.adapter;

import com.alexu.cse223.labyrinth.domain.model.CellType;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Adaptee in the Adapter pattern: reads the legacy plain-text maze format.
 *
 * <p>Legacy format:
 * <pre>
 * &lt;id&gt;
 * &lt;name&gt;
 * &lt;width&gt; &lt;height&gt;
 * &lt;height rows of # (wall), . (floor), S (entrance), E (exit), O (well), L (loophole)&gt;
 * &lt;optional lines: x1 y1 x2 y2 for loophole pairs&gt;
 * </pre>
 */
public class LegacyTextMazeReader {

    /**
     * Parses legacy text maze data from the provided input stream.
     *
     * @param inputStream UTF-8 text stream containing a legacy maze definition
     * @return parsed {@link LegacyMazeData}
     * @throws IOException           if reading fails
     * @throws IllegalStateException if the file header, grid rows, or loophole entries are malformed
     */
    public LegacyMazeData read(InputStream inputStream) throws IOException {
        if (inputStream == null) {
            throw new IllegalArgumentException("InputStream must not be null");
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));

        String id = requireLine(reader, "id");
        String name = requireLine(reader, "name");
        String dimsLine = requireLine(reader, "dimensions");
        String[] dims = dimsLine.trim().split("\\s+");
        if (dims.length != 2) {
            throw new IllegalStateException("Expected '<width> <height>', got: " + dimsLine);
        }

        int width;
        int height;
        try {
            width = Integer.parseInt(dims[0]);
            height = Integer.parseInt(dims[1]);
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("Invalid maze dimensions: " + dimsLine, ex);
        }
        if (width <= 0 || height <= 0) {
            throw new IllegalStateException("Maze dimensions must be positive: " + width + "x" + height);
        }

        CellType[][] grid = new CellType[height][width];
        for (int y = 0; y < height; y++) {
            String row = reader.readLine();
            if (row == null) {
                throw new IllegalStateException("Unexpected end of legacy maze at row " + y);
            }
            if (row.length() != width) {
                throw new IllegalStateException(
                    "Legacy maze row " + y + " length " + row.length() + " != " + width);
            }
            for (int x = 0; x < width; x++) {
                grid[y][x] = parseSymbol(row.charAt(x), x, y);
            }
        }

        List<int[]> loopholes = new ArrayList<>();
        String line;
        while ((line = reader.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] parts = trimmed.split("\\s+");
            if (parts.length != 4) {
                throw new IllegalStateException("Invalid legacy loophole pair line: " + line);
            }
            try {
                loopholes.add(new int[] {
                    Integer.parseInt(parts[0]),
                    Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]),
                    Integer.parseInt(parts[3])
                });
            } catch (NumberFormatException ex) {
                throw new IllegalStateException("Non-numeric loophole coordinates: " + line, ex);
            }
        }

        return new LegacyMazeData(id.trim(), name.trim(), width, height, grid, List.copyOf(loopholes));
    }

    private static String requireLine(BufferedReader reader, String label) throws IOException {
        String line = reader.readLine();
        if (line == null || line.isBlank()) {
            throw new IllegalStateException("Missing legacy maze header field: " + label);
        }
        return line;
    }

    private static CellType parseSymbol(char ch, int x, int y) {
        return switch (ch) {
            case '#' -> CellType.WALL;
            case '.' -> CellType.FLOOR;
            case 'S' -> CellType.ENTRANCE;
            case 'E' -> CellType.EXIT;
            case 'O', 'P' -> CellType.WELL;
            case 'L' -> CellType.LOOPHOLE;
            default -> throw new IllegalStateException(
                "Unknown legacy cell symbol '" + ch + "' at (" + x + "," + y + ")");
        };
    }

    /**
     * Immutable raw representation produced by {@link LegacyTextMazeReader}.
     *
     * @param id        maze identifier
     * @param name      display name
     * @param width     column count
     * @param height    row count
     * @param grid      terrain matrix indexed {@code [y][x]}
     * @param loopholes list of {@code [x1, y1, x2, y2]} coordinate quadruples
     */
    public record LegacyMazeData(
        String id,
        String name,
        int width,
        int height,
        CellType[][] grid,
        List<int[]> loopholes
    ) {}
}
