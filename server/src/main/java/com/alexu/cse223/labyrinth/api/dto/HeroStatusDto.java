package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.events.GameEvent;
import java.util.List;
import java.util.Map;

/**
 * Immutable DEPTHS hero status shown by the HUD, built only from event payloads.
 *
 * @param soul           current Soul
 * @param maxSoul        Soul capacity
 * @param riftCharges    current Rift Gun charges
 * @param riftMax        Rift Gun capacity
 * @param lampRadius     visible radius around the hero
 * @param pickaxeCharges pickaxe uses left
 * @param dashCooldown   turns until DASH is ready
 * @param parryCooldown  turns until PARRY is ready
 * @param facing         direction the hero faces
 * @param effects        active timed effects
 */
public record HeroStatusDto(int soul, int maxSoul, int riftCharges, int riftMax, int lampRadius,
                            int pickaxeCharges, int dashCooldown, int parryCooldown,
                            int specialCooldown, String characterId,
                            String facing, List<EffectDto> effects) {

    /** Copies the effect list so the record stays immutable. */
    public HeroStatusDto {
        characterId = characterId == null ? "" : characterId;
        effects = List.copyOf(effects);
    }

    /** Backwards-compatible 10-argument constructor. */
    public HeroStatusDto(int soul, int maxSoul, int riftCharges, int riftMax, int lampRadius,
                         int pickaxeCharges, int dashCooldown, int parryCooldown,
                         String facing, List<EffectDto> effects) {
        this(soul, maxSoul, riftCharges, riftMax, lampRadius, pickaxeCharges,
             dashCooldown, parryCooldown, 0, "", facing, effects);
    }

    /**
     * Builds a status block from a {@code HeroStatus} event.
     *
     * @param event event whose payload follows the Blueprint §14.4 keys
     * @return status snapshot
     * @throws IllegalArgumentException if a required payload key is missing or not numeric
     */
    public static HeroStatusDto from(GameEvent event) {
        Map<String, Object> data = event.payload();
        List<EffectDto> effects = ((List<?>) data.getOrDefault("effects", List.of())).stream()
            .map(item -> (Map<?, ?>) item)
            .map(item -> new EffectDto(String.valueOf(item.get("id")), number(item.get("turnsLeft"))))
            .toList();
        return new HeroStatusDto(
            number(data.get("soul")),
            number(data.get("maxSoul")),
            number(data.get("riftCharges")),
            number(data.get("riftMax")),
            number(data.get("lampRadius")),
            number(data.get("pickaxeCharges")),
            number(data.get("dashCooldown")),
            number(data.get("parryCooldown")),
            data.containsKey("specialCooldown") ? number(data.get("specialCooldown")) : 0,
            String.valueOf(data.getOrDefault("characterId", "")),
            String.valueOf(data.get("facing")),
            effects);
    }

    /**
     * Copies this status with a new Soul value.
     *
     * @param newSoul current Soul
     * @return updated copy
     */
    public HeroStatusDto withSoul(int newSoul) {
        return new HeroStatusDto(newSoul, maxSoul, riftCharges, riftMax, lampRadius,
            pickaxeCharges, dashCooldown, parryCooldown, specialCooldown, characterId, facing, effects);
    }

    /**
     * Copies this status with a new Rift Gun charge count.
     *
     * @param charges current charges
     * @return updated copy
     */
    public HeroStatusDto withRiftCharges(int charges) {
        return new HeroStatusDto(soul, maxSoul, charges, riftMax, lampRadius,
            pickaxeCharges, dashCooldown, parryCooldown, specialCooldown, characterId, facing, effects);
    }

    /**
     * Copies this status with a new pickaxe charge count.
     *
     * @param charges pickaxe uses left
     * @return updated copy
     */
    public HeroStatusDto withPickaxeCharges(int charges) {
        return new HeroStatusDto(soul, maxSoul, riftCharges, riftMax, lampRadius,
            charges, dashCooldown, parryCooldown, specialCooldown, characterId, facing, effects);
    }

    /**
     * Copies this status with a new effect list.
     *
     * @param newEffects active effects
     * @return updated copy
     */
    public HeroStatusDto withEffects(List<EffectDto> newEffects) {
        return new HeroStatusDto(soul, maxSoul, riftCharges, riftMax, lampRadius,
            pickaxeCharges, dashCooldown, parryCooldown, specialCooldown, characterId, facing, newEffects);
    }

    private static int number(Object value) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        throw new IllegalArgumentException("HeroStatus payload value is not a number: " + value);
    }
}
