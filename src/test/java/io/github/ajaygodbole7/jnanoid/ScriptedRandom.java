package io.github.ajaygodbole7.jnanoid;

import java.io.Serial;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A {@code SecureRandom} whose bytes are scripted by the test, recording the length of
 * every {@code nextBytes} request. After {@code MAX_CALLS}
 * requests it fails the test, so a sampler that loops forever is caught as a
 * failure, not a timeout. Not thread-safe; single-threaded tests only.
 */
final class ScriptedRandom extends SecureRandom {

    @Serial
    private static final long serialVersionUID = 1L;

    static final int MAX_CALLS = 5_000;

    /** Fills the {@code call}-th request (0-based). */
    @FunctionalInterface
    interface Script {
        void fill(int call, byte[] bytes);
    }

    private final transient Script script;
    private final transient List<Integer> requests = new ArrayList<>();

    private ScriptedRandom(Script script) {
        this.script = script;
    }

    /** The bytes of the shared LCG stream (see {@code Lcg} and {@code docs/known-answers/oracle.py}). */
    static ScriptedRandom lcg(long seed) {
        var lcg = new Lcg(seed);
        return new ScriptedRandom((call, bytes) -> {
            for (int i = 0; i < bytes.length; i++) {
                bytes[i] = (byte) lcg.nextByte();
            }
        });
    }

    /** The given byte values (0–255) in order, then {@code 0xFF} forever. */
    static ScriptedRandom sequence(int... values) {
        int[] position = {0};
        return new ScriptedRandom((call, bytes) -> {
            for (int i = 0; i < bytes.length; i++) {
                int p = position[0]++;
                bytes[i] = (byte) (p < values.length ? values[p] : 0xFF);
            }
        });
    }

    /** Every byte is {@code value}. */
    static ScriptedRandom constant(int value) {
        return new ScriptedRandom((call, bytes) -> Arrays.fill(bytes, (byte) value));
    }

    /** Fully scripted per request. */
    static ScriptedRandom of(Script script) {
        return new ScriptedRandom(script);
    }

    /** Delegates to a real source, only counting requests. */
    static ScriptedRandom counting(SecureRandom delegate) {
        return new ScriptedRandom((call, bytes) -> delegate.nextBytes(bytes));
    }

    /** The length of every request so far, in order. */
    List<Integer> requests() {
        return List.copyOf(requests);
    }

    @Override
    public void nextBytes(byte[] bytes) {
        if (requests.size() >= MAX_CALLS) {
            throw new AssertionError("sampler made more than " + MAX_CALLS + " requests");
        }
        script.fill(requests.size(), bytes);
        requests.add(bytes.length);
    }

    @Override
    public String getAlgorithm() {
        return "Scripted";
    }

    /**
     * Knuth's MMIX LCG; each byte is the top 8 bits of the next state. Mirrors
     * {@code Lcg} in {@code docs/known-answers/oracle.py}.
     */
    static final class Lcg {
        private long state;

        Lcg(long seed) {
            this.state = seed;
        }

        int nextByte() {
            state = state * 6364136223846793005L + 1442695040888963407L;
            return (int) (state >>> 56);
        }
    }
}
