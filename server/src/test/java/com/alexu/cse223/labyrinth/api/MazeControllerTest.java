package com.alexu.cse223.labyrinth.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.alexu.cse223.labyrinth.config.MazeBootstrap;
import com.alexu.cse223.labyrinth.config.ThemeRegistry;
import com.alexu.cse223.labyrinth.repository.GameRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class MazeControllerTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private GameRegistry registry;
    @Autowired
    private MazeBootstrap bootstrap;

    @BeforeEach
    void onlyShippedMazes() {
        registry.clear();
        bootstrap.loadShippedMazes();
    }

    @Test
    void listsFourMazesWithThemes() throws Exception {
        ResultActions result = mvc.perform(get("/api/mazes"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(4));
        expectMaze(result, 0, "catacombs-1", "PHARAONIC", "JSON", 15, 15);
        expectMaze(result, 1, "catacombs-2", "GREEK", "JSON", 20, 15);
        expectMaze(result, 2, "catacombs-3", "LIBRARY", "JSON", 25, 17);
        expectMaze(result, 3, "maze-legacy", "CATACOMB", "LEGACY_TXT", 12, 10);
    }

    @Test
    void unknownOrMissingIdGetsDefaultTheme() {
        ThemeRegistry themes = new ThemeRegistry();
        assertEquals("CATACOMB", themes.themeOf("nowhere"));
        assertEquals("CATACOMB", themes.themeOf(null));
    }

    private void expectMaze(ResultActions result, int index, String id, String theme,
                            String format, int width, int height) throws Exception {
        String path = "$[" + index + "].";
        result.andExpect(jsonPath(path + "id").value(id))
            .andExpect(jsonPath(path + "name").isNotEmpty())
            .andExpect(jsonPath(path + "theme").value(theme))
            .andExpect(jsonPath(path + "sourceFormat").value(format))
            .andExpect(jsonPath(path + "width").value(width))
            .andExpect(jsonPath(path + "height").value(height));
    }
}
