package com.alexu.cse223.labyrinth.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.Effects;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class HeroTest {

    private static final DepthsConfig CFG = DepthsConfig.defaults();

    private static Hero hero() {
        return new Hero(new Position(1, 1), 3, 5);
    }

    // ================================================================== CLASSIC behaviour

    @Nested
    @DisplayName("CLASSIC rules")
    class Classic {

        @Test
        @DisplayName("a new hero stands at the start with the given lives, no gems, and is alive")
        void initialState() {
            Hero h = hero();
            assertEquals(new Position(1, 1), h.getPosition());
            assertEquals(3, h.getLives());
            assertEquals(5, h.getMaxLives());
            assertEquals(0, h.getGemsCollected());
            assertTrue(h.isAlive());
        }

        @Test
        @DisplayName("invalid construction is rejected: null start, non-positive lives, cap below start")
        void invalidConstruction() {
            assertThrows(IllegalArgumentException.class, () -> new Hero(null, 3, 5));
            assertThrows(IllegalArgumentException.class, () -> new Hero(new Position(1, 1), 0, 5));
            assertThrows(IllegalArgumentException.class, () -> new Hero(new Position(1, 1), -1, 5));
            assertThrows(IllegalArgumentException.class, () -> new Hero(new Position(1, 1), 4, 3));
        }

        @Test
        @DisplayName("start lives equal to the cap is allowed")
        void startEqualsCap() {
            assertEquals(5, new Hero(new Position(1, 1), 5, 5).getLives());
        }

        @Test
        @DisplayName("moveTo changes the position; null is rejected and changes nothing")
        void moveTo() {
            Hero h = hero();
            h.moveTo(new Position(4, 2));
            assertEquals(new Position(4, 2), h.getPosition());
            assertThrows(IllegalArgumentException.class, () -> h.moveTo(null));
            assertEquals(new Position(4, 2), h.getPosition());
        }

        @Test
        @DisplayName("loseLife costs one life; at zero the hero is dead and lives never go negative")
        void loseLife() {
            Hero h = hero();
            h.loseLife();
            assertEquals(2, h.getLives());
            assertTrue(h.isAlive());
            h.loseLife();
            h.loseLife();
            assertEquals(0, h.getLives());
            assertFalse(h.isAlive());
            h.loseLife();
            assertEquals(0, h.getLives());
        }

        @Test
        @DisplayName("gainLife adds one life and stops at the 5-life cap")
        void gainLifeCap() {
            Hero h = hero();
            h.gainLife();
            h.gainLife();
            assertEquals(5, h.getLives());
            h.gainLife();
            assertEquals(5, h.getLives());
        }

        @Test
        @DisplayName("collectGem counts gems and does not touch lives by itself")
        void collectGem() {
            Hero h = hero();
            h.collectGem();
            h.collectGem();
            assertEquals(2, h.getGemsCollected());
            assertEquals(3, h.getLives());
        }

        @Test
        @DisplayName("losing then regaining a life works up to the cap")
        void loseThenGain() {
            Hero h = hero();
            h.loseLife();
            h.gainLife();
            h.gainLife();
            assertEquals(4, h.getLives());
        }
    }

    // ================================================================== v2 defaults

    @Nested
    @DisplayName("DEPTHS state, defaults")
    class DepthsDefaults {

        @Test
        @DisplayName("a new hero faces RIGHT with no soul, charges, cooldowns, stance or effects")
        void defaults() {
            Hero h = hero();
            assertEquals(Direction.RIGHT, h.getFacing());
            assertEquals(0, h.getSoul());
            assertEquals(0, h.getPickaxeCharges());
            assertEquals(0, h.getRiftCharges());
            assertEquals(0, h.getDashCooldown());
            assertEquals(0, h.getParryCooldown());
            assertFalse(h.isBraced());
            assertTrue(h.getEffects().isEmpty());
            assertFalse(h.hasEffect(Effects.SUN_BLESSED));
        }

        @Test
        @DisplayName("the default lamp radius is the configured normal radius")
        void defaultLamp() {
            assertEquals(CFG.lampRadius(), hero().lampRadius(CFG));
        }
    }

    // ================================================================== facing, soul, charges

    @Nested
    @DisplayName("DEPTHS facing, soul and charges")
    class Resources {

        @Test
        @DisplayName("setFacing changes the facing")
        void facing() {
            Hero h = hero();
            h.setFacing(Direction.UP);
            assertEquals(Direction.UP, h.getFacing());
        }

        @Test
        @DisplayName("addSoul adds up and is clamped to the capacity")
        void soulClamp() {
            Hero h = hero();
            h.addSoul(2, 6);
            h.addSoul(3, 6);
            assertEquals(5, h.getSoul());
            h.addSoul(10, 6);
            assertEquals(6, h.getSoul());
        }

        @Test
        @DisplayName("spendSoul subtracts the amount")
        void spendSoul() {
            Hero h = hero();
            h.addSoul(5, 6);
            h.spendSoul(3);
            assertEquals(2, h.getSoul());
        }

        @Test
        @DisplayName("pickaxe charges: set, use one, and never go below zero")
        void pickaxe() {
            Hero h = hero();
            h.setPickaxeCharges(2);
            h.useCharge();
            assertEquals(1, h.getPickaxeCharges());
            h.useCharge();
            h.useCharge();
            assertEquals(0, h.getPickaxeCharges());
        }

        @Test
        @DisplayName("rift charges: add is clamped to the capacity, use never goes below zero")
        void rift() {
            Hero h = hero();
            h.addRift(2, 3);
            assertEquals(2, h.getRiftCharges());
            h.addRift(5, 3);
            assertEquals(3, h.getRiftCharges());
            h.useRift();
            assertEquals(2, h.getRiftCharges());
            h.useRift();
            h.useRift();
            h.useRift();
            assertEquals(0, h.getRiftCharges());
        }

        @Test
        @DisplayName("cooldown setters and the parry stance are stored")
        void cooldownsAndStance() {
            Hero h = hero();
            h.setDashCooldown(3);
            h.setParryCooldown(2);
            h.setBraced(true);
            assertEquals(3, h.getDashCooldown());
            assertEquals(2, h.getParryCooldown());
            assertTrue(h.isBraced());
        }
    }

    // ================================================================== effects, tick, lamp

    @Nested
    @DisplayName("DEPTHS effects, ticking and lamp radius")
    class EffectsAndTick {

        @Test
        @DisplayName("addEffect starts an effect; a longer duration extends it, a shorter one never shortens it")
        void addEffectMergesToLongest() {
            Hero h = hero();
            h.addEffect(Effects.SUN_BLESSED, 3);
            assertTrue(h.hasEffect(Effects.SUN_BLESSED));
            assertEquals(3, h.getEffects().get(Effects.SUN_BLESSED));
            h.addEffect(Effects.SUN_BLESSED, 6);
            assertEquals(6, h.getEffects().get(Effects.SUN_BLESSED));
            h.addEffect(Effects.SUN_BLESSED, 2);
            assertEquals(6, h.getEffects().get(Effects.SUN_BLESSED));
        }

        @Test
        @DisplayName("getEffects keeps the order the effects were applied in")
        void effectOrder() {
            Hero h = hero();
            h.addEffect(Effects.LAMP_GUTTER, 4);
            h.addEffect(Effects.SUN_BLESSED, 4);
            assertEquals(List.of(Effects.LAMP_GUTTER, Effects.SUN_BLESSED), new ArrayList<>(h.getEffects().keySet()));
        }

        @Test
        @DisplayName("a 1-turn effect expires on the very first tick")
        void oneTurnEffectExpiresImmediately() {
            Hero h = hero();
            h.addEffect(Effects.SUN_BLESSED, 1);
            assertEquals(List.of(Effects.SUN_BLESSED), h.tickEffectsAndCooldowns());
            assertFalse(h.hasEffect(Effects.SUN_BLESSED));
            assertTrue(h.getEffects().isEmpty());
        }

        @Test
        @DisplayName("an N-turn effect survives N-1 ticks and expires on tick N, leaving no zero-turn entry behind")
        void effectExpiresOnTickN() {
            Hero h = hero();
            h.addEffect(Effects.LAMP_GUTTER, 3);
            assertTrue(h.tickEffectsAndCooldowns().isEmpty());
            assertEquals(2, h.getEffects().get(Effects.LAMP_GUTTER));
            assertTrue(h.tickEffectsAndCooldowns().isEmpty());
            assertEquals(1, h.getEffects().get(Effects.LAMP_GUTTER));
            assertEquals(List.of(Effects.LAMP_GUTTER), h.tickEffectsAndCooldowns());
            assertFalse(h.getEffects().containsKey(Effects.LAMP_GUTTER));
        }

        @Test
        @DisplayName("several effects age independently and expire in application order")
        void independentEffects() {
            Hero h = hero();
            h.addEffect(Effects.LAMP_GUTTER, 2);
            h.addEffect(Effects.SUN_BLESSED, 1);
            assertEquals(List.of(Effects.SUN_BLESSED), h.tickEffectsAndCooldowns());
            assertTrue(h.hasEffect(Effects.LAMP_GUTTER));
            assertEquals(List.of(Effects.LAMP_GUTTER), h.tickEffectsAndCooldowns());
            h.addEffect(Effects.SUN_BLESSED, 1);
            h.addEffect(Effects.LAMP_GUTTER, 1);
            assertEquals(List.of(Effects.SUN_BLESSED, Effects.LAMP_GUTTER), h.tickEffectsAndCooldowns());
        }

        @Test
        @DisplayName("a tick counts cooldowns down to zero and never below")
        void cooldownsTickDown() {
            Hero h = hero();
            h.setDashCooldown(2);
            h.setParryCooldown(1);
            h.tickEffectsAndCooldowns();
            assertEquals(1, h.getDashCooldown());
            assertEquals(0, h.getParryCooldown());
            h.tickEffectsAndCooldowns();
            h.tickEffectsAndCooldowns();
            assertEquals(0, h.getDashCooldown());
            assertEquals(0, h.getParryCooldown());
        }

        @Test
        @DisplayName("a tick drops the parry stance")
        void tickDropsStance() {
            Hero h = hero();
            h.setBraced(true);
            h.tickEffectsAndCooldowns();
            assertFalse(h.isBraced());
        }

        @Test
        @DisplayName("a tick with nothing active changes nothing and reports nothing expired")
        void emptyTick() {
            Hero h = hero();
            assertTrue(h.tickEffectsAndCooldowns().isEmpty());
            assertEquals(3, h.getLives());
        }

        @Test
        @DisplayName("lampRadius shrinks to the gutter radius while LAMP_GUTTER is active and recovers when it expires")
        void lampRadiusFollowsGutter() {
            Hero h = hero();
            assertEquals(CFG.lampRadius(), h.lampRadius(CFG));
            h.addEffect(Effects.LAMP_GUTTER, 2);
            assertEquals(CFG.gutterRadius(), h.lampRadius(CFG));
            assertTrue(CFG.gutterRadius() < CFG.lampRadius());
            h.tickEffectsAndCooldowns();
            assertEquals(CFG.gutterRadius(), h.lampRadius(CFG));
            h.tickEffectsAndCooldowns();
            assertEquals(CFG.lampRadius(), h.lampRadius(CFG));
        }

        @Test
        @DisplayName("SUN_BLESSED does not change the lamp radius")
        void sunBlessedLeavesLampAlone() {
            Hero h = hero();
            h.addEffect(Effects.SUN_BLESSED, 5);
            assertEquals(CFG.lampRadius(), h.lampRadius(CFG));
        }

        @Test
        @DisplayName("lampRadius uses the radii of the config it is given")
        void lampRadiusUsesGivenConfig() {
            DepthsConfig custom = new DepthsConfig(6, 3, 3, 2, 3, 3, 7, 2, 6, 0.04, 6, 8, 6, 9, 14, 3, 2, 3, 8, 6);
            Hero h = hero();
            assertEquals(7, h.lampRadius(custom));
            h.addEffect(Effects.LAMP_GUTTER, 1);
            assertEquals(2, h.lampRadius(custom));
        }
    }
}
