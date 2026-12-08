package com.alexu.cse223.labyrinth.config;

import com.alexu.cse223.labyrinth.domain.strategy.StrategyRegistry;

/**
 * Extension hook allowing new difficulty levels to self-register as Spring beans
 * without editing any existing class.
 */
@FunctionalInterface
public interface LevelRegistrar {

    /**
     * Registers one or more {@code LevelProfile} definitions into the given registry.
     *
     * @param registry central open-closed strategy registry
     */
    void register(StrategyRegistry registry);
}
