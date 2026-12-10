package com.alexu.cse223.labyrinth.domain.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MazeAdapterTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    @DisplayName("loads and validates all four shipped mazes with symmetric loopholes and exit paths")
    void loadsAllShippedMazes() {
        MazeSource json = new JsonMazeSource(mapper);
        MazeSource legacy = new TextMazeAdapter();

        Maze m1 = json.loadMaze("mazes/maze-1.json");
        Maze m2 = json.loadMaze("mazes/maze-2.json");
        Maze m3 = json.loadMaze("mazes/maze-3.json");
        Maze m4 = legacy.loadMaze("mazes/maze-legacy.txt");

        assertEquals("catacombs-1", m1.getId());
        assertEquals(15, m1.getWidth());
        assertEquals(15, m1.getHeight());
        assertEquals("JSON", m1.getSourceFormat());
        assertEquals(new Position(1, 1), m1.getEntrance());
        assertEquals(CellType.WALL, m1.getCell(new Position(6, 1)).getType());
        assertEquals(new Position(4, 11), m1.getCell(new Position(10, 3)).getPairedLoophole().getPosition());
        assertEquals(CellType.WELL, m1.getCell(new Position(6, 5)).getType());
        assertEquals(CellType.EXIT, m1.getCell(new Position(13, 13)).getType());

        assertEquals("catacombs-2", m2.getId());
        assertEquals(20, m2.getWidth());
        assertEquals(15, m2.getHeight());
        assertEquals(2, m2.getLoopholePairs().size());

        assertEquals("catacombs-3", m3.getId());
        assertEquals(25, m3.getWidth());
        assertEquals(17, m3.getHeight());

        assertEquals("maze-legacy", m4.getId());
        assertEquals(12, m4.getWidth());
        assertEquals(10, m4.getHeight());
        assertEquals("LEGACY_TXT", m4.getSourceFormat());
        assertEquals(1, m4.getLoopholePairs().size());

        for (Maze maze : new Maze[] { m1, m2, m3, m4 }) {
            maze.validate();
            assertFalse(maze.findShortestPathForHero(maze.getEntrance(), maze.getExits().get(0)).isEmpty(),
                maze.getId() + " should have a walkable hero path to exit");
        }
    }

    @Test
    @DisplayName("JsonMazeSource rejects missing resources and malformed JSON mazes")
    void rejectsInvalidJsonMazes() {
        JsonMazeSource json = new JsonMazeSource(mapper);
        assertThrows(IllegalArgumentException.class, () -> new JsonMazeSource(null));
        assertThrows(IllegalStateException.class, () -> json.loadMaze("mazes/missing.json"));
        assertThrows(IllegalStateException.class, () -> json.loadMaze(" "));

        String badLength = """
            {"id":"x","name":"X","width":8,"height":8,"cells":["WWWWWWWW","WE....XW"]}
            """;
        assertThrows(IllegalStateException.class,
            () -> json.loadFromStream(new ByteArrayInputStream(badLength.getBytes(StandardCharsets.UTF_8)), "bad"));

        String badChar = """
            {
              "id":"x","name":"X","width":8,"height":8,
              "cells":[
                "WWWWWWWW",
                "WE.?...W",
                "W......W",
                "W......W",
                "W......W",
                "W......W",
                "W.....XW",
                "WWWWWWWW"
              ]
            }
            """;
        assertThrows(IllegalStateException.class,
            () -> json.loadFromStream(new ByteArrayInputStream(badChar.getBytes(StandardCharsets.UTF_8)), "badChar"));

        String missingField = """
            {"id":"x","width":8,"height":8,"cells":[]}
            """;
        assertThrows(IllegalStateException.class,
            () -> json.loadFromStream(new ByteArrayInputStream(missingField.getBytes(StandardCharsets.UTF_8)), "missing"));

        String badLoopholes = """
            {
              "id":"x","name":"X","width":8,"height":8,
              "cells":[
                "WWWWWWWW",
                "WE.....W",
                "W......W",
                "W......W",
                "W......W",
                "W......W",
                "W.....XW",
                "WWWWWWWW"
              ],
              "loopholePairs":[{"from":{"x":"bad"},"to":{"x":1,"y":1}}]
            }
            """;
        assertThrows(IllegalStateException.class,
            () -> json.loadFromStream(new ByteArrayInputStream(badLoopholes.getBytes(StandardCharsets.UTF_8)), "badPair"));
    }

    @Test
    @DisplayName("TextMazeAdapter and LegacyTextMazeReader reject missing or malformed legacy mazes")
    void rejectsInvalidLegacyMazes() {
        TextMazeAdapter adapter = new TextMazeAdapter();
        LegacyTextMazeReader reader = new LegacyTextMazeReader();
        assertThrows(IllegalArgumentException.class, () -> new TextMazeAdapter(null));
        assertThrows(IllegalArgumentException.class, () -> adapter.adapt(null));
        assertThrows(IllegalStateException.class, () -> adapter.loadMaze("mazes/no-such.txt"));
        assertThrows(IllegalStateException.class, () -> adapter.loadMaze("  "));

        String badHeader = "only-id\n";
        assertThrows(IllegalStateException.class,
            () -> reader.read(new ByteArrayInputStream(badHeader.getBytes(StandardCharsets.UTF_8))));

        String badDims = "id\nname\nabc def\n";
        assertThrows(IllegalStateException.class,
            () -> reader.read(new ByteArrayInputStream(badDims.getBytes(StandardCharsets.UTF_8))));

        String badRowLen = "id\nname\n8 8\n###\n";
        assertThrows(IllegalStateException.class,
            () -> reader.read(new ByteArrayInputStream(badRowLen.getBytes(StandardCharsets.UTF_8))));

        String badSymbol = """
            legacy-bad
            Legacy Bad
            8 8
            ########
            #S.?...#
            #......#
            #......#
            #......#
            #......#
            #.....E#
            ########
            """;
        assertThrows(IllegalStateException.class,
            () -> reader.read(new ByteArrayInputStream(badSymbol.getBytes(StandardCharsets.UTF_8))));

        String badPair = """
            legacy-bad
            Legacy Bad
            8 8
            ########
            #S.....#
            #......#
            #......#
            #......#
            #......#
            #.....E#
            ########
            1 2 3
            """;
        assertThrows(IllegalStateException.class,
            () -> reader.read(new ByteArrayInputStream(badPair.getBytes(StandardCharsets.UTF_8))));
        assertTrue(adapter.loadMaze("mazes/maze-legacy.txt").getExits().size() >= 1);
    }
}
