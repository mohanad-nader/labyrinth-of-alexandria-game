package com.alexu.cse223.labyrinth.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.alexu.cse223.labyrinth.config.AppConfig;
import com.alexu.cse223.labyrinth.config.LevelRegistrar;
import com.alexu.cse223.labyrinth.domain.strategy.LevelProfile;
import com.alexu.cse223.labyrinth.domain.strategy.RandomWalkStrategy;
import com.alexu.cse223.labyrinth.domain.strategy.StrategyRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class LevelControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void listsThreeLevelsInOrder() throws Exception {
        mvc.perform(get("/api/levels"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].id").value("EASY"))
            .andExpect(jsonPath("$[0].enemyCount").value(2))
            .andExpect(jsonPath("$[1].id").value("MEDIUM"))
            .andExpect(jsonPath("$[1].enemyCount").value(3))
            .andExpect(jsonPath("$[2].id").value("HARD"))
            .andExpect(jsonPath("$[2].enemyCount").value(4))
            .andExpect(jsonPath("$[0].displayName").isNotEmpty())
            .andExpect(jsonPath("$[0].description").isNotEmpty());
    }

    @Test
    void registrarAddsFourthLevel() {
        LevelRegistrar extra = registry -> registry.register(new LevelProfile(
            "EXTREME", "Extreme", "test level", 5, RandomWalkStrategy::new));
        StrategyRegistry registry = new AppConfig().strategyRegistry(5, List.of(extra));
        assertEquals(4, registry.getAllLevels().size());
        assertEquals(5, registry.get("extreme").getEnemyCount());
    }

    @Test
    void allowsAngularOrigin() throws Exception {
        mvc.perform(options("/api/levels")
                .header("Origin", "http://localhost:4200")
                .header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }

    @Test
    void rejectsOtherOrigins() throws Exception {
        mvc.perform(options("/api/levels")
                .header("Origin", "http://example.com")
                .header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isForbidden());
    }
}
