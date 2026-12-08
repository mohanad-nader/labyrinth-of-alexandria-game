package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;

/** Full maze grid returned inside {@link GameStateDto}. */
public class MazeDto {

    private final String id;
    private final String name;
    private final int width;
    private final int height;
    private final String[][] cells;
    private final String theme;

    /**
     * Creates a maze payload.
     *
     * @param id     maze ID
     * @param name   display name
     * @param width  columns
     * @param height rows
     * @param cells  cell type names indexed {@code [y][x]}
     * @param theme  presentation theme
     */
    public MazeDto(String id, String name, int width, int height, String[][] cells, String theme) {
        this.id = id;
        this.name = name;
        this.width = width;
        this.height = height;
        this.cells = cells;
        this.theme = theme;
    }

    /**
     * Maps a domain maze.
     *
     * @param maze  domain maze
     * @param theme presentation theme
     * @return maze payload
     */
    public static MazeDto fromDomain(Maze maze, String theme) {
        String[][] cells = new String[maze.getHeight()][maze.getWidth()];
        for (int y = 0; y < maze.getHeight(); y++) {
            for (int x = 0; x < maze.getWidth(); x++) {
                cells[y][x] = maze.getCell(new Position(x, y)).getType().name();
            }
        }
        return new MazeDto(maze.getId(), maze.getName(), maze.getWidth(), maze.getHeight(),
            cells, theme);
    }

    /** @return maze ID */
    public String getId() { return id; }

    /** @return display name */
    public String getName() { return name; }

    /** @return columns */
    public int getWidth() { return width; }

    /** @return rows */
    public int getHeight() { return height; }

    /** @return cell type names indexed {@code [y][x]} */
    public String[][] getCells() { return cells; }

    /** @return presentation theme */
    public String getTheme() { return theme; }
}
