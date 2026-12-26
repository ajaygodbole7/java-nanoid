package io.github.ajaygodbole7.jnanoid.benchmarks;

import io.github.ajaygodbole7.jnanoid.NanoId;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;

/**
 * {@code randomNanoId()} against the JDK's {@code UUID.randomUUID()} as a string: the
 * like-for-like random, unordered baseline. Both draw from a shared
 * NativePRNG-backed {@code SecureRandom} on Linux and macOS.
 */
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
public class IdVsUuidBenchmark {

    @Benchmark
    public String randomNanoId() {
        return NanoId.randomNanoId();
    }

    @Benchmark
    public String uuidV4() {
        return UUID.randomUUID().toString();
    }
}
