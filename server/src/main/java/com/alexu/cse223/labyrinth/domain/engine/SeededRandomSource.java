package com.alexu.cse223.labyrinth.domain.engine;

import java.util.Random;

/**
 * Production {@link RandomSource} backed by a seeded {@link java.util.Random}.
 * Two instances created with the same seed produce the same sequence of values for the same
 * sequence of calls, which is what lets a game created with a given seed replay identically.
 * Not thread-safe by design: each game session owns its own instance.
 */
public class SeededRandomSource implements RandomSource {
    private final Random random;

    /**
     * Creates a deterministic random generator initialized with the given seed.
     *
     * @param seed 64-bit seed value
     */
    public SeededRandomSource(long seed) {
        this.random = new Random(seed);
    }

    /**
     * {@inheritDoc}
     *
     * @param bound exclusive upper bound (must be positive)
     * @return random integer from 0 inclusive to {@code bound} exclusive
     * @throws IllegalArgumentException if {@code bound <= 0}
     */
    @Override
    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("Bound must be positive, got " + bound);
        }
        return random.nextInt(bound);
    }

    /**
     * {@inheritDoc}
     *
     * @return random value in {@code [0.0, 1.0)}
     */
    @Override
    public double nextDouble() {
        return random.nextDouble();
    }
}