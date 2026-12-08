package com.alexu.cse223.labyrinth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.alexu.cse223.labyrinth.api.dto.GameEventDto;
import com.alexu.cse223.labyrinth.config.MazeBootstrap;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameState;
import com.alexu.cse223.labyrinth.domain.model.Gem;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.facade.GameFacade;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Blueprint §16.2: a fixed DEPTHS script on catacombs-1 with seed 42.
 * Record the golden file once with {@code mvn test -Dtest=GoldenTraceTest -Dgolden.record=true},
 * review it and commit it.
 */
@SpringBootTest
class GoldenTraceTest {

    private static final Path GOLDEN = Path.of("src/test/resources/golden/depths-42.json");

    @Autowired
    private GameFacade facade;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private MazeBootstrap bootstrap;

    @BeforeEach
    void loadMazes() {
        bootstrap.loadShippedMazes();
    }

    @Test
    void sameSeedGivesSameTrace() throws IOException {
        assertEquals(play(), play());
    }

    @Test
    void traceMatchesGoldenFile() throws IOException {
        JsonNode actual = play();
        if (Boolean.getBoolean("golden.record")) {
            Files.writeString(GOLDEN,
                json.writerWithDefaultPrettyPrinter().writeValueAsString(actual) + "\n");
        }
        JsonNode expected = json.readTree(Files.readString(GOLDEN));
        assumeTrue(!expected.isEmpty(), "Golden trace not recorded yet: " + GOLDEN);
        assertEquals(expected, actual);
    }

    private JsonNode play() throws IOException {
        GameState state = facade.startGame("golden", "catacombs-1", "EASY", 42L, "DEPTHS");
        String id = state.getGameId();
        ArrayNode trace = json.createArrayNode();
        record(trace, state);

        act(trace, id, "MOVE", Direction.RIGHT);
        act(trace, id, "MOVE", Direction.RIGHT);
        act(trace, id, "DASH", Direction.RIGHT);
        act(trace, id, "PARRY", null);
        // A charge keeps STRIKE legal even if the hazard placer cracked the wall ahead.
        state.getHero().setPickaxeCharges(3);
        act(trace, id, "STRIKE", null);

        // Arrange the gem pickup that charges the Rift Gun.
        state.getHero().moveTo(new Position(5, 1));
        state.getActiveGems().removeIf(g -> g.getPosition().equals(new Position(4, 1)));
        state.getActiveGems().add(new Gem(new Position(4, 1)));
        act(trace, id, "MOVE", Direction.LEFT);
        act(trace, id, "FIRE", null);

        state.getHero().spendSoul(state.getHero().getSoul());
        assertThrows(IllegalArgumentException.class, () -> facade.act(id, "FOCUS", null));

        // Re-read through text so that number node types match a parsed file.
        return json.readTree(json.writeValueAsString(trace));
    }

    private void act(ArrayNode trace, String id, String type, Direction direction) {
        record(trace, facade.act(id, type, direction));
    }

    private void record(ArrayNode trace, GameState state) {
        state.getLastTurnEvents().stream().map(GameEventDto::fromDomain).forEach(event -> {
            ObjectNode node = trace.addObject();
            node.put("type", event.getType());
            ObjectNode payload = json.valueToTree(event.getData());
            // Play time differs between runs.
            if (payload.get("score") instanceof ObjectNode score) {
                score.remove("elapsedTimeMs");
            }
            node.set("payload", payload);
        });
    }
}
