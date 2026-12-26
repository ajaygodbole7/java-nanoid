package io.github.ajaygodbole7.jnanoid;

import static io.github.ajaygodbole7.jnanoid.AlphabetKnownAnswersTest.alphabetOfSize;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Exact bytes requested and exact IDs produced for scripted random input. Expected values come
 * from {@code docs/known-answers/oracle.py} or are
 * worked by hand in the comments; never edited to make code pass.
 */
class SamplerKnownAnswersTest {

    // --- independent oracle ---------------------------------------------------------

    @ParameterizedTest(name = "n={0}, size={1}, seed={2}")
    @CsvFileSource(resources = "/known-answers/sampler.csv")
    void generateMatchesTheReferenceSampler(int n, int size, long seed, String requests, String idHex) {
        var random = ScriptedRandom.lcg(seed);

        String id = NanoId.of(alphabetOfSize(n), size, random).generate();

        assertThat(id).isEqualTo(new String(HexFormat.of().parseHex(idHex), StandardCharsets.US_ASCII));
        assertThat(random.requests())
                .containsExactlyElementsOf(
                        Arrays.stream(requests.split(" ")).map(Integer::valueOf).toList());
    }

    // --- worked by hand ---------------------------------------------------------------

    @Test
    void rejectionRejectsTheCutoffAndAboveAndMapsByModulo() {
        // NUMBERS: cutoff 256 - 256 % 10 = 250. Request: ceil(3 * 256 / 250) = 4, + 4 / 16 + 2 = 6.
        // 255 and 250 rejected (250 is the cutoff itself); 249 -> 9, 0 -> 0, 10 -> 0; 123 unused.
        var random = ScriptedRandom.sequence(255, 250, 249, 0, 10, 123);

        assertThat(NanoId.of(Alphabet.NUMBERS, 3, random).generate()).isEqualTo("900");
        assertThat(random.requests()).containsExactly(6);
    }

    @Test
    void rejectionTopsUpOnlyWhatIsMissing() {
        // Size 2: ceil(512 / 250) = 3, + 0 + 2 = 5 bytes; only 7 is usable -> "7".
        // One missing: ceil(256 / 250) = 2, + 0 + 2 = 4 bytes; 251 rejected, 3 -> "3".
        var random = ScriptedRandom.sequence(255, 255, 255, 255, 7, 251, 3);

        assertThat(NanoId.of(Alphabet.NUMBERS, 2, random).generate()).isEqualTo("73");
        assertThat(random.requests()).containsExactly(5, 4);
    }

    @Test
    void rejectionBatchHasTheSixteenthMargin() {
        // Size 38 (NUMBERS.strongSize()): ceil(38 * 256 / 250) = 39, + 39 / 16 = 2, + 2 = 43.
        var random = ScriptedRandom.constant(0);

        assertThat(Alphabet.NUMBERS.strongSize()).isEqualTo(38);
        assertThat(NanoId.of(Alphabet.NUMBERS, 38, random).generate()).isEqualTo("0".repeat(38));
        assertThat(random.requests()).containsExactly(43);
    }

    @Test
    void powerOfTwoMasksEachByteIncludingNegativeOnes() {
        // HEXADECIMAL_LOWERCASE: mask 15. 0x00 -> 0, 0x1F -> 15, 0xA5 (a negative byte) -> 5, 0xFF -> 15.
        var random = ScriptedRandom.sequence(0x00, 0x1F, 0xA5, 0xFF);

        assertThat(NanoId.of(Alphabet.HEXADECIMAL_LOWERCASE, 4, random).generate())
                .isEqualTo("0f5f");
        assertThat(random.requests()).containsExactly(4);
    }

    @Test
    void urlAlphabetUsesUpstreamOrder() {
        // mask 63: 0x40 -> 0 -> '5', 0xFF -> 63 -> '9', 0x11 -> 17 -> '_'.
        var random = ScriptedRandom.sequence(0x40, 0xFF, 0x11);

        assertThat(NanoId.of(Alphabet.URL_ALPHABET, 3, random).generate()).isEqualTo("59_");
        assertThat(random.requests()).containsExactly(3);
    }

    // --- exact enumeration: the fairness proof ---------------------------

    static IntStream powersOfTwo() {
        return IntStream.rangeClosed(2, 94).filter(n -> Integer.bitCount(n) == 1);
    }

    static IntStream otherSizes() {
        return IntStream.rangeClosed(2, 94).filter(n -> Integer.bitCount(n) != 1);
    }

    @ParameterizedTest(name = "n={0}")
    @MethodSource("powersOfTwo")
    void everyByteOnceGivesEverySymbolEquallyOftenForPowersOfTwo(int n) {
        Alphabet alphabet = alphabetOfSize(n);
        var random = ScriptedRandom.sequence(IntStream.range(0, 256).toArray());

        String id = NanoId.of(alphabet, 256, random).generate();

        assertThat(random.requests()).containsExactly(256);
        assertThat(id).isEqualTo(expectedInOrder(alphabet, 256));
        assertEverySymbolOccurs(alphabet, id, 256 / n);
    }

    @ParameterizedTest(name = "n={0}")
    @MethodSource("otherSizes")
    void everyByteOnceGivesEverySymbolEquallyOftenAndRejectsExactly256ModN(int n) {
        Alphabet alphabet = alphabetOfSize(n);
        int rejected = 256 % n;
        int accepted = 256 - rejected;
        // Bytes 255..0 once each, high values FIRST, so the `rejected` values cutoff..255
        // arrive while the ID is still empty: any sampler that accepted one of them would
        // produce a different ID. The ID fills exactly on the last byte, 0.
        var random = ScriptedRandom.sequence(
                IntStream.range(0, 256).map(i -> 255 - i).toArray());

        String id = NanoId.of(alphabet, accepted, random).generate();

        // One round: the `rejected` top values were discarded, and bytes cutoff-1..0
        // were all used, in that order, each mapped by modulo.
        var expected = new StringBuilder(accepted);
        for (int b = accepted - 1; b >= 0; b--) {
            expected.append(alphabet.symbols().charAt(b % n));
        }
        assertThat(random.requests()).hasSize(1);
        assertThat(id).isEqualTo(expected.toString());
        assertEverySymbolOccurs(alphabet, id, accepted / n);
    }

    @Test
    void enumerationCoversEveryAlphabetSize() {
        assertThat(powersOfTwo().toArray()).containsExactly(2, 4, 8, 16, 32, 64);
        assertThat(otherSizes().count() + powersOfTwo().count()).isEqualTo(93);
    }

    // --- broken random sources ----------------------------------------------------

    @ParameterizedTest(name = "n={0}")
    @ValueSource(ints = {3, 10, 86, 94})
    void aSourceOfOnlyRejectedBytesGivesUpAfterExactly1000Rounds(int n) {
        var random = ScriptedRandom.constant(0xFF);
        NanoId ids = NanoId.of(alphabetOfSize(n), 21, random);

        // Type and message are RandomSourceExceptionTest's job; this checks the round count.
        assertThatThrownBy(ids::generate).isInstanceOf(RandomSourceException.class);
        assertThat(random.requests()).hasSize(1_000);
    }

    @Test
    void nineHundredNinetyNineEmptyRoundsAreTolerated() {
        var random = ScriptedRandom.of((call, bytes) -> Arrays.fill(bytes, (byte) (call < 999 ? 0xFF : 0)));

        assertThat(NanoId.of(Alphabet.NUMBERS, 1, random).generate()).isEqualTo("0");
        assertThat(random.requests()).hasSize(1_000);
    }

    @Test
    void onlyRoundsWithNoUsableByteCountTowardTheLimit() {
        // One usable byte per round: 1,024 productive rounds, more than the 1,000 limit.
        var random = ScriptedRandom.of((call, bytes) -> {
            Arrays.fill(bytes, (byte) 0xFF);
            bytes[0] = 7;
        });

        assertThat(NanoId.of(Alphabet.NUMBERS, 1024, random).generate()).isEqualTo("7".repeat(1024));
        assertThat(random.requests()).hasSize(1024);
    }

    @Test
    void emptyRoundsAreCountedPerCallNotPerGenerator() {
        // Each call sees 600 empty rounds, then usable bytes; 1,200 in total across two calls.
        var random = ScriptedRandom.of((call, bytes) -> Arrays.fill(bytes, (byte) (call % 601 < 600 ? 0xFF : 1)));
        NanoId ids = NanoId.of(Alphabet.NUMBERS, 1, random);

        assertThat(List.of(ids.generate(), ids.generate())).containsExactly("1", "1");
        assertThat(random.requests()).hasSize(1202);
    }

    private static String expectedInOrder(Alphabet alphabet, int count) {
        var sb = new StringBuilder(count);
        for (int b = 0; b < count; b++) {
            sb.append(alphabet.symbols().charAt(b % alphabet.size()));
        }
        return sb.toString();
    }

    private static void assertEverySymbolOccurs(Alphabet alphabet, String id, int times) {
        int[] counts = new int[128];
        id.chars().forEach(c -> counts[c]++);
        for (char c : alphabet.symbols().toCharArray()) {
            assertThat(counts[c]).as("count of '%s'", c).isEqualTo(times);
        }
    }
}
