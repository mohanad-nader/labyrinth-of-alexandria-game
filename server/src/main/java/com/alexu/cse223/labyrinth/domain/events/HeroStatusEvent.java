package com.alexu.cse223.labyrinth.domain.events;

import com.alexu.cse223.labyrinth.domain.model.Hero;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v2: immutable snapshot of the hero's DEPTHS stats, published at the start of a new DEPTHS game
 * and at the end of every DEPTHS turn so the HUD stays event-fed. It has no lives field;
 * lives travel on LifeLost, GemCollected and Focused events.
 */
public class HeroStatusEvent extends GameEvent {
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
    private final String facing;
    private final List<Map<String, Object>> effects;

    /**
     * Takes a snapshot of the hero, so later changes to the hero do not alter this event.
     *
     * @param gameId session this event belongs to
     * @param hero   hero whose stats are captured, non-null
     * @param cfg    balance config supplying maxSoul, riftMax and the lamp radius rule, non-null
     */
    public HeroStatusEvent(String gameId, Hero hero, DepthsConfig cfg) {
        super(gameId, "HeroStatus");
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
        this.facing = hero.getFacing().name();
        List<Map<String, Object>> fx = new ArrayList<>();
        for (Map.Entry<String, Integer> e : hero.getEffects().entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getKey());
            m.put("turnsLeft", e.getValue());
            fx.add(m);
        }
        this.effects = List.copyOf(fx);
    }

    /** @return soul held */
    public int getSoul() { return soul; }

    /** @return soul capacity */
    public int getMaxSoul() { return maxSoul; }

    /** @return rift gun charges held */
    public int getRiftCharges() { return riftCharges; }

    /** @return rift gun capacity */
    public int getRiftMax() { return riftMax; }

    /** @return current light radius, reduced while the lamp gutters */
    public int getLampRadius() { return lampRadius; }

    /** @return pickaxe charges left */
    public int getPickaxeCharges() { return pickaxeCharges; }

    /** @return turns until DASH is usable */
    public int getDashCooldown() { return dashCooldown; }

    /** @return turns until PARRY is usable */
    public int getParryCooldown() { return parryCooldown; }

    /** @return turns until SPECIAL ability is usable */
    public int getSpecialCooldown() { return specialCooldown; }

    /** @return selected character ID */
    public String getCharacterId() { return characterId; }

    /** @return direction the hero faces, as a Direction name */
    public String getFacing() { return facing; }

    /** @return active effects as {@code {id, turnsLeft}} maps, in application order */
    public List<Map<String, Object>> getEffects() { return effects; }

    /** {@inheritDoc} */
    @Override
    public Map<String, Object> payload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("soul", soul);
        m.put("maxSoul", maxSoul);
        m.put("riftCharges", riftCharges);
        m.put("riftMax", riftMax);
        m.put("lampRadius", lampRadius);
        m.put("pickaxeCharges", pickaxeCharges);
        m.put("dashCooldown", dashCooldown);
        m.put("parryCooldown", parryCooldown);
        m.put("specialCooldown", specialCooldown);
        m.put("characterId", characterId);
        m.put("facing", facing);
        m.put("effects", effects);
        return m;
    }
}
