package com.alexu.cse223.labyrinth.api.dto;

/** Summary metadata returned by {@code GET /api/mazes}. */
public class MazeSummaryDto {

    private final String id;
    private final String name;
    private final String sourceFormat;
    private final int width;
    private final int height;
    private final String theme;

    /**
     * Creates a maze summary.
     *
     * @param id           maze ID
     * @param name         display name
     * @param sourceFormat format the maze was loaded from
     * @param width        columns
     * @param height       rows
     * @param theme        presentation theme
     */
    public MazeSummaryDto(String id, String name, String sourceFormat, int width, int height,
                          String theme) {
        this.id = id;
        this.name = name;
        this.sourceFormat = sourceFormat;
        this.width = width;
        this.height = height;
        this.theme = theme;
    }

    /** @return maze ID */
    public String getId() { return id; }

    /** @return display name */
    public String getName() { return name; }

    /** @return format the maze was loaded from */
    public String getSourceFormat() { return sourceFormat; }

    /** @return columns */
    public int getWidth() { return width; }

    /** @return rows */
    public int getHeight() { return height; }

    /** @return presentation theme */
    public String getTheme() { return theme; }
}
