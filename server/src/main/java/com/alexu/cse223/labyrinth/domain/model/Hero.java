package com.alexu.cse223.labyrinth.domain.model;

import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents the player's explorer inside the labyrinth.
 * Starts at ENTRANCE with {@code initialLives} (3) and may accumulate lives via gems up to {@code maxLives} (5).
 */
public class Hero {
    private Position position;
    private int lives;
    private int gemsCollected;
    private final int maxLives;

    // v2 (DEPTHS) state. All counters start at 0; CLASSIC games never touch them.
    private Direction facing = Direction.RIGHT;
    private int soul;
    private int pickaxeCharges;
    private int riftCharges;
    private int dashCooldown;
    private int parryCooldown;
    private int specialCooldown;
    private String characterId = "";
    private boolean braced;
    private final Map<String, Integer> effects = new LinkedHashMap<>();

    /**
     * Creates a hero at the starting entrance position.
     *
     * @param startPosition starting coordinate (must be non-null)
     * @param initialLives  starting vitality count (positive)
     * @param maxLives      upper cap for lives gained via gems (e.g. 5)
     * @throws IllegalArgumentException if startPosition is null or lives limits are invalid
     */
    public Hero(Position startPosition, int initialLives, int maxLives) {
        if (startPosition == null) {
            throw new IllegalArgumentException("Start position must not be null");
        }
        if (initialLives <= 0 || maxLives < initialLives) {
            throw new IllegalArgumentException("Invalid initial/max lives configuration");
        }
        this.position = startPosition;
        this.lives = initialLives;
        this.maxLives = maxLives;
        this.gemsCollected = 0;
    }

    /**
     * Moves the hero to a new coordinate.
     *
     * @param pos destination coordinate, must not be null
     * @throws IllegalArgumentException if pos is null
     */
    public void moveTo(Position pos) {
        if (pos == null) {
            throw new IllegalArgumentException("Target position must not be null");
        }
        this.position = pos;
    }

    /**
     * Decrements lives by one, clamped at zero.
     */
    public void loseLife() {
        this.lives = Math.max(0, this.lives - 1);
    }

    /**
     * Increments lives by one when collecting a gem, capped at {@code maxLives}.
     */
    public void gainLife() {
        this.lives = Math.min(maxLives, this.lives + 1);
    }

    /**
     * Increments total gems collected during this expedition.
     */
    public void collectGem() {
        this.gemsCollected++;
    }

    /**
     * Returns whether the hero still has remaining lives.
     *
     * @return true if {@code lives > 0}
     */
    public boolean isAlive() {
        return lives > 0;
    }

    /** @return current hero grid coordinate */
    public Position getPosition() { return position; }

    /** @return remaining lives */
    public int getLives() { return lives; }

    /** @return total gems collected */
    public int getGemsCollected() { return gemsCollected; }

    /** @return maximum life cap */
    public int getMaxLives() { return maxLives; }

    // ---------------------------------------------------------------- v2 (DEPTHS)

    /**
     * Adds soul, clamped to {@code max}.
     *
     * @param n   soul to add
     * @param max capacity (normally {@code DepthsConfig.soulMax()})
     */
    public void addSoul(int n, int max) { soul = Math.min(max, soul + n); }

    /**
     * Spends soul. The caller must have validated that enough is held.
     *
     * @param n soul to remove
     */
    public void spendSoul(int n) { soul -= n; }

    /** Uses one pickaxe charge; does nothing when none are left. */
    public void useCharge() { if (pickaxeCharges > 0) pickaxeCharges--; }

    /**
     * Adds rift gun charges, clamped to {@code max}.
     *
     * @param n   charges to add
     * @param max capacity (normally {@code DepthsConfig.riftMax()})
     */
    public void addRift(int n, int max) { riftCharges = Math.min(max, riftCharges + n); }

    /** Uses one rift charge; does nothing when none are left. */
    public void useRift() { if (riftCharges > 0) riftCharges--; }

    /**
     * Tells whether a timed effect is active.
     *
     * @param id effect id, see {@link Effects}
     * @return true if the effect is currently on the hero
     */
    public boolean hasEffect(String id) { return effects.containsKey(id); }

    /**
     * Starts an effect, or extends it if already active (the longer duration wins).
     *
     * @param id    effect id
     * @param turns duration in turns
     */
    public void addEffect(String id, int turns) { effects.merge(id, turns, Math::max); }

    /**
     * Computes the light radius: reduced while the lamp gutters.
     *
     * @param cfg balance config, non-null
     * @return {@code gutterRadius} while LAMP_GUTTER is active, otherwise {@code lampRadius}
     */
    public int lampRadius(DepthsConfig cfg) {
        return hasEffect(Effects.LAMP_GUTTER) ? cfg.gutterRadius() : cfg.lampRadius();
    }

    /**
     * Called once at turn start: cooldowns tick down, the parry stance drops and effects age.
     *
     * @return ids of the effects that expired on this tick, in application order
     */
    public List<String> tickEffectsAndCooldowns() {
        if (dashCooldown > 0) dashCooldown--;
        if (parryCooldown > 0) parryCooldown--;
        if (specialCooldown > 0) specialCooldown--;
        braced = false;
        List<String> expired = new ArrayList<>();
        for (var it = effects.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            int left = en.getValue() - 1;   // note: Entry.setValue returns the OLD value, so compute first
            if (left <= 0) {
                expired.add(en.getKey());
                it.remove();
            } else {
                en.setValue(left);
            }
        }
        return expired;
    }

    /** @return direction the hero last moved or acted in; RIGHT at the start */
    public Direction getFacing() { return facing; }

    /** @param facing new facing, non-null */
    public void setFacing(Direction facing) { this.facing = facing; }

    /** @return soul currently held */
    public int getSoul() { return soul; }

    /** @return pickaxe charges left */
    public int getPickaxeCharges() { return pickaxeCharges; }

    /** @param n new pickaxe charge count */
    public void setPickaxeCharges(int n) { this.pickaxeCharges = n; }

    /** @return rift gun charges held */
    public int getRiftCharges() { return riftCharges; }

    /** @return turns until DASH is usable again; 0 means ready */
    public int getDashCooldown() { return dashCooldown; }

    /** @param n new dash cooldown in turns */
    public void setDashCooldown(int n) { this.dashCooldown = n; }

    /** @return turns until PARRY is usable again; 0 means ready */
    public int getParryCooldown() { return parryCooldown; }

    /** @param n new parry cooldown in turns */
    public void setParryCooldown(int n) { this.parryCooldown = n; }

    /** @return turns until SPECIAL ability is usable again; 0 means ready */
    public int getSpecialCooldown() { return specialCooldown; }

    /** @param n new special ability cooldown in turns */
    public void setSpecialCooldown(int n) { this.specialCooldown = n; }

    /** @return normalized character id (e.g. "smasher", "ziad", "omar", "adham", "badr", or "") */
    public String getCharacterId() { return characterId; }

    /** @param characterId character id to assign; "mohanad" is normalized to "smasher" */
    public void setCharacterId(String characterId) {
        if (characterId == null || characterId.isBlank()) {
            this.characterId = "";
            return;
        }
        String norm = characterId.trim().toLowerCase();
        this.characterId = "mohanad".equals(norm) ? "smasher" : norm;
    }

    /** @return true if this hero matches the given character id */
    public boolean isCharacter(String id) {
        return id != null && id.equalsIgnoreCase(this.characterId);
    }

    /** @return true while the hero is in the parry stance this turn */
    public boolean isBraced() { return braced; }

    /** @param braced whether the hero is in the parry stance */
    public void setBraced(boolean braced) { this.braced = braced; }

    /** @return live view of active effects, effect id to turns left, in application order */
    public Map<String, Integer> getEffects() { return effects; }
}