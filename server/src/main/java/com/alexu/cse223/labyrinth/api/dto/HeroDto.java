package com.alexu.cse223.labyrinth.api.dto;

import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import java.util.List;

/** Hero snapshot for API responses. */
public class HeroDto {

    private final PositionDto position;
    private final int lives;
    private final int maxLives;
    private final int gemsCollected;
    private final String facing;
    private final int soul;
    private final int maxSoul;
    private final int riftCharges;
    private final int riftMax;
    private final int lampRadius;
    private final int pickaxeCharges;
    private final int dashCooldown;
    private final int parryCooldown;
    private final int specialCooldown;
    private final String characterId;
    private final List<EffectDto> effects;

    private HeroDto(Hero hero, DepthsConfig cfg) {
        this.position = PositionDto.fromDomain(hero.getPosition());
        this.lives = hero.getLives();
        this.maxLives = hero.getMaxLives();
        this.gemsCollected = hero.getGemsCollected();
        this.facing = hero.getFacing().name();
        this.soul = hero.getSoul();
        this.maxSoul = cfg.soulMax();
        this.riftCharges = hero.getRiftCharges();
        this.riftMax = cfg.riftMax();
        this.lampRadius = hero.lampRadius(cfg);
        this.pickaxeCharges = hero.getPickaxeCharges();
        this.dashCooldown = hero.getDashCooldown();
        this.parryCooldown = hero.getParryCooldown();
        this.specialCooldown = hero.getSpecialCooldown();
        this.characterId = hero.getCharacterId();
        this.effects = hero.getEffects().entrySet().stream()
            .map(e -> new EffectDto(e.getKey(), e.getValue()))
            .toList();
    }

    /**
     * Maps a domain hero.
     *
     * @param hero domain hero
     * @param cfg  balance numbers of the session's rule set
     * @return hero payload
     */
    public static HeroDto fromDomain(Hero hero, DepthsConfig cfg) {
        return new HeroDto(hero, cfg);
    }

    /** @return hero position */
    public PositionDto getPosition() { return position; }

    /** @return current lives */
    public int getLives() { return lives; }

    /** @return life cap */
    public int getMaxLives() { return maxLives; }

    /** @return gems collected */
    public int getGemsCollected() { return gemsCollected; }

    /** @return direction the hero faces */
    public String getFacing() { return facing; }

    /** @return current Soul */
    public int getSoul() { return soul; }

    /** @return Soul capacity */
    public int getMaxSoul() { return maxSoul; }

    /** @return current Rift Gun charges */
    public int getRiftCharges() { return riftCharges; }

    /** @return Rift Gun capacity */
    public int getRiftMax() { return riftMax; }

    /** @return visible radius around the hero */
    public int getLampRadius() { return lampRadius; }

    /** @return pickaxe uses left */
    public int getPickaxeCharges() { return pickaxeCharges; }

    /** @return turns until DASH is ready */
    public int getDashCooldown() { return dashCooldown; }

    /** @return turns until PARRY is ready */
    public int getParryCooldown() { return parryCooldown; }

    /** @return turns until SPECIAL ability is ready */
    public int getSpecialCooldown() { return specialCooldown; }

    /** @return selected character ID */
    public String getCharacterId() { return characterId; }

    /** @return active timed effects */
    public List<EffectDto> getEffects() { return effects; }
}
