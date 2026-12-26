package io.github.ajaygodbole7.jnanoid;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Property tests in plain JUnit with fixed seeds: random valid
 * alphabets and sizes, and a seeded {@code SHA1PRNG} passed through the public API.
 * Each case is named by its seed, so a failure reproduces directly.
 */
class NanoIdPropertiesTest {

    private static final int CASES = 500;
    private static final int IDS_PER_CASE = 20;

    static Stream<Long> seeds() {
        return IntStream.range(0, CASES).mapToObj(i -> 0x1D5_0000L + i);
    }

    record Case(NanoId ids, Alphabet alphabet, int size, Random random) {}

    static Case newCase(long seed) throws GeneralSecurityException {
        var random = new Random(seed);
        Alphabet alphabet = Alphabet.of(AlphabetPropertiesTest.randomValidSymbols(random));
        // Half the cases short (1–64), half anywhere up to the 1024 maximum.
        int size = 1 + (random.nextBoolean() ? random.nextInt(64) : random.nextInt(1024));
        SecureRandom source = SecureRandom.getInstance("SHA1PRNG", "SUN");
        source.setSeed(seed); // before first use: deterministic
        return new Case(NanoId.of(alphabet, size, source), alphabet, size, random);
    }

    @ParameterizedTest(name = "seed {0}")
    @MethodSource("seeds")
    void idsHaveTheConfiguredLengthAndOnlyAlphabetSymbols(long seed) throws GeneralSecurityException {
        Case c = newCase(seed);
        for (int i = 0; i < IDS_PER_CASE; i++) {
            String id = c.ids().generate();
            assertThat(id).hasSize(c.size());
            assertThat(id.chars()).allMatch(ch -> c.alphabet().contains((char) ch.intValue()));
        }
    }

    @ParameterizedTest(name = "seed {0}")
    @MethodSource("seeds")
    void everyGeneratedIdIsValid(long seed) throws GeneralSecurityException {
        Case c = newCase(seed);
        for (int i = 0; i < IDS_PER_CASE; i++) {
            assertThat(c.ids().isValid(c.ids().get())).isTrue();
        }
    }

    @ParameterizedTest(name = "seed {0}")
    @MethodSource("seeds")
    void anyForeignCharacterOrWrongLengthIsInvalid(long seed) throws GeneralSecurityException {
        Case c = newCase(seed);
        String id = c.ids().generate();
        Random random = c.random();

        char foreign = foreignTo(c.alphabet(), random);
        int at = random.nextInt(id.length());
        String replaced = id.substring(0, at) + foreign + id.substring(at + 1);

        assertThat(c.ids().isValid(replaced)).as(replaced).isFalse();
        assertThat(c.ids().isValid(id + c.alphabet().symbols().charAt(0))).isFalse();
        assertThat(c.ids().isValid(id.substring(1))).isFalse();
    }

    @ParameterizedTest(name = "seed {0}")
    @MethodSource("seeds")
    void entropyIsSizeTimesLog2OfAlphabetSize(long seed) throws GeneralSecurityException {
        Case c = newCase(seed);

        assertThat(c.ids().entropyBits())
                .isEqualTo(c.size() * (Math.log(c.alphabet().size()) / Math.log(2)));
    }

    /** Any character not in {@code alphabet}: another printable one, a control character, or non-ASCII. */
    private static char foreignTo(Alphabet alphabet, Random random) {
        while (true) {
            char c = random.nextBoolean()
                    ? (char) ('!' + random.nextInt(94))
                    : AlphabetPropertiesTest.randomNonPrintable(random);
            if (!alphabet.contains(c)) {
                return c;
            }
        }
    }
}
