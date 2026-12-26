package io.github.ajaygodbole7.jnanoid;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Virtual-thread smoke test: 1,000,000 IDs from 10,000 concurrent
 * virtual-thread tasks sharing generators and the default source. No exceptions,
 * no duplicates, every ID valid.
 */
@Tag("heavy")
class ConcurrencyTest {

    private static final int TASKS = 10_000;
    private static final int IDS_PER_TASK = 100;

    @Test
    void millionIdsFromTenThousandVirtualThreadsAreDistinctAndValid() throws InterruptedException, ExecutionException {
        NanoId digits = NanoId.of(Alphabet.NUMBERS, Alphabet.NUMBERS.strongSize()); // rejection path, 38 chars
        NanoId url = NanoId.of(Alphabet.URL_ALPHABET); // mask path, shared
        Set<String> seen = ConcurrentHashMap.newKeySet(TASKS * IDS_PER_TASK);

        List<Future<?>> futures = new ArrayList<>(TASKS);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int t = 0; t < TASKS; t++) {
                int task = t;
                futures.add(executor.submit(() -> {
                    for (int i = 0; i < IDS_PER_TASK; i++) {
                        String id = switch (task % 3) {
                            case 0 -> NanoId.randomNanoId();
                            case 1 -> url.generate();
                            default -> digits.generate();
                        };
                        boolean valid = id.length() == 38 ? digits.isValid(id) : url.isValid(id);
                        if (!valid || !seen.add(id)) {
                            throw new AssertionError("invalid or duplicate ID: " + id);
                        }
                    }
                }));
            }
        }
        for (Future<?> f : futures) {
            f.get(); // rethrows any failure from a task
        }

        assertThat(seen).hasSize(TASKS * IDS_PER_TASK);
    }
}
