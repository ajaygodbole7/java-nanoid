package io.github.ajaygodbole7.jnanoid.benchmarks;

import io.github.ajaygodbole7.jnanoid.Alphabet;
import io.github.ajaygodbole7.jnanoid.NanoId;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;

/**
 * Cutoff-and-modulo against mask rejection on the 10-symbol alphabet.
 *
 * <ul>
 *   <li>{@code cutoffShipped}: the library as shipped ({@code NanoId.of(NUMBERS, size)}).</li>
 *   <li>{@code cutoffLocal}: a copy of the shipped loop, in this file, on the same source as
 *       {@code maskLocal}. Its score should match {@code cutoffShipped}; that checks the copy.</li>
 *   <li>{@code maskLocal}: upstream {@code customAlphabet}'s method ({@code b & 15}, reject 10–15).</li>
 * </ul>
 *
 * <p>Both local loops use the same batch rule over their own acceptance rate, so the
 * comparison measures the method, not the tuning: {@code expected + expected / 16 + 2}
 * bytes, where {@code expected} is the mean bytes needed for the missing symbols.
 * Candidate code under evaluation only; it is never shipped unless it wins.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
public class SamplerBenchmark {

    private static final int N = 10;
    private static final int CUTOFF = 256 - 256 % N; // 250
    private static final int MASK = 15; // next power of two above 10, minus 1

    @Param({"21", "38"})
    public int size;

    private NanoId shipped;
    private SecureRandom random;
    private byte[] symbols;

    @Setup
    public void setUp() throws NoSuchAlgorithmException {
        shipped = NanoId.of(Alphabet.NUMBERS, size);
        random = SecureRandom.getInstance("NativePRNG"); // same algorithm as the shipped default
        symbols = Alphabet.NUMBERS.symbols().getBytes(StandardCharsets.US_ASCII);
    }

    @Benchmark
    public String cutoffShipped() {
        return shipped.generate();
    }

    @Benchmark
    public String cutoffLocal() {
        byte[] id = new byte[size];
        int filled = 0;
        while (filled < size) {
            byte[] batch = new byte[batch(Math.ceilDiv((size - filled) * 256, CUTOFF))];
            random.nextBytes(batch);
            for (int i = 0; i < batch.length && filled < size; i++) {
                int b = batch[i] & 0xFF;
                if (b < CUTOFF) {
                    id[filled++] = symbols[b % N];
                }
            }
        }
        return new String(id, StandardCharsets.ISO_8859_1);
    }

    @Benchmark
    public String maskLocal() {
        byte[] id = new byte[size];
        int filled = 0;
        while (filled < size) {
            byte[] batch = new byte[batch(Math.ceilDiv((size - filled) * (MASK + 1), N))];
            random.nextBytes(batch);
            for (int i = 0; i < batch.length && filled < size; i++) {
                int b = batch[i] & MASK;
                if (b < N) {
                    id[filled++] = symbols[b];
                }
            }
        }
        return new String(id, StandardCharsets.ISO_8859_1);
    }

    private static int batch(int expected) {
        return expected + expected / 16 + 2;
    }
}
