package com.alexu.cse223.labyrinth.domain.rules;

/**
 * v2: every balance number of the DEPTHS rule set (bound from application.properties by the config layer).
 *
 * @param soulMax          maximum soul the hero can hold
 * @param focusCost        soul spent by FOCUS
 * @param dashCooldown     turns before DASH is usable again
 * @param parryCooldown    turns before PARRY is usable again
 * @param pickaxeCharges   charges granted by a pickaxe pickup
 * @param crackedWalls     cracked walls placed per maze
 * @param lampRadius       normal light radius
 * @param gutterRadius     light radius while the lamp gutters
 * @param gutterTurns      duration of the gutter effect
 * @param ankhP            per-turn chance an ankh spawns
 * @param ankhTurns        duration of the SUN_BLESSED effect
 * @param respawnDelay     turns before a slain enemy returns
 * @param caveInFirstTurn  first turn a cave-in may be warned
 * @param caveInIntervalMin minimum turns between cave-ins
 * @param caveInIntervalMax maximum turns between cave-ins
 * @param caveInCells      cells marked per cave-in
 * @param caveInWarning    warning turns before the collapse
 * @param riftMax          rift gun charge capacity
 * @param riftRange        rift bolt range in cells
 * @param riftBanishMin    minimum banish distance of a hit enemy
 */
public record DepthsConfig(int soulMax, int focusCost, int dashCooldown, int parryCooldown, int pickaxeCharges, int crackedWalls,
                           int lampRadius, int gutterRadius, int gutterTurns, double ankhP, int ankhTurns, int respawnDelay,
                           int caveInFirstTurn, int caveInIntervalMin, int caveInIntervalMax, int caveInCells, int caveInWarning,
                           int riftMax, int riftRange, int riftBanishMin) {

    /**
     * Returns the default balance used when nothing is configured.
     *
     * @return a config holding the spec's default numbers
     */
    public static DepthsConfig defaults() {
        return new DepthsConfig(6, 3, 3, 2, 3, 3, 3, 1, 6, 0.04, 6, 8, 6, 9, 14, 3, 2, 3, 8, 6);
    }
}
