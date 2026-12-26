package io.github.ajaygodbole7.jnanoid;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Chi-square uniformity checks: 50,000 IDs of 20 symbols = 1,000,000
 * symbols per run, from a seeded {@code SHA1PRNG} through the public API, over 5 fixed seeds.
 *
 * <p>Every statistic is tested on its own at p = 0.001; no correction for the number of
 * statistics, which would loosen the bar. Critical values come from
 * {@code docs/known-answers/oracle.py} (which reproduces the plan's 27.877 and 103.442) and
 * are never raised to make code pass.
 *
 * <ul>
 *   <li>pooled: all symbols together (n − 1 df)</li>
 *   <li>per position: each of the 20 positions on its own (n − 1 df)</li>
 *   <li>serial: non-overlapping pairs (positions 0–1, 2–3, …) over n² cells (n² − 1 df)</li>
 * </ul>
 */
@Tag("heavy")
class UniformityTest {

    private static final int IDS = 50_000;
    private static final int SIZE = 20;

    static Stream<Arguments> runs() {
        return Stream.of(
                        // alphabet, critical (n-1 df), critical pairs (n^2-1 df)
                        Arguments.of(Alphabet.NUMBERS, 27.877, 148.23),
                        Arguments.of(Alphabet.URL_ALPHABET, 103.442, 4380.37))
                .flatMap(a -> LongStream.of(1, 2, 3, 4, 5)
                        .mapToObj(seed -> Arguments.of(a.get()[0], a.get()[1], a.get()[2], seed)));
    }

    @ParameterizedTest(name = "{0} seed {3}")
    @MethodSource("runs")
    void symbolsArePooledPerPositionAndPairwiseUniform(
            Alphabet alphabet, double critical, double criticalPairs, long seed) throws GeneralSecurityException {
        int n = alphabet.size();
        int[] index = new int[128];
        for (int i = 0; i < n; i++) {
            index[alphabet.symbols().charAt(i)] = i;
        }
        SecureRandom source = SecureRandom.getInstance("SHA1PRNG", "SUN");
        source.setSeed(seed);
        NanoId ids = NanoId.of(alphabet, SIZE, source);

        long[] pooled = new long[n];
        long[][] perPosition = new long[SIZE][n];
        long[] pairs = new long[n * n];
        for (int i = 0; i < IDS; i++) {
            String id = ids.generate();
            for (int p = 0; p < SIZE; p++) {
                int s = index[id.charAt(p)];
                pooled[s]++;
                perPosition[p][s]++;
                if (p % 2 == 1) {
                    pairs[index[id.charAt(p - 1)] * n + s]++;
                }
            }
        }

        double pooledStat = chiSquare(pooled);
        double worstPosition = 0;
        for (long[] counts : perPosition) {
            double stat = chiSquare(counts);
            worstPosition = Math.max(worstPosition, stat);
            assertThat(stat).as("per-position chi-square").isLessThan(critical);
        }
        double pairStat = chiSquare(pairs);
        System.out.printf(
                Locale.ROOT,
                "chi-square n=%d seed=%d: pooled %.3f, worst position %.3f (< %.3f), pairs %.3f (< %.3f)%n",
                n,
                seed,
                pooledStat,
                worstPosition,
                critical,
                pairStat,
                criticalPairs);

        assertThat(LongStream.of(pooled).sum()).isEqualTo(1_000_000);
        assertThat(LongStream.of(pairs).sum()).isEqualTo(500_000);
        assertThat(pooledStat).as("pooled chi-square").isLessThan(critical);
        assertThat(pairStat).as("serial chi-square").isLessThan(criticalPairs);
    }

    /** Pearson's statistic against equal expected counts. */
    static double chiSquare(long[] counts) {
        long total = 0;
        for (long c : counts) {
            total += c;
        }
        double expected = (double) total / counts.length;
        double stat = 0;
        for (long c : counts) {
            double d = c - expected;
            stat += d * d / expected;
        }
        return stat;
    }
}
