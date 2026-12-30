package io.github.ajaygodbole7.jnanoid;

import java.security.SecureRandom;

/**
 * Sampler for alphabet sizes that are not a power of two: cutoff and modulo.
 *
 * <p>A byte {@code b} (read unsigned) is accepted only when {@code b < cutoff}, where
 * {@code cutoff = 256 − 256 % n} is the largest multiple of {@code n} not above 256. Accepted
 * bytes map to {@code b % n}, so each symbol is hit by exactly {@code cutoff / n} byte values.
 * About {@code 256 % n / 256} of bytes are rejected: 2% for 10 symbols, 33% at worst (86).
 */
final class RejectionSampler implements Sampler {

    /**
     * Rounds with no usable byte, within one {@code sample} call, before the source is
     * declared broken.
     */
    static final int MAX_EMPTY_ROUNDS = 1_000;

    private final Alphabet alphabet;
    private final int size;
    private final int cutoff;
    private final int firstBatch;

    RejectionSampler(Alphabet alphabet, int size) {
        int n = alphabet.size();
        this.alphabet = alphabet;
        this.size = size;
        this.cutoff = 256 - 256 % n;
        this.firstBatch = batchFor(size);
    }

    @Override
    public byte[] sample(SecureRandom random) {
        int n = alphabet.size();
        byte[] id = new byte[size];
        int filled = 0;
        int emptyRounds = 0;
        int request = firstBatch;
        while (true) {
            byte[] batch = new byte[request]; // call-local, discarded after this round
            random.nextBytes(batch);
            int before = filled;
            for (int i = 0; i < batch.length && filled < size; i++) {
                int b = batch[i] & 0xFF; // Java bytes are signed
                if (b < cutoff) {
                    id[filled++] = alphabet.symbol(b % n);
                }
            }
            if (filled == size) {
                return id;
            }
            if (filled == before && ++emptyRounds == MAX_EMPTY_ROUNDS) {
                throw new RandomSourceException(describe(random), MAX_EMPTY_ROUNDS);
            }
            request = batchFor(size - filled); // top up only what is missing
        }
    }

    /**
     * Bytes to request for {@code missing} symbols: the expected need plus a small margin,
     * so one round usually suffices. At length 21, a second round is needed in at most about 17% of
     * calls (an alphabet of 87 symbols); for 10 symbols, about 1 call in 4,000.
     */
    private int batchFor(int missing) {
        int expected = Math.ceilDiv(missing * 256, cutoff);
        return expected + expected / 16 + 2;
    }

    private static String describe(SecureRandom random) {
        return random.getAlgorithm() + ", " + random.getClass().getName();
    }
}
