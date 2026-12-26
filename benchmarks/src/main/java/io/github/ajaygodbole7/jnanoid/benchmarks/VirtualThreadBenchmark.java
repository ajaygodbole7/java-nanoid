package io.github.ajaygodbole7.jnanoid.benchmarks;

import io.github.ajaygodbole7.jnanoid.NanoId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.infra.Blackhole;

/**
 * The default source under agent-style load: one operation is {@code TASKS} concurrent tasks each
 * generating {@code IDS_PER_TASK} IDs from the shared default (100,000 IDs per op).
 *
 * <ul>
 *   <li>{@code virtualThreads}: a new virtual thread per task (about 10,000 at once).</li>
 *   <li>{@code platformPool}: the same tasks on a fixed pool of one platform thread per core, the baseline
 *       that shows whether virtual threads add cost or contention.</li>
 * </ul>
 *
 * <p>IDs per second = ops/s × 100,000.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
public class VirtualThreadBenchmark {

    @Param({"10000"})
    public int tasks;

    @Param({"10"})
    public int idsPerTask;

    private ExecutorService pool;

    @Setup
    public void setUp() {
        pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
    }

    @TearDown
    public void tearDown() {
        pool.shutdownNow();
    }

    @Benchmark
    public void virtualThreads(Blackhole bh) throws InterruptedException, ExecutionException {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            runAll(executor, bh);
        }
    }

    @Benchmark
    public void platformPool(Blackhole bh) throws InterruptedException, ExecutionException {
        runAll(pool, bh);
    }

    private void runAll(ExecutorService executor, Blackhole bh) throws InterruptedException, ExecutionException {
        List<Future<?>> futures = new ArrayList<>(tasks);
        for (int t = 0; t < tasks; t++) {
            futures.add(executor.submit(() -> {
                for (int i = 0; i < idsPerTask; i++) {
                    bh.consume(NanoId.randomNanoId());
                }
            }));
        }
        for (Future<?> f : futures) {
            f.get();
        }
    }
}
