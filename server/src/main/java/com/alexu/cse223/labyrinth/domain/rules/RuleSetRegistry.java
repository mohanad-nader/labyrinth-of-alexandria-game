package com.alexu.cse223.labyrinth.domain.rules;

import com.alexu.cse223.labyrinth.domain.action.ActionRegistry;
import com.alexu.cse223.labyrinth.domain.creation.EntityFactory;
import com.alexu.cse223.labyrinth.domain.mechanic.AnkhSpawnMechanic;
import com.alexu.cse223.labyrinth.domain.mechanic.CaveInMechanic;
import com.alexu.cse223.labyrinth.domain.mechanic.CooldownAndEffectMechanic;
import com.alexu.cse223.labyrinth.domain.mechanic.EnemyRespawnMechanic;
import com.alexu.cse223.labyrinth.domain.mechanic.LampGutterMechanic;
import com.alexu.cse223.labyrinth.domain.mechanic.PickupMechanic;
import com.alexu.cse223.labyrinth.domain.mechanic.RiftChargeMechanic;
import com.alexu.cse223.labyrinth.domain.mechanic.SpecialAbilityMechanic;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registry and assembler of {@link RuleSet} definitions (CLASSIC and DEPTHS).
 */
public class RuleSetRegistry {

    private final Map<String, RuleSet> ruleSets = new LinkedHashMap<>();

    /**
     * Registers or replaces a rule set under its case-insensitive ID.
     *
     * @param ruleSet rule bundle, non-null
     * @return this registry for fluent chaining
     * @throws IllegalArgumentException if {@code ruleSet} or its ID is null or blank
     */
    public RuleSetRegistry register(RuleSet ruleSet) {
        if (ruleSet == null || ruleSet.id() == null || ruleSet.id().isBlank()) {
            throw new IllegalArgumentException("RuleSet and its ID must not be null or blank");
        }
        ruleSets.put(normalize(ruleSet.id()), ruleSet);
        return this;
    }

    /**
     * Looks up a registered rule set by ID (case-insensitive).
     *
     * @param id rule set identifier (e.g. {@code "CLASSIC"} or {@code "DEPTHS"})
     * @return matching {@link RuleSet}
     * @throws IllegalArgumentException if {@code id} is null, blank, or unknown
     */
    public RuleSet get(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("RuleSet ID is required");
        }
        RuleSet rs = ruleSets.get(normalize(id));
        if (rs == null) {
            throw new IllegalArgumentException("Unknown rule set: " + id);
        }
        return rs;
    }

    /**
     * Returns all registered rule sets in registration order.
     *
     * @return unmodifiable list of {@link RuleSet}s
     */
    public List<RuleSet> getAllRuleSets() {
        return List.copyOf(ruleSets.values());
    }

    /**
     * Assembles the complete DEPTHS rule set with all six actions, the DEPTHS contact resolver,
     * and all per-turn mechanics in execution order.
     *
     * @param cfg           DEPTHS balance settings, non-null
     * @param entityFactory entity factory, non-null
     * @return assembled {@link RuleSet#DEPTHS} rule bundle
     * @throws IllegalArgumentException if {@code cfg} or {@code entityFactory} is null
     */
    public RuleSet depths(DepthsConfig cfg, EntityFactory entityFactory) {
        if (cfg == null || entityFactory == null) {
            throw new IllegalArgumentException("DepthsConfig and EntityFactory must not be null");
        }
        ActionRegistry actions = ActionRegistry.depths(cfg)
            .register("TURN", com.alexu.cse223.labyrinth.domain.action.TurnAction::new)
            .register("SPECIAL", com.alexu.cse223.labyrinth.domain.action.SpecialAction::new);
        ContactResolver contact = new DepthsContactResolver(cfg);
        List<TurnMechanic> mechanics = List.of(
            new CooldownAndEffectMechanic(),
            new PickupMechanic(cfg),
            new RiftChargeMechanic(cfg),
            new CaveInMechanic(cfg),
            new LampGutterMechanic(cfg),
            new AnkhSpawnMechanic(cfg),
            new EnemyRespawnMechanic(),
            new SpecialAbilityMechanic());
        return new RuleSet(RuleSet.DEPTHS, actions, contact, mechanics, cfg);
    }

    private static String normalize(String id) {
        return id.trim().toUpperCase(Locale.ROOT);
    }
}
