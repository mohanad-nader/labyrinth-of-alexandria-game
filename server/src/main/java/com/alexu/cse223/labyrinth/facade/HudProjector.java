package com.alexu.cse223.labyrinth.facade;

import com.alexu.cse223.labyrinth.api.dto.EffectDto;
import com.alexu.cse223.labyrinth.api.dto.HeroStatusDto;
import com.alexu.cse223.labyrinth.api.dto.HudDto;
import com.alexu.cse223.labyrinth.api.dto.PositionDto;
import com.alexu.cse223.labyrinth.domain.events.GameEvent;
import com.alexu.cse223.labyrinth.domain.events.GameEventListener;
import com.alexu.cse223.labyrinth.domain.events.GameStartedEvent;
import com.alexu.cse223.labyrinth.domain.events.GemCollectedEvent;
import com.alexu.cse223.labyrinth.domain.events.HeroMovedEvent;
import com.alexu.cse223.labyrinth.domain.events.LifeLostEvent;
import com.alexu.cse223.labyrinth.domain.events.TeleportedEvent;
import com.alexu.cse223.labyrinth.domain.events.TurnCompletedEvent;
import com.alexu.cse223.labyrinth.domain.model.Position;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * Concrete Observer. Maintains each session's HUD exclusively from domain events,
 * never reading {@code GameState} or {@code GameEngine}.
 *
 * <p>v1 events are read through their getters. v2 events are read through
 * {@link GameEvent#getType()} and {@link GameEvent#payload()}, the contract of
 * Blueprint §14.4. Events that change nothing on the HUD are ignored
 * (for example {@code ParryStance}, {@code Parried} and {@code CaveInStruck});
 * their consequences arrive as {@code LifeLost}, {@code EffectApplied} or {@code HeroStatus}.
 */
public class HudProjector implements GameEventListener {

    private final Map<String, HudState> hudByGame = new ConcurrentHashMap<>();

    /**
     * Applies one domain event to the HUD of its game. Events for unknown games are
     * ignored, except {@code GameStarted}, which creates the projection.
     *
     * @param event published event, ignored if {@code null} or without a game ID
     */
    @Override
    public void onEvent(GameEvent event) {
        if (event == null || event.getGameId() == null) {
            return;
        }
        if (event instanceof GameStartedEvent started) {
            hudByGame.put(event.getGameId(), new HudState(
                started.getLives(),
                started.getHeroPosition(),
                0,
                started.getCompassBearing(),
                started.getCompassDirection(),
                0,
                started.getLevelId()));
            return;
        }
        HudState hud = hudByGame.get(event.getGameId());
        if (hud == null) {
            return;
        }
        synchronized (hud) {
            apply(hud, event);
        }
    }

    /**
     * Projects the current event-fed {@link HudState} into an API {@link HudDto}.
     *
     * @param gameId active or finished session ID
     * @return projected {@link HudDto}
     * @throws NoSuchElementException if no HUD projection exists for {@code gameId}
     */
    public HudDto getHud(String gameId) {
        HudState hud = gameId == null ? null : hudByGame.get(gameId);
        if (hud == null) {
            throw new NoSuchElementException("HUD not found for game: " + gameId);
        }
        synchronized (hud) {
            return new HudDto(
                hud.getLives(),
                new PositionDto(hud.getPosition().getX(), hud.getPosition().getY()),
                hud.getTurnNumber(),
                hud.getCompassBearing(),
                hud.getCompassDirection(),
                hud.getGemsCollected(),
                hud.getLevel(),
                hud.getStatus());
        }
    }

    /**
     * Evicts stored HUD state when a session is deleted.
     *
     * @param gameId session ID to remove, ignored if {@code null}
     */
    public void removeGame(String gameId) {
        if (gameId != null) {
            hudByGame.remove(gameId);
        }
    }

    private void apply(HudState hud, GameEvent event) {
        if (event instanceof HeroMovedEvent moved) {
            hud.setPosition(moved.getTo());
            hud.setCompassBearing(moved.getCompassBearing());
            hud.setCompassDirection(moved.getCompassDirection());
        } else if (event instanceof TeleportedEvent teleported) {
            hud.setPosition(teleported.getTo());
            hud.setCompassBearing(teleported.getCompassBearing());
            hud.setCompassDirection(teleported.getCompassDirection());
        } else if (event instanceof LifeLostEvent lifeLost) {
            hud.setLives(lifeLost.getCurrentLives());
            hud.setPosition(lifeLost.getRespawnPosition());
            hud.setCompassBearing(lifeLost.getCompassBearing());
            hud.setCompassDirection(lifeLost.getCompassDirection());
        } else if (event instanceof GemCollectedEvent gem) {
            hud.setLives(gem.getCurrentLives());
            hud.setGemsCollected(gem.getTotalGems());
        } else if (event instanceof TurnCompletedEvent completed) {
            hud.setTurnNumber(completed.getTurnNumber());
            hud.setCompassBearing(completed.getCompassBearing());
            hud.setCompassDirection(completed.getCompassDirection());
        } else {
            applyDepths(hud, event);
        }
    }

    private void applyDepths(HudState hud, GameEvent event) {
        Map<String, Object> data = event.payload();
        switch (event.getType()) {
            case "HeroStatus" -> hud.setStatus(HeroStatusDto.from(event));
            // A dash emits no HeroMoved event, so the position must be taken from here.
            case "Dashed" -> hud.setPosition(position(data.get("to")));
            // Lives are not part of HeroStatus, so a heal must be taken from here.
            case "Focused" -> {
                hud.setLives(number(data.get("lives")));
                updateStatus(hud, s -> s.withSoul(number(data.get("soul"))));
            }
            // The updates below keep the status right if the game ends before HeroStatus.
            case "RiftFired" ->
                updateStatus(hud, s -> s.withRiftCharges(Math.max(0, s.riftCharges() - 1)));
            case "ArtifactCharged" ->
                updateStatus(hud, s -> s.withRiftCharges(number(data.get("charges"))));
            case "WallBroken" ->
                updateStatus(hud, s -> s.withPickaxeCharges(number(data.get("chargesLeft"))));
            case "PickupCollected" -> {
                if (data.get("pickaxeCharges") instanceof Number charges) {
                    updateStatus(hud, s -> s.withPickaxeCharges(charges.intValue()));
                }
            }
            case "EffectApplied" -> updateStatus(hud, s -> s.withEffects(
                added(s.effects(), String.valueOf(data.get("id")), number(data.get("turns")))));
            case "EffectExpired" -> updateStatus(hud, s -> s.withEffects(
                without(s.effects(), String.valueOf(data.get("id")))));
            default -> {
                // No HUD field depends on this event.
            }
        }
    }

    private static void updateStatus(HudState hud, UnaryOperator<HeroStatusDto> change) {
        if (hud.getStatus() != null) {
            hud.setStatus(change.apply(hud.getStatus()));
        }
    }

    private static List<EffectDto> added(List<EffectDto> effects, String id, int turns) {
        int longest = effects.stream()
            .filter(e -> e.id().equals(id))
            .mapToInt(EffectDto::turnsLeft)
            .reduce(turns, Math::max);
        List<EffectDto> result = new ArrayList<>(without(effects, id));
        result.add(new EffectDto(id, longest));
        return result;
    }

    private static List<EffectDto> without(List<EffectDto> effects, String id) {
        return effects.stream().filter(e -> !e.id().equals(id)).toList();
    }

    private static Position position(Object value) {
        Map<?, ?> map = (Map<?, ?>) value;
        return new Position(number(map.get("x")), number(map.get("y")));
    }

    private static int number(Object value) {
        return ((Number) value).intValue();
    }
}
