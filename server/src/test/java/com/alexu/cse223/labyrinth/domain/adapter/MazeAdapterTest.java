package com.alexu.cse223.labyrinth.domain.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.alexu.cse223.labyrinth.domain.model.CellType;
import com.alexu.cse223.labyrinth.domain.model.Maze;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MazeAdapterTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private static ByteArrayInputStream utf8(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("JsonMazeSource loads catacombs-1 with expected metadata, cells, and loophole link")
    void jsonSource_loadsCatacombs1() {
        Maze m1 = new JsonMazeSource(mapper).loadMaze("mazes/maze-1.json");
        assertEquals("catacombs-1", m1.getId());
        assertEquals(15, m1.getWidth());
        assertEquals(15, m1.getHeight());
        assertEquals("JSON", m1.getSourceFormat());
        assertEquals(new Position(1, 1), m1.getEntrance());
        assertEquals(CellType.WALL, m1.getCell(new Position(6, 1)).getType());
        assertEquals(new Position(4, 11), m1.getCell(new Position(10, 3)).getPairedLoophole().getPosition());
        assertEquals(CellType.WELL, m1.getCell(new Position(6, 5)).getType());
        assertEquals(CellType.EXIT, m1.getCell(new Position(13, 13)).getType());
    }

    @Test
    @DisplayName("JsonMazeSource loads catacombs-2 and catacombs-3 with expected dimensions")
    void jsonSource_loadsCatacombs2And3() {
        JsonMazeSource source = new JsonMazeSource(mapper);
        Maze m2 = source.loadMaze("mazes/maze-2.json");
        Maze m3 = source.loadMaze("mazes/maze-3.json");

        assertEquals("catacombs-2", m2.getId());
        assertEquals(20, m2.getWidth());
        assertEquals(15, m2.getHeight());
        assertEquals(2, m2.getLoopholePairs().size());

        assertEquals("catacombs-3", m3.getId());
        assertEquals(25, m3.getWidth());
        assertEquals(17, m3.getHeight());
    }

    @Test
    @DisplayName("TextMazeAdapter adapts maze-legacy.txt into a 12x10 LEGACY_TXT maze")
    void textAdapter_loadsLegacyMaze() {
        Maze m4 = new TextMazeAdapter().loadMaze("mazes/maze-legacy.txt");
        assertEquals("maze-legacy", m4.getId());
        assertEquals(12, m4.getWidth());
        assertEquals(10, m4.getHeight());
        assertEquals("LEGACY_TXT", m4.getSourceFormat());
        assertEquals(1, m4.getLoopholePairs().size());
    }

    @ParameterizedTest
    @ValueSource(strings = { "mazes/maze-1.json", "mazes/maze-2.json", "mazes/maze-3.json", "mazes/maze-legacy.txt" })
    @DisplayName("every shipped maze passes structural validation and has a safe hero path to exit")
    void shippedMazes_haveWalkableExitPath(String path) {
        MazeSource source = path.endsWith(".txt") ? new TextMazeAdapter() : new JsonMazeSource(mapper);
        Maze maze = source.loadMaze(path);
        maze.validate();
        assertFalse(maze.findShortestPathForHero(maze.getEntrance(), maze.getExits().get(0)).isEmpty());
    }

    @Test
    @DisplayName("JsonMazeSource rejects null ObjectMapper")
    void jsonSource_rejectsNullMapper() {
        assertThrows(IllegalArgumentException.class, () -> new JsonMazeSource(null));
    }

    @Test
    @DisplayName("JsonMazeSource rejects missing or blank classpath paths")
    void jsonSource_rejectsMissingResource() {
        JsonMazeSource json = new JsonMazeSource(mapper);
        assertThrows(IllegalStateException.class, () -> json.loadMaze("mazes/missing.json"));
        assertThrows(IllegalStateException.class, () -> json.loadMaze(" "));
    }

    @Test
    @DisplayName("JsonMazeSource rejects mismatched row counts or widths")
    void jsonSource_rejectsRowMismatch() {
        String badLength = """
            {"id":"x","name":"X","width":8,"height":8,"cells":["WWWWWWWW","WE....XW"]}
            """;
        assertThrows(IllegalStateException.class,
            () -> new JsonMazeSource(mapper).loadFromStream(utf8(badLength), "badLength"));
    }

    @Test
    @DisplayName("JsonMazeSource rejects unknown cell symbols")
    void jsonSource_rejectsUnknownSymbol() {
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
            () -> new JsonMazeSource(mapper).loadFromStream(utf8(badChar), "badChar"));
    }

    @Test
    @DisplayName("JsonMazeSource rejects missing required JSON fields and invalid loophole pairs")
    void jsonSource_rejectsMissingFieldsOrInvalidPairs() {
        JsonMazeSource json = new JsonMazeSource(mapper);
        assertThrows(IllegalStateException.class,
            () -> json.loadFromStream(utf8("{\"id\":\"x\",\"width\":8,\"height\":8,\"cells\":[]}"), "missing"));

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
            () -> json.loadFromStream(utf8(badLoopholes), "badPair"));
    }

    @Test
    @DisplayName("TextMazeAdapter rejects null collaborators and missing resource paths")
    void textAdapter_validatesCollaboratorsAndPaths() {
        TextMazeAdapter adapter = new TextMazeAdapter();
        assertThrows(IllegalArgumentException.class, () -> new TextMazeAdapter(null));
        assertThrows(IllegalArgumentException.class, () -> adapter.adapt(null));
        assertThrows(IllegalStateException.class, () -> adapter.loadMaze("mazes/no-such.txt"));
        assertThrows(IllegalStateException.class, () -> adapter.loadMaze("  "));
    }

    @Test
    @DisplayName("LegacyTextMazeReader rejects missing header lines or non-numeric dimensions")
    void textReader_rejectsMalformedHeader() {
        LegacyTextMazeReader reader = new LegacyTextMazeReader();
        assertThrows(IllegalStateException.class, () -> reader.read(utf8("only-id\n")));
        assertThrows(IllegalStateException.class, () -> reader.read(utf8("id\nname\nabc def\n")));
    }

    @Test
    @DisplayName("LegacyTextMazeReader rejects mismatched row widths, bad symbols, and malformed loophole pairs")
    void textReader_rejectsMalformedGridAndPairs() {
        LegacyTextMazeReader reader = new LegacyTextMazeReader();
        assertThrows(IllegalStateException.class, () -> reader.read(utf8("id\nname\n8 8\n###\n")));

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
        assertThrows(IllegalStateException.class, () -> reader.read(utf8(badSymbol)));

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
        assertThrows(IllegalStateException.class, () -> reader.read(utf8(badPair)));
    }
}
