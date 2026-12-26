package io.github.ajaygodbole7.jnanoid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Checks {@code Alphabet} sizing against answers computed independently with exact
 * arithmetic by {@code docs/known-answers/oracle.py}. The CSV files are generated, never
 * hand-edited to make code pass.
 */
class AlphabetKnownAnswersTest {

    @ParameterizedTest(name = "n={0} -> {1}")
    @CsvFileSource(resources = "/known-answers/strong-size.csv")
    void strongSizeIsTheShortestLengthWithAtLeast126Bits(int alphabetSize, int expected) {
        assertThat(alphabetOfSize(alphabetSize).strongSize()).isEqualTo(expected);
    }

    @ParameterizedTest(name = "n={0}, ids={1}, p={2} -> {3}")
    @CsvFileSource(resources = "/known-answers/size-for.csv")
    void sizeForMatchesTheExactUnionBound(int alphabetSize, long expectedIds, double p, String expected) {
        Alphabet alphabet = alphabetOfSize(alphabetSize);
        if (expected.equals("TOO_BIG")) {
            assertThatThrownBy(() -> alphabet.sizeFor(expectedIds, p))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage(expectedIds + " IDs with collision probability at most " + p
                            + " need more than 1024 symbols");
        } else {
            assertThat(alphabet.sizeFor(expectedIds, p)).isEqualTo(Integer.parseInt(expected));
        }
    }

    @Test
    void sizeForGoldenValuesFromTheDesign() {
        assertThat(Alphabet.ALPHANUMERIC.sizeFor(1_000_000L, 1e-6)).isEqualTo(10);
        assertThat(Alphabet.ALPHANUMERIC.sizeFor(1_000_000_000L, 1e-6)).isEqualTo(14);
    }

    @Test
    void oneIdNeverCollides() {
        assertThat(Alphabet.NUMBERS.sizeFor(1, 1e-300)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, Long.MIN_VALUE})
    void sizeForRejectsFewerThanOneId(long expectedIds) {
        assertThatThrownBy(() -> Alphabet.NUMBERS.sizeFor(expectedIds, 0.5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("expectedIds must be at least 1, but was " + expectedIds);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, -0.0, 1.0, -1e-9, 1.5, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void sizeForRejectsProbabilitiesOutsideZeroToOne(double p) {
        assertThatThrownBy(() -> Alphabet.NUMBERS.sizeFor(10, p))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("maxCollisionProbability must be greater than 0 and less than 1, but was " + p);
    }

    @Test
    void sizeForAcceptsTheExtremesOfTheOpenInterval() {
        assertThat(Alphabet.NUMBERS.sizeFor(2, Math.nextDown(1.0))).isEqualTo(1);
        assertThat(Alphabet.NUMBERS.sizeFor(1, Double.MIN_VALUE)).isEqualTo(1);
    }

    /** A valid alphabet with {@code n} symbols: the first {@code n} printable ASCII characters. */
    static Alphabet alphabetOfSize(int n) {
        return Alphabet.of(AlphabetTest.allPrintable().substring(0, n));
    }
}
