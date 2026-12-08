package com.alexu.cse223.labyrinth.domain.rules;

import com.alexu.cse223.labyrinth.domain.action.ActionRegistry;
import com.alexu.cse223.labyrinth.domain.action.MoveAction;
import java.util.List;

/** A bundle of rules for one game mode: which actions exist, how contact resolves, which mechanics run. */
public final class RuleSet {
    public static final String CLASSIC = "CLASSIC";
    public static final String DEPTHS = "DEPTHS";

    private final String id;
    private final ActionRegistry actions;
    private final ContactResolver contact;
    private final List<TurnMechanic> mechanics;
    private final DepthsConfig cfg;

    /**
     * Creates a rule set.
     *
     * @param id        {@link #CLASSIC} or {@link #DEPTHS}
     * @param actions   registry of the actions the hero may take
     * @param contact   contact strategy
     * @param mechanics per-turn mechanics in execution order (copied)
     * @param cfg       balance numbers
     */
    public RuleSet(String id, ActionRegistry actions, ContactResolver contact,
                   List<TurnMechanic> mechanics, DepthsConfig cfg) {
        this.id = id;
        this.actions = actions;
        this.contact = contact;
        this.mechanics = List.copyOf(mechanics);
        this.cfg = cfg;
    }

    /**
     * The exact assignment rules: MOVE only, contact always hurts, no mechanics.
     *
     * @return the default rule set for every CLASSIC game and every v1 test
     */
    public static RuleSet classic() {
        return new RuleSet(CLASSIC, new ActionRegistry().register("MOVE", MoveAction::new),
                           (s, e, c) -> ContactOutcome.HERO_HIT, List.of(), DepthsConfig.defaults());
    }

    /** @return rule set id */
    public String id() { return id; }

    /** @return the action registry */
    public ActionRegistry actions() { return actions; }

    /** @return the contact strategy */
    public ContactResolver contact() { return contact; }

    /** @return the mechanics in execution order, unmodifiable */
    public List<TurnMechanic> mechanics() { return mechanics; }

    /** @return the balance numbers */
    public DepthsConfig cfg() { return cfg; }

    /** @return true if this is the DEPTHS rule set */
    public boolean isDepths() { return DEPTHS.equals(id); }
}
