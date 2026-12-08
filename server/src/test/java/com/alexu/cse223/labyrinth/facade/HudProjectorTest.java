package com.alexu.cse223.labyrinth.facade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.api.dto.EffectDto;
import com.alexu.cse223.labyrinth.api.dto.HudDto;
import com.alexu.cse223.labyrinth.domain.events.GameEvent;
import com.alexu.cse223.labyrinth.domain.events.GameStartedEvent;
import com.alexu.cse223.labyrinth.domain.events.GemCollectedEvent;
import com.alexu.cse223.labyrinth.domain.events.HeroMovedEvent;
import com.alexu.cse223.labyrinth.domain.events.HeroStatusEvent;
import com.alexu.cse223.labyrinth.domain.events.LifeLostEvent;
import com.alexu.cse223.labyrinth.domain.events.TeleportedEvent;
import com.alexu.cse223.labyrinth.domain.events.TurnCompletedEvent;
import com.alexu.cse223.labyrinth.domain.model.Direction;
import com.alexu.cse223.labyrinth.domain.model.GameStatus;
import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.model.Position;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Drives the projector with events only; no GameState or engine exists here. */
class HudProjectorTest {

    private static final String ID = "g1";
    private HudProjector projector;

    @BeforeEach
    void start() {
        projector = new HudProjector();
        projector.onEvent(new GameStartedEvent(ID, "EASY", new Position(1, 1), 3, 135.0, "SE"));
    }

    private static GameEvent event(String type, Map<String, Object> data) {
        return new GameEvent(ID, type) {
            @Override
            public Map<String, Object> payload() {
                return data;
            }
        };
    }

    private void sendStatus() {
        Hero hero = new Hero(new Position(1, 1), 3, 5);
        hero.addSoul(4, 6);
        hero.addRift(2, 3);
        hero.setPickaxeCharges(1);
        projector.onEvent(new HeroStatusEvent(ID, hero, DepthsConfig.defaults()));
    }

    private HudDto hud() {
        return projector.getHud(ID);
    }

    @Test
    void classicEventsUpdateHudAndLeaveStatusNull() {
        projector.onEvent(new HeroMovedEvent(ID, new Position(1, 1), new Position(2, 1),
            Direction.RIGHT, 90.0, "E"));
        assertEquals(2, hud().getPosition().getX());
        assertEquals("E", hud().getCompassDirection());

        projector.onEvent(new TeleportedEvent(ID, new Position(2, 1), new Position(5, 6),
            180.0, "S"));
        assertEquals(6, hud().getPosition().getY());

        projector.onEvent(new GemCollectedEvent(ID, new Position(5, 6), 4, 1));
        assertEquals(4, hud().getLives());
        assertEquals(1, hud().getGemsCollected());

        projector.onEvent(new LifeLostEvent(ID, 3, "WELL", new Position(1, 1), 135.0, "SE"));
        assertEquals(3, hud().getLives());
        assertEquals(1, hud().getPosition().getX());

        projector.onEvent(new TurnCompletedEvent(ID, 7, GameStatus.IN_PROGRESS, 45.0, "NE"));
        assertEquals(7, hud().getTurnNumber());
        assertEquals(45.0, hud().getCompassBearing());
        assertEquals("EASY", hud().getLevel());
        assertNull(hud().getStatus());
    }

    @Test
    void heroStatusPopulatesStatus() {
        sendStatus();
        assertEquals(4, hud().getStatus().soul());
        assertEquals(6, hud().getStatus().maxSoul());
        assertEquals(2, hud().getStatus().riftCharges());
        assertEquals(3, hud().getStatus().riftMax());
        assertEquals(1, hud().getStatus().pickaxeCharges());
        assertEquals("RIGHT", hud().getStatus().facing());
    }

    @Test
    void dashAndFocusUpdatePositionLivesAndSoul() {
        sendStatus();
        projector.onEvent(event("Dashed", Map.of("to", Map.of("x", 3, "y", 1))));
        projector.onEvent(event("Focused", Map.of("lives", 4, "soul", 1)));
        assertEquals(3, hud().getPosition().getX());
        assertEquals(4, hud().getLives());
        assertEquals(1, hud().getStatus().soul());
    }

    @Test
    void itemEventsUpdateCharges() {
        sendStatus();
        projector.onEvent(event("RiftFired", Map.of()));
        assertEquals(1, hud().getStatus().riftCharges());
        projector.onEvent(event("ArtifactCharged", Map.of("charges", 3)));
        assertEquals(3, hud().getStatus().riftCharges());
        projector.onEvent(event("PickupCollected", Map.of("pickaxeCharges", 3)));
        assertEquals(3, hud().getStatus().pickaxeCharges());
        projector.onEvent(event("PickupCollected", Map.of("kind", "ANKH")));
        assertEquals(3, hud().getStatus().pickaxeCharges());
        projector.onEvent(event("WallBroken", Map.of("chargesLeft", 2)));
        assertEquals(2, hud().getStatus().pickaxeCharges());
    }

    @Test
    void effectsAreAddedKeptLongestAndExpired() {
        sendStatus();
        projector.onEvent(event("EffectApplied", Map.of("id", "LAMP_GUTTER", "turns", 6)));
        projector.onEvent(event("EffectApplied", Map.of("id", "LAMP_GUTTER", "turns", 2)));
        assertEquals(List.of(new EffectDto("LAMP_GUTTER", 6)), hud().getStatus().effects());
        projector.onEvent(event("EffectExpired", Map.of("id", "LAMP_GUTTER")));
        assertTrue(hud().getStatus().effects().isEmpty());
    }

    @Test
    void depthsEventsWithoutStatusAreHarmless() {
        projector.onEvent(event("RiftFired", Map.of()));
        projector.onEvent(event("Parried", Map.of()));
        assertNull(hud().getStatus());
    }

    @Test
    void unknownAndRemovedGamesAreHandled() {
        projector.onEvent(null);
        projector.onEvent(new TurnCompletedEvent("other", 1, GameStatus.IN_PROGRESS, 0.0, "N"));
        assertThrows(NoSuchElementException.class, () -> projector.getHud("other"));
        assertThrows(NoSuchElementException.class, () -> projector.getHud(null));
        projector.removeGame(null);
        projector.removeGame(ID);
        assertThrows(NoSuchElementException.class, this::hud);
    }
}
