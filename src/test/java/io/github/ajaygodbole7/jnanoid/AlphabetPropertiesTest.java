package io.github.ajaygodbole7.jnanoid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Property tests in plain JUnit: many generated cases from fixed
 * seeds. Each case is named by its seed, so a failure reproduces directly.
 */
class AlphabetPropertiesTest {

    private static final int CASES = 500;

    static Stream<Long> seeds() {
        return IntStream.range(0, CASES).mapToObj(i -> 0x5EED_0000L + i);
    }

    @ParameterizedTest(name = "seed {0}")
    @MethodSource("seeds")
    void anyDistinctPrintableSymbolsAreAcceptedAndRoundTrip(long seed) {
        var random = new Random(seed);
        String symbols = randomValidSymbols(random);

        Alphabet alphabet = Alphabet.of(symbols);

        assertThat(alphabet.symbols()).isEqualTo(symbols);
        assertThat(alphabet.size()).isEqualTo(symbols.length());
        assertThat(Alphabet.of(alphabet.symbols())).isEqualTo(alphabet);
        for (char c = 0; c < 200; c++) {
            assertThat(alphabet.contains(c)).isEqualTo(symbols.indexOf(c) >= 0);
        }
    }

    @ParameterizedTest(name = "seed {0}")
    @MethodSource("seeds")
    void anyDuplicateIsRejectedNamingBothIndexes(long seed) {
        var random = new Random(seed);
        String symbols = randomValidSymbols(random);
        int from = random.nextInt(symbols.length());
        int at = random.nextInt(symbols.length() + 1);
        String withDuplicate = symbols.substring(0, at) + symbols.charAt(from) + symbols.substring(at);
        // The inserted copy sits at `at`; the original shifts right by one if it was at or after `at`.
        int original = from < at ? from : from + 1;
        int earliest = Math.min(original, at);
        int latest = Math.max(original, at);

        if (withDuplicate.length() > 94) {
            return; // rejected for length first; covered elsewhere
        }
        assertThatThrownBy(() -> Alphabet.of(withDuplicate))
                .as(withDuplicate)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageEndingWith("at index " + latest + " duplicates index " + earliest);
    }

    @ParameterizedTest(name = "seed {0}")
    @MethodSource("seeds")
    void anyNonPrintableCharacterIsRejectedAtItsIndex(long seed) {
        var random = new Random(seed);
        String symbols = randomValidSymbols(random);
        if (symbols.length() == 94) {
            symbols = symbols.substring(1);
        }
        char bad = randomNonPrintable(random);
        int at = random.nextInt(symbols.length() + 1);
        String withBad = symbols.substring(0, at) + bad + symbols.substring(at);

        assertThatThrownBy(() -> Alphabet.of(withBad))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(String.format(
                        "alphabet symbol U+%04X at index %d is not printable ASCII ('!' to '~')", (int) bad, at));
    }

    @ParameterizedTest(name = "seed {0}")
    @MethodSource("seeds")
    void sizeForIsMonotonic(long seed) {
        var random = new Random(seed);
        Alphabet alphabet = Alphabet.of(randomValidSymbols(random));
        long ids = 1 + random.nextLong(1_000_000_000L);
        double p = Math.pow(10, -1 - random.nextInt(12));

        int size = alphabet.sizeFor(ids, p);

        assertThat(alphabet.sizeFor(ids, p / 10))
                .as("stricter probability never needs fewer symbols")
                .isGreaterThanOrEqualTo(size);
        assertThat(alphabet.sizeFor(ids + 1, p))
                .as("more IDs never need fewer symbols")
                .isGreaterThanOrEqualTo(size);
    }

    static String randomValidSymbols(Random random) {
        List<Character> printable = new ArrayList<>();
        for (char c = '!'; c <= '~'; c++) {
            printable.add(c);
        }
        Collections.shuffle(printable, random);
        int n = 2 + random.nextInt(93); // 2..94
        var sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            sb.append(printable.get(i));
        }
        return sb.toString();
    }

    static char randomNonPrintable(Random random) {
        return switch (random.nextInt(3)) {
            case 0 -> (char) random.nextInt(33); // control characters and space
            case 1 -> '\u007f';
            default -> (char) (128 + random.nextInt(Character.MAX_VALUE - 127)); // non-ASCII
        };
    }
}
