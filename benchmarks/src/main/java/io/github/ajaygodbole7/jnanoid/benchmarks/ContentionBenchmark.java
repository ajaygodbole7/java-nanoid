package io.github.ajaygodbole7.jnanoid.benchmarks;

import io.github.ajaygodbole7.jnanoid.Alphabet;
import io.github.ajaygodbole7.jnanoid.NanoId;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;

/**
 * The shared default source under platform-thread load. {@code run.sh} runs this at
 * 1 thread, the performance-core count, and all cores ({@code -t}), derived from the machine.
 *
 * <ul>
 *   <li>{@code sharedDefault}: {@code randomNanoId()}, one shared NativePRNG (the shipped design, A1).</li>
 *   <li>{@code drbgPerThread}: a <b>reference ceiling only</b>, one DRBG per thread and no shared lock. DRBG
 *       is excluded as a default because AWS documentation does not guarantee it unique after a SnapStart
 *       restore; it is here to show
 *       how much the shared lock costs, if anything.</li>
 * </ul>
 */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
public class ContentionBenchmark {

    @State(Scope.Thread)
    public static class PerThread {
        NanoId drbg;

        @Setup
        public void setUp() throws NoSuchAlgorithmException {
            drbg = NanoId.of(Alphabet.URL_ALPHABET, 21, SecureRandom.getInstance("DRBG"));
        }
    }

    @Benchmark
    public String sharedDefault() {
        return NanoId.randomNanoId();
    }

    @Benchmark
    public String drbgPerThread(PerThread state) {
        return state.drbg.generate();
    }
}
