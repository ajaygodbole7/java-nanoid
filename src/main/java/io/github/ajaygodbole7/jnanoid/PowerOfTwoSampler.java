package io.github.ajaygodbole7.jnanoid;

import java.security.SecureRandom;

/**
 * Sampler for alphabets of 2, 4, 8, 16, 32, or 64 symbols: one {@code nextBytes} call,
 * then {@code byte & mask}. Every byte is used and every symbol is equally likely,
 * because 256 is a multiple of the alphabet size.
 */
final class PowerOfTwoSampler implements Sampler {

    private final Alphabet alphabet;
    private final int size;
    private final int mask;

    PowerOfTwoSampler(Alphabet alphabet, int size) {
        this.alphabet = alphabet;
        this.size = size;
        this.mask = alphabet.size() - 1;
    }

    @Override
    public byte[] sample(SecureRandom random) {
        byte[] id = new byte[size]; // call-local; overwritten with symbols below
        random.nextBytes(id);
        for (int i = 0; i < size; i++) {
            // mask ≤ 63 clears the sign bits, so this reads the byte as unsigned.
            id[i] = alphabet.symbol(id[i] & mask);
        }
        return id;
    }
}
