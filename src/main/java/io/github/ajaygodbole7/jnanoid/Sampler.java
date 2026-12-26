package io.github.ajaygodbole7.jnanoid;

import java.security.SecureRandom;

/**
 * Turns random bytes into a fixed number of alphabet symbols without bias.
 *
 * <p>The strategy is chosen once per generator and invoked polymorphically.
 * Implementations hold only immutable configuration: every random byte lives in a
 * call-local array and is never kept between calls.
 */
sealed interface Sampler permits PowerOfTwoSampler, RejectionSampler {

    /**
     * Returns the sampler for {@code alphabet}: a single masked fill when its size is a power
     * of two, cutoff-and-modulo rejection otherwise.
     */
    static Sampler of(Alphabet alphabet, int size) {
        return Integer.bitCount(alphabet.size()) == 1
                ? new PowerOfTwoSampler(alphabet, size)
                : new RejectionSampler(alphabet, size);
    }

    /**
     * Draws fresh bytes from {@code random} and returns a new array of ASCII symbol bytes,
     * one per ID character. The caller owns the returned array.
     *
     * @throws RandomSourceException if {@code random} keeps returning only unusable bytes
     */
    byte[] sample(SecureRandom random);
}
