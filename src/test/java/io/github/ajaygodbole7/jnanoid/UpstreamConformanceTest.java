package io.github.ajaygodbole7.jnanoid;

import static io.github.ajaygodbole7.jnanoid.AlphabetKnownAnswersTest.alphabetOfSize;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * The four properties of {@code docs/DESIGN.md} section 1, checked against what upstream nanoid 6.0.2
 * itself does. Expected values come from {@code docs/known-answers/upstream/upstream.mjs}, which runs
 * the pinned upstream packages; never edited to make code pass.
 */
class UpstreamConformanceTest {

    /** Properties 1 and 2: the same alphabet strings and the same default length. */
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/known-answers/upstream-alphabets.csv")
    void alphabetsAndDefaultLengthMatchUpstream(
            String constant, String symbolsHex, int defaultLength, Integer nanoidLength)
            throws ReflectiveOperationException {
        Alphabet alphabet = (Alphabet) Alphabet.class.getField(constant).get(null);

        assertThat(alphabet.symbols()).isEqualTo(ascii(symbolsHex));
        assertThat(NanoId.of(alphabet).size()).isEqualTo(defaultLength);
        assertThat(NanoId.of(alphabet).generate()).hasSize(defaultLength);
        if (nanoidLength != null) {
            assertThat(NanoId.randomNanoId()).hasSize(nanoidLength);
        }
    }

    /**
     * Property 3: the same per-byte rules as upstream {@code customRandom}. Each byte value fills the
     * first request; any later request gets zeros. One request means the byte was accepted, and the ID
     * gives the symbol index it maps to. More than one request means the byte was rejected (-1).
     */
    @ParameterizedTest(name = "n={0}")
    @CsvFileSource(resources = "/known-answers/upstream-sampling.csv")
    void eachByteIsAcceptedAndMappedAsUpstreamDoes(int n, String indexForByte) {
        int[] expected = Arrays.stream(indexForByte.split(" "))
                .mapToInt(Integer::parseInt)
                .toArray();
        assertThat(expected).hasSize(256);
        Alphabet alphabet = alphabetOfSize(n);

        int[] actual = new int[256];
        for (int b = 0; b < 256; b++) {
            byte first = (byte) b;
            var random = ScriptedRandom.of((call, bytes) -> Arrays.fill(bytes, call == 0 ? first : 0));
            String id = NanoId.of(alphabet, 1, random).generate();
            actual[b] = random.requests().size() == 1 ? alphabet.symbols().indexOf(id) : -1;
        }

        assertThat(actual).containsExactly(expected);
    }

    /** Property 4: java-nanoid accepts every ID that upstream generates with the same alphabet. */
    @ParameterizedTest(name = "{0} {1}")
    @CsvFileSource(resources = "/known-answers/upstream-ids.csv")
    void upstreamIdsAreValid(String constant, String idHex) throws ReflectiveOperationException {
        Alphabet alphabet = (Alphabet) Alphabet.class.getField(constant).get(null);

        assertThat(NanoId.of(alphabet).isValid(ascii(idHex))).isTrue();
    }

    private static String ascii(String hex) {
        return new String(HexFormat.of().parseHex(hex), StandardCharsets.US_ASCII);
    }
}
