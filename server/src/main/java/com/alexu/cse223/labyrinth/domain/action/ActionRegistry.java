package com.alexu.cse223.labyrinth.domain.action;

import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Maps action types to factories. Adding a hero action means registering one factory. */
public final class ActionRegistry {
    private final Map<String, Function<ActionSpec, HeroAction>> factories = new LinkedHashMap<>();

    /**
     * Wires the CLASSIC rule set's actions: MOVE only.
     *
     * @return a new registry holding MOVE
     */
    public static ActionRegistry classic() {
        return new ActionRegistry().register("MOVE", MoveAction::new);
    }

    /**
     * Wires all six DEPTHS actions: MOVE, DASH, STRIKE, PARRY, FOCUS and FIRE.
     *
     * @param cfg balance numbers handed to the five Depths actions
     * @return a new registry holding the six actions in that order
     */
    public static ActionRegistry depths(DepthsConfig cfg) {
        return new ActionRegistry()
            .register("MOVE", MoveAction::new)
            .register("DASH", spec -> new DashAction(spec, cfg))
            .register("STRIKE", spec -> new StrikeAction(spec, cfg))
            .register("PARRY", spec -> new ParryAction(spec, cfg))
            .register("FOCUS", spec -> new FocusAction(spec, cfg))
            .register("FIRE", spec -> new FireAction(spec, cfg));
    }

    /**
     * Registers a factory for an action type (case-insensitive).
     *
     * @param type    action type such as "MOVE"
     * @param factory builds the action from the player's request
     * @return this registry, for chaining
     */
    public ActionRegistry register(String type, Function<ActionSpec, HeroAction> factory) {
        factories.put(type.toUpperCase(), factory);
        return this;
    }

    /**
     * Builds the action the player asked for.
     *
     * @param spec the player's request
     * @return a new action instance
     * @throws IllegalArgumentException if the type is missing, unknown or disabled in this rule set (HTTP 400)
     */
    public HeroAction create(ActionSpec spec) {
        Function<ActionSpec, HeroAction> f = factories.get(spec.type() == null ? "" : spec.type().toUpperCase());
        if (f == null) {
            throw new IllegalArgumentException("Unknown or disabled action: " + spec.type());
        }
        return f.apply(spec);
    }

    /** @return the registered action types in registration order, unmodifiable */
    public Set<String> types() {
        return Collections.unmodifiableSet(factories.keySet());
    }
}
