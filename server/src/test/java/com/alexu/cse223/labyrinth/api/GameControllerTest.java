package com.alexu.cse223.labyrinth.api;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.alexu.cse223.labyrinth.config.MazeBootstrap;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Hazard;
import com.alexu.cse223.labyrinth.domain.model.Pickup;
import com.alexu.cse223.labyrinth.domain.model.PickupKind;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.facade.GameFacade;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** End-to-end MockMvc tests: real controllers, facade and rules. Coordinates refer to maze-1. */
@SpringBootTest
@AutoConfigureMockMvc
class GameControllerTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private GameFacade facade;
    @Autowired
    private MazeBootstrap bootstrap;

    @BeforeEach
    void loadMazes() {
        // Other tests may clear the shared singleton registry.
        bootstrap.loadShippedMazes();
    }

    // ---------- helpers ----------

    private ResultActions create(String ruleSet) throws Exception {
        String rule = ruleSet == null ? "" : ",\"ruleSet\":\"" + ruleSet + "\"";
        return postJson("/api/games", "{\"playerName\":\"Nadia\",\"mazeId\":\"catacombs-1\","
            + "\"level\":\"EASY\",\"seed\":42" + rule + "}");
    }

    private String newGame(String ruleSet) throws Exception {
        String body = create(ruleSet).andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("gameId").asText();
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions move(String id, String direction) throws Exception {
        return postJson("/api/games/" + id + "/moves", "{\"direction\":\"" + direction + "\"}");
    }

    private ResultActions action(String id, String body) throws Exception {
        return postJson("/api/games/" + id + "/actions", body);
    }

    /** Removes enemies and places the hero, so a turn has one predictable outcome. */
    private GameState arrange(String id, int x, int y) {
        GameState state = facade.getGameState(id);
        state.getEnemies().clear();
        state.getHero().moveTo(new Position(x, y));
        return state;
    }

    private void expectBadRequest(ResultActions result) throws Exception {
        result.andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
            .andExpect(jsonPath("$.timestamp").exists());
    }

    // ---------- 201 ----------

    @Test
    void createWithoutRuleSetIsClassic() throws Exception {
        create(null).andExpect(status().isCreated())
            .andExpect(jsonPath("$.gameId").exists())
            .andExpect(jsonPath("$.playerName").value("Nadia"))
            .andExpect(jsonPath("$.ruleSet").value("CLASSIC"))
            .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
            .andExpect(jsonPath("$.turnNumber").value(0))
            .andExpect(jsonPath("$.level").value("EASY"))
            .andExpect(jsonPath("$.seed").value(42))
            .andExpect(jsonPath("$.maze.theme").value("PHARAONIC"))
            .andExpect(jsonPath("$.maze.cells[0][0]").value("WALL"))
            .andExpect(jsonPath("$.hero.riftCharges").value(0))
            .andExpect(jsonPath("$.hud.lives").value(3))
            .andExpect(jsonPath("$.hud.status").doesNotExist())
            .andExpect(jsonPath("$.score").doesNotExist());
    }

    @Test
    void createDepthsHasStatusFromTurnZero() throws Exception {
        create("DEPTHS").andExpect(status().isCreated())
            .andExpect(jsonPath("$.ruleSet").value("DEPTHS"))
            .andExpect(jsonPath("$.hero.facing").value("RIGHT"))
            .andExpect(jsonPath("$.hero.maxSoul").value(6))
            .andExpect(jsonPath("$.hero.riftMax").value(3))
            .andExpect(jsonPath("$.hero.lampRadius").value(3))
            .andExpect(jsonPath("$.hud.status.maxSoul").value(6))
            .andExpect(jsonPath("$.hud.status.riftMax").value(3));
    }

    // ---------- 200 / 204 ----------

    @Test
    void getGameAndHud() throws Exception {
        String id = newGame(null);
        mvc.perform(get("/api/games/" + id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.gameId").value(id))
            .andExpect(jsonPath("$.enemies[0].staggered").value(0));
        mvc.perform(get("/api/games/" + id + "/hud"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.position.x").value(1))
            .andExpect(jsonPath("$.turnNumber").value(0))
            .andExpect(jsonPath("$.level").value("EASY"));
    }

    @Test
    void moveCollectsGem() throws Exception {
        String id = newGame(null);
        arrange(id, 1, 1).getActiveGems().add(new Gem(new Position(2, 1)));
        move(id, "right").andExpect(status().isOk())
            .andExpect(jsonPath("$.turnNumber").value(1))
            .andExpect(jsonPath("$.hero.position.x").value(2))
            .andExpect(jsonPath("$.hud.position.x").value(2))
            .andExpect(jsonPath("$.hud.gemsCollected").value(1))
            .andExpect(jsonPath("$.events[?(@.type=='HeroMoved')]").isNotEmpty())
            .andExpect(jsonPath("$.events[?(@.type=='GemCollected')]").isNotEmpty());
    }

    @Test
    void moveIntoLoopholeTeleports() throws Exception {
        String id = newGame(null);
        arrange(id, 9, 3);
        move(id, "RIGHT").andExpect(status().isOk())
            .andExpect(jsonPath("$.hero.position.x").value(4))
            .andExpect(jsonPath("$.hero.position.y").value(11))
            .andExpect(jsonPath("$.events[?(@.type=='TeleportedThroughLoophole')]").isNotEmpty());
    }

    @Test
    void actionMove() throws Exception {
        String id = newGame("DEPTHS");
        arrange(id, 1, 1);
        action(id, "{\"type\":\"MOVE\",\"direction\":\"RIGHT\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hero.position.x").value(2));
    }

    @Test
    void actionDash() throws Exception {
        String id = newGame("DEPTHS");
        arrange(id, 1, 1);
        action(id, "{\"type\":\"dash\",\"direction\":\"right\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hero.position.x").value(3))
            .andExpect(jsonPath("$.hud.position.x").value(3))
            .andExpect(jsonPath("$.events[?(@.type=='Dashed')]").isNotEmpty());
    }

    @Test
    void actionStrike() throws Exception {
        String id = newGame("DEPTHS");
        arrange(id, 1, 1);
        action(id, "{\"type\":\"STRIKE\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.events[?(@.type=='Struck')].data.result").value("WHIFF"));
    }

    @Test
    void actionParry() throws Exception {
        String id = newGame("DEPTHS");
        arrange(id, 1, 1);
        action(id, "{\"type\":\"PARRY\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hero.parryCooldown").value(2))
            .andExpect(jsonPath("$.events[?(@.type=='ParryStance')]").isNotEmpty());
    }

    @Test
    void actionFire() throws Exception {
        String id = newGame("DEPTHS");
        arrange(id, 1, 1).getHero().addRift(1, 3);
        action(id, "{\"type\":\"FIRE\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hero.riftCharges").value(0))
            .andExpect(jsonPath("$.hud.status.riftCharges").value(0))
            .andExpect(jsonPath("$.events[?(@.type=='RiftFired')].data.bolts[*].direction",
                contains("UP", "DOWN", "LEFT", "RIGHT")))
            .andExpect(jsonPath("$.events[?(@.type=='RiftFired')].data.bolts[*].result",
                everyItem(equalTo("FIZZLE"))));
    }

    @Test
    void actionFocusHeals() throws Exception {
        String id = newGame("DEPTHS");
        arrange(id, 1, 1).getHero().addSoul(3, 6);
        action(id, "{\"type\":\"FOCUS\"}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hero.lives").value(4))
            .andExpect(jsonPath("$.hud.lives").value(4));
    }

    @Test
    void pickupsAndHazardsAreSerialized() throws Exception {
        String id = newGame("DEPTHS");
        GameState state = facade.getGameState(id);
        state.getPickups().add(new Pickup(PickupKind.ANKH, new Position(2, 1)));
        state.getHazards().add(new Hazard(new Position(3, 1), 2));
        mvc.perform(get("/api/games/" + id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.pickups[?(@.kind=='ANKH')]").isNotEmpty())
            .andExpect(jsonPath("$.hazards[0].kind").value("CAVE_IN"))
            .andExpect(jsonPath("$.hazards[0].turnsLeft").value(2))
            .andExpect(jsonPath("$.hazards[0].warningTurns").value(2));
    }

    @Test
    void restartReturnsOkWithNewSession() throws Exception {
        String id = newGame("DEPTHS");
        String body = mvc.perform(post("/api/games/" + id + "/restart"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ruleSet").value("DEPTHS"))
            .andExpect(jsonPath("$.seed").value(42))
            .andExpect(jsonPath("$.turnNumber").value(0))
            .andReturn().getResponse().getContentAsString();
        assertNotEquals(id, json.readTree(body).get("gameId").asText());
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        String id = newGame(null);
        mvc.perform(delete("/api/games/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/games/" + id)).andExpect(status().isNotFound());
    }

    // ---------- 400 ----------

    @Test
    void moveIntoWallCostsNoTurn() throws Exception {
        String id = newGame(null);
        expectBadRequest(move(id, "UP"));
        assertEquals(0, facade.getGameState(id).getTurnNumber());
    }

    @Test
    void badDirectionsAreRejected() throws Exception {
        String id = newGame("DEPTHS");
        expectBadRequest(move(id, "NORTH"));
        expectBadRequest(move(id, " "));
        expectBadRequest(action(id, "{\"type\":\"DASH\",\"direction\":\"NORTH\"}"));
        expectBadRequest(action(id, "{\"type\":\"DASH\"}"));
    }

    @Test
    void missingOrUnknownActionTypeIsRejected() throws Exception {
        String id = newGame("DEPTHS");
        expectBadRequest(action(id, "{}"));
        expectBadRequest(action(id, "{\"type\":\"RIFT_FIRE\"}"));
    }

    @Test
    void emptyRiftGunIsRejected() throws Exception {
        String id = newGame("DEPTHS");
        while (facade.getGameState(id).getHero().getRiftCharges() > 0) {
            facade.getGameState(id).getHero().useRift();
        }
        action(id, "{\"type\":\"FIRE\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Rift Gun is empty: collect a gem"));
        assertEquals(0, facade.getGameState(id).getTurnNumber());
    }

    @Test
    void abilitiesOnCooldownAreRejected() throws Exception {
        String id = newGame("DEPTHS");
        arrange(id, 1, 1).getHero().setDashCooldown(2);
        facade.getGameState(id).getHero().setParryCooldown(2);
        action(id, "{\"type\":\"DASH\",\"direction\":\"RIGHT\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(containsString("cooldown")));
        action(id, "{\"type\":\"PARRY\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(containsString("cooldown")));
    }

    @Test
    void depthsActionIsDisabledInClassic() throws Exception {
        String id = newGame(null);
        action(id, "{\"type\":\"DASH\",\"direction\":\"RIGHT\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(containsString("Unknown or disabled action")));
    }

    @Test
    void malformedJsonIsRejected() throws Exception {
        String id = newGame(null);
        for (String url : new String[] {"/api/games", "/api/games/" + id + "/moves",
            "/api/games/" + id + "/actions"}) {
            postJson(url, "{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
        }
    }

    @Test
    void invalidCreateRequestsAreRejected() throws Exception {
        expectBadRequest(postJson("/api/games", "{\"level\":\"EASY\"}"));
        expectBadRequest(postJson("/api/games", "{\"mazeId\":\"catacombs-1\"}"));
        expectBadRequest(postJson("/api/games",
            "{\"mazeId\":\"catacombs-1\",\"level\":\"NIGHTMARE\"}"));
        expectBadRequest(create("CHAOS"));
    }

    // ---------- 404 ----------

    @Test
    void unknownGameIsNotFoundOnEveryEndpoint() throws Exception {
        ResultActions[] results = {
            mvc.perform(get("/api/games/missing")),
            mvc.perform(get("/api/games/missing/hud")),
            move("missing", "RIGHT"),
            action("missing", "{\"type\":\"PARRY\"}"),
            mvc.perform(post("/api/games/missing/restart")),
            mvc.perform(delete("/api/games/missing"))
        };
        for (ResultActions result : results) {
            result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        }
    }

    @Test
    void unknownMazeIsNotFound() throws Exception {
        postJson("/api/games", "{\"mazeId\":\"nowhere\",\"level\":\"EASY\"}")
            .andExpect(status().isNotFound());
    }

    // ---------- 409 ----------

    private void expectFinished(String id) throws Exception {
        move(id, "LEFT").andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("GAME_FINISHED"));
        action(id, "{\"type\":\"PARRY\"}").andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("GAME_FINISHED"));
    }

    @Test
    void wonGameRejectsFurtherTurns() throws Exception {
        String id = newGame("DEPTHS");
        arrange(id, 13, 12);
        move(id, "DOWN").andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("WON"))
            .andExpect(jsonPath("$.score.livesRemaining").value(3))
            .andExpect(jsonPath("$.events[?(@.type=='GameEnded')]").isNotEmpty());
        expectFinished(id);
    }

    @Test
    void lostGameRejectsFurtherTurns() throws Exception {
        String id = newGame("DEPTHS");
        GameState state = arrange(id, 5, 5);
        while (state.getHero().getLives() > 1) {
            state.getHero().loseLife();
        }
        move(id, "RIGHT").andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("LOST"))
            .andExpect(jsonPath("$.events[?(@.type=='LifeLost')].data.cause").value("WELL"));
        expectFinished(id);
    }
}
