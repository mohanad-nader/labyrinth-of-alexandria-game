package com.alexu.cse223.labyrinth.domain.adapter;

import com.alexu.cse223.labyrinth.domain.creation.MazeBuilder;
import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;

/**
 * {@link MazeSource} implementation that loads modern JSON maze definitions.
 *
 * <p>Expected JSON shape: {@code id}, {@code name}, {@code width}, {@code height},
 * {@code cells} (array of {@code height} strings of length {@code width} using {@code W},
 * {@code .}, {@code E}, {@code X}, {@code P}, {@code L}, {@code C}, {@code R}), and optional
 * {@code loopholePairs} ({@code [{from: {x, y}, to: {x, y}}]}).
 */
public class JsonMazeSource implements MazeSource {

    private final ObjectMapper objectMapper;

    /**
     * Creates a JSON maze source backed by the supplied Jackson {@link ObjectMapper}.
     *
     * @param objectMapper Jackson mapper, non-null
     * @throws IllegalArgumentException if {@code objectMapper} is null
     */
    public JsonMazeSource(ObjectMapper objectMapper) {
        if (objectMapper == null) {
            throw new IllegalArgumentException("ObjectMapper must not be null");
        }
        this.objectMapper = objectMapper;
    }

    /**
     * Loads and validates a JSON maze from the classpath.
     *
     * @param resourcePath classpath resource path
     * @return validated {@link Maze}
     * @throws IllegalStateException if missing or malformed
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
            return loadFromStream(is, resourcePath);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load JSON maze: " + resourcePath, e);
        }
    }

    /**
     * Parses and validates a JSON maze from an open stream.
     *
     * @param inputStream JSON input stream, non-null
     * @param sourceLabel label used in error messages
     * @return validated {@link Maze}
     * @throws IOException           if reading fails
     * @throws IllegalStateException if the JSON structure or maze invariants are invalid
     */
    public Maze loadFromStream(InputStream inputStream, String sourceLabel) throws IOException {
        if (inputStream == null) {
            throw new IllegalArgumentException("InputStream must not be null");
        }
        JsonNode root = objectMapper.readTree(inputStream);
        if (root == null || !root.isObject()) {
            throw new IllegalStateException("Invalid JSON maze object in " + sourceLabel);
        }

        String id = requireText(root, "id", sourceLabel);
        String name = requireText(root, "name", sourceLabel);
        int width = requireInt(root, "width", sourceLabel);
        int height = requireInt(root, "height", sourceLabel);

        JsonNode cellsNode = root.get("cells");
        if (cellsNode == null || !cellsNode.isArray() || cellsNode.size() != height) {
            throw new IllegalStateException(
                "Expected " + height + " cell rows in " + sourceLabel);
        }

        CellType[][] grid = new CellType[height][width];
        for (int y = 0; y < height; y++) {
            JsonNode rowNode = cellsNode.get(y);
            if (rowNode == null || !rowNode.isTextual()) {
                throw new IllegalStateException("Row " + y + " must be a string in " + sourceLabel);
            }
            String row = rowNode.asText();
            if (row.length() != width) {
                throw new IllegalStateException(
                    "Row " + y + " length " + row.length() + " != " + width + " in " + sourceLabel);
            }
            for (int x = 0; x < width; x++) {
                grid[y][x] = parseCellSymbol(row.charAt(x), x, y, sourceLabel);
            }
        }

        MazeBuilder builder = new MazeBuilder()
            .id(id)
            .name(name)
            .sourceFormat("JSON")
            .grid(grid);

        JsonNode pairsNode = root.get("loopholePairs");
        if (pairsNode != null && !pairsNode.isNull()) {
            if (!pairsNode.isArray()) {
                throw new IllegalStateException("loopholePairs must be an array in " + sourceLabel);
            }
            for (JsonNode pair : pairsNode) {
                Position from = parsePosition(pair.get("from"), sourceLabel);
                Position to = parsePosition(pair.get("to"), sourceLabel);
                builder.addLoopholePair(from, to);
            }
        }

        return builder.build();
    }

    private static String requireText(JsonNode root, String field, String sourceLabel) {
        JsonNode node = root.get(field);
        if (node == null || !node.isTextual() || node.asText().isBlank()) {
            throw new IllegalStateException("Missing text field '" + field + "' in " + sourceLabel);
        }
        return node.asText();
    }

    private static int requireInt(JsonNode root, String field, String sourceLabel) {
        JsonNode node = root.get(field);
        if (node == null || !node.isInt()) {
            throw new IllegalStateException("Missing integer field '" + field + "' in " + sourceLabel);
        }
        return node.asInt();
    }

    private static Position parsePosition(JsonNode node, String sourceLabel) {
        if (node == null || !node.has("x") || !node.has("y")
                || !node.get("x").isInt() || !node.get("y").isInt()) {
            throw new IllegalStateException("Invalid loophole position in " + sourceLabel);
        }
        return new Position(node.get("x").asInt(), node.get("y").asInt());
    }

    private static CellType parseCellSymbol(char symbol, int x, int y, String sourceLabel) {
        return switch (symbol) {
            case 'W' -> CellType.WALL;
            case '.', 'F' -> CellType.FLOOR;
            case 'E' -> CellType.ENTRANCE;
            case 'X' -> CellType.EXIT;
            case 'P', 'O' -> CellType.WELL;
            case 'L' -> CellType.LOOPHOLE;
            case 'C' -> CellType.CRACKED_WALL;
            case 'R' -> CellType.RUBBLE;
            default -> throw new IllegalStateException(
                "Unknown cell symbol '" + symbol + "' at (" + x + "," + y + ") in " + sourceLabel);
        };
    }
}
