package com.alexu.cse223.labyrinth.domain.engine;

/**
 * Abstraction over random number generation.
 * Never call {@code Math.random()} anywhere in the project; always inject this interface
 * so games created with the same seed replay deterministically in unit tests and production.
 */
public interface RandomSource {

    /**
     * Returns a pseudo-random integer in {@code [0, bound)}.
     *
     * @param bound exclusive upper bound (must be positive)
     * @return random integer from 0 inclusive to {@code bound} exclusive
     * @throws IllegalArgumentException if {@code bound <= 0}
     */
    int nextInt(int bound);

    /**
     * Returns a pseudo-random double uniformly distributed in {@code [0.0, 1.0)}.
     *
     * @return random value in {@code [0.0, 1.0)}
     */
    double nextDouble();
}