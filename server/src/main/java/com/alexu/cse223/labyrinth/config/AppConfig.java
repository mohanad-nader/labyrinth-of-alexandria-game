package com.alexu.cse223.labyrinth.config;

import com.alexu.cse223.labyrinth.domain.creation.CatacombEntityFactory;
import com.alexu.cse223.labyrinth.domain.creation.EntityFactory;
import com.alexu.cse223.labyrinth.domain.creation.HazardPlacer;
import com.alexu.cse223.labyrinth.domain.engine.GameEngine;
import com.alexu.cse223.labyrinth.domain.events.EventLogObserver;
import com.alexu.cse223.labyrinth.domain.events.GameEventPublisher;
import com.alexu.cse223.labyrinth.domain.rules.DepthsConfig;
import com.alexu.cse223.labyrinth.domain.rules.RuleSet;
import com.alexu.cse223.labyrinth.domain.rules.RuleSetRegistry;
import com.alexu.cse223.labyrinth.domain.strategy.GreedyChaseStrategy;
import com.alexu.cse223.labyrinth.domain.strategy.LevelProfile;
import com.alexu.cse223.labyrinth.domain.strategy.RandomWalkStrategy;
import com.alexu.cse223.labyrinth.domain.strategy.ShortestPathChaseStrategy;
import com.alexu.cse223.labyrinth.domain.strategy.StrategyRegistry;
import com.alexu.cse223.labyrinth.facade.HudProjector;
import com.alexu.cse223.labyrinth.repository.GameRegistry;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Wires pure Java domain components, observers, strategies, rule sets and the
 * GoF Singleton into Spring.
 */
@Configuration
public class AppConfig {

    private static final String DEPTHS_PREFIX = "labyrinth.depths.";

    /**
     * Exposes the hand-rolled GoF Singleton to Spring dependency injection.
     *
     * @return the single {@link GameRegistry} instance
     */
    @Bean
    public GameRegistry gameRegistry() {
        return GameRegistry.getInstance();
    }

    /**
     * Creates the {@link StrategyRegistry} with EASY, MEDIUM and HARD, plus any
     * extension {@link LevelRegistrar} beans discovered by Spring.
     *
     * @param sensingRadius   sensing threshold for MEDIUM difficulty
     * @param extraRegistrars extension registrars, empty when none are declared
     * @return populated {@link StrategyRegistry}
     */
    @Bean
    public StrategyRegistry strategyRegistry(
            @Value("${labyrinth.enemy.sensing-radius:5}") int sensingRadius,
            List<LevelRegistrar> extraRegistrars) {
        StrategyRegistry registry = new StrategyRegistry();
        registry.register(new LevelProfile(
            "EASY",
            "Easy — Wandering Shades",
            "2 guardians track you along the shortest path every turn",
            2,
            ShortestPathChaseStrategy::new));
        registry.register(new LevelProfile(
            "MEDIUM",
            "Medium — Bronze Hounds",
            "3 guardians patrol randomly, then hunt greedily within radius " + sensingRadius,
            3,
            () -> new GreedyChaseStrategy(sensingRadius)));
        registry.register(new LevelProfile(
            "HARD",
            "Hard — Anubis Praetorians",
            "4 relentless guardians track you along the BFS shortest path every turn",
            4,
            ShortestPathChaseStrategy::new));
        extraRegistrars.forEach(registrar -> registrar.register(registry));
        return registry;
    }

    /**
     * Binds the {@code labyrinth.depths.*} properties into the domain balance record.
     * A missing key falls back to {@link DepthsConfig#defaults()}.
     *
     * @param env Spring environment holding the application properties
     * @return balance numbers for the DEPTHS rule set
     * @throws IllegalStateException if a property value cannot be converted to a number
     */
    @Bean
    public DepthsConfig depthsConfig(Environment env) {
        DepthsConfig d = DepthsConfig.defaults();
        // Argument order must match the DepthsConfig record components exactly.
        return new DepthsConfig(
            intProperty(env, "soul-max", d.soulMax()),
            intProperty(env, "focus-cost", d.focusCost()),
            intProperty(env, "dash-cooldown", d.dashCooldown()),
            intProperty(env, "parry-cooldown", d.parryCooldown()),
            intProperty(env, "pickaxe-charges", d.pickaxeCharges()),
            intProperty(env, "cracked-walls", d.crackedWalls()),
            intProperty(env, "lamp.radius", d.lampRadius()),
            intProperty(env, "lamp.gutter-radius", d.gutterRadius()),
            intProperty(env, "lamp.gutter-turns", d.gutterTurns()),
            env.getProperty(DEPTHS_PREFIX + "ankh.p", Double.class, d.ankhP()),
            intProperty(env, "ankh.turns", d.ankhTurns()),
            intProperty(env, "respawn-delay", d.respawnDelay()),
            intProperty(env, "cavein.first-turn", d.caveInFirstTurn()),
            intProperty(env, "cavein.interval-min", d.caveInIntervalMin()),
            intProperty(env, "cavein.interval-max", d.caveInIntervalMax()),
            intProperty(env, "cavein.cells", d.caveInCells()),
            intProperty(env, "cavein.warning", d.caveInWarning()),
            intProperty(env, "rift.max", d.riftMax()),
            intProperty(env, "rift.range", d.riftRange()),
            intProperty(env, "rift.banish-min", d.riftBanishMin()));
    }

    /**
     * Creates the rule set registry holding CLASSIC and DEPTHS.
     *
     * @param depthsConfig  bound balance numbers used by DEPTHS
     * @param entityFactory factory used by DEPTHS mechanics to create entities
     * @return populated {@link RuleSetRegistry}
     */
    @Bean
    public RuleSetRegistry ruleSetRegistry(DepthsConfig depthsConfig, EntityFactory entityFactory) {
        RuleSetRegistry registry = new RuleSetRegistry();
        registry.register(RuleSet.classic());
        registry.register(registry.depths(depthsConfig, entityFactory));
        return registry;
    }

    /**
     * Creates the Factory Method creator for enemies and gems.
     *
     * @return concrete {@link EntityFactory}
     */
    @Bean
    public EntityFactory entityFactory() {
        return new CatacombEntityFactory();
    }

    /**
     * Creates the DEPTHS hazard placer used when a session is built.
     *
     * @return new {@link HazardPlacer}
     */
    @Bean
    public HazardPlacer hazardPlacer() {
        return new HazardPlacer();
    }

    /**
     * Creates the event-driven HUD observer.
     *
     * @return new {@link HudProjector}
     */
    @Bean
    public HudProjector hudProjector() {
        return new HudProjector();
    }

    /**
     * Creates the chronological audit log observer.
     *
     * @return new {@link EventLogObserver}
     */
    @Bean
    public EventLogObserver eventLogObserver() {
        return new EventLogObserver();
    }

    /**
     * Creates the domain event publisher and subscribes both observers.
     *
     * @param hudProjector     HUD observer
     * @param eventLogObserver audit log observer
     * @return wired {@link GameEventPublisher}
     */
    @Bean
    public GameEventPublisher gameEventPublisher(HudProjector hudProjector,
                                                 EventLogObserver eventLogObserver) {
        GameEventPublisher publisher = new GameEventPublisher();
        publisher.subscribe(hudProjector);
        publisher.subscribe(eventLogObserver);
        return publisher;
    }

    /**
     * Creates the core turn-based domain engine.
     *
     * @param publisher domain event publisher
     * @param factory   entity factory
     * @return wired {@link GameEngine}
     */
    @Bean
    public GameEngine gameEngine(GameEventPublisher publisher, EntityFactory factory) {
        return new GameEngine(publisher, factory);
    }

    private static int intProperty(Environment env, String key, int fallback) {
        return env.getProperty(DEPTHS_PREFIX + key, Integer.class, fallback);
    }
}
