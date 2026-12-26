package io.github.ajaygodbole7.jnanoid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Example-based tests for {@code Alphabet}: validation, constants, and value semantics. */
class AlphabetTest {

    // Golden strings: copied from nanoid 6.0.2 (url-alphabet/index.js) and
    // nanoid-dictionary 5.0.0 (dist/dictionary.esm.js). Never edit to match code.
    private static final Map<String, String> UPSTREAM = Map.of(
            "URL_ALPHABET", "57X6y3wQZNzYjJB2L_10pxbackgroundhimselfUTF-8DEMOGRAPHICSVqvt4KW9",
            "UPPERCASE", "ABCDEFGHIJKLMNOPQRSTUVWXYZ",
            "LOWERCASE", "abcdefghijklmnopqrstuvwxyz",
            "NUMBERS", "0123456789",
            "ALPHANUMERIC", "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ",
            "HEXADECIMAL_LOWERCASE", "0123456789abcdef",
            "HEXADECIMAL_UPPERCASE", "0123456789ABCDEF",
            "NO_LOOKALIKES", "346789ABCDEFGHJKLMNPQRTUVWXYabcdefghijkmnpqrtwxyz",
            "NO_LOOKALIKES_SAFE", "6789BCDFGHJKLMNPQRTWbcdfghjkmnpqrtwz",
            "COOKIE_SAFE", "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&'*+-.^_`|~");

    // 126-bit lengths (also covered for every size by strong-size.csv).
    private static final Map<String, Integer> STRONG_SIZES = Map.of(
            "URL_ALPHABET", 21,
            "UPPERCASE", 27,
            "LOWERCASE", 27,
            "NUMBERS", 38,
            "ALPHANUMERIC", 22,
            "HEXADECIMAL_LOWERCASE", 32,
            "HEXADECIMAL_UPPERCASE", 32,
            "NO_LOOKALIKES", 23,
            "NO_LOOKALIKES_SAFE", 25,
            "COOKIE_SAFE", 21);

    static Stream<Arguments> constants() {
        return Stream.of(
                Arguments.of("URL_ALPHABET", Alphabet.URL_ALPHABET),
                Arguments.of("UPPERCASE", Alphabet.UPPERCASE),
                Arguments.of("LOWERCASE", Alphabet.LOWERCASE),
                Arguments.of("NUMBERS", Alphabet.NUMBERS),
                Arguments.of("ALPHANUMERIC", Alphabet.ALPHANUMERIC),
                Arguments.of("HEXADECIMAL_LOWERCASE", Alphabet.HEXADECIMAL_LOWERCASE),
                Arguments.of("HEXADECIMAL_UPPERCASE", Alphabet.HEXADECIMAL_UPPERCASE),
                Arguments.of("NO_LOOKALIKES", Alphabet.NO_LOOKALIKES),
                Arguments.of("NO_LOOKALIKES_SAFE", Alphabet.NO_LOOKALIKES_SAFE),
                Arguments.of("COOKIE_SAFE", Alphabet.COOKIE_SAFE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("constants")
    void constantMatchesUpstreamExactly(String name, Alphabet alphabet) {
        assertThat(alphabet.symbols()).isEqualTo(UPSTREAM.get(name));
        assertThat(alphabet.size()).isEqualTo(UPSTREAM.get(name).length());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("constants")
    void constantHasTheDocumentedStrongSize(String name, Alphabet alphabet) {
        assertThat(alphabet.strongSize()).isEqualTo(STRONG_SIZES.get(name));
    }

    @Test
    void allTenUpstreamAlphabetsAreCovered() {
        assertThat(constants().count()).isEqualTo(10);
        assertThat(UPSTREAM).hasSize(10);
    }

    // --- validation -------------------------------------------------

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> Alphabet.of(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet must not be null");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a"})
    void rejectsFewerThanTwoSymbols(String symbols) {
        assertThatThrownBy(() -> Alphabet.of(symbols))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet must have 2 to 94 symbols, but has " + symbols.length());
    }

    @Test
    void rejectsMoreThanNinetyFourSymbols() {
        String tooLong = allPrintable() + "!";
        assertThatThrownBy(() -> Alphabet.of(tooLong))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet must have 2 to 94 symbols, but has 95");
    }

    @Test
    void acceptsTheSmallestAndLargestSizes() {
        assertThat(Alphabet.of("ab").size()).isEqualTo(2);
        assertThat(Alphabet.of(allPrintable()).size()).isEqualTo(94);
    }

    @Test
    void acceptsBothEndsOfThePrintableRange() {
        Alphabet a = Alphabet.of("!~");
        assertThat(a.contains('!')).isTrue();
        assertThat(a.contains('~')).isTrue();
    }

    static Stream<Arguments> nonPrintable() {
        return Stream.of(
                Arguments.of("a b", 1, "U+0020"), // space, just below '!'
                Arguments.of("ab\u007f", 2, "U+007F"), // DEL, just above '~'
                Arguments.of("\nab", 0, "U+000A"), // newline: log injection
                Arguments.of("ab\u0000", 2, "U+0000"), // NUL
                Arguments.of("ab\u00e9", 2, "U+00E9"), // é
                Arguments.of("ab\uffff", 2, "U+FFFF"));
    }

    @ParameterizedTest
    @MethodSource("nonPrintable")
    void rejectsCharactersOutsidePrintableAsciiNamingCodeAndIndex(String symbols, int index, String code) {
        assertThatThrownBy(() -> Alphabet.of(symbols))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet symbol " + code + " at index " + index + " is not printable ASCII ('!' to '~')");
    }

    @Test
    void rejectsDuplicatesNamingBothIndexes() {
        assertThatThrownBy(() -> Alphabet.of("abcb"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet symbol 'b' (U+0062) at index 3 duplicates index 1");
    }

    @Test
    void describesDuplicatesAtBothEndsOfThePrintableRange() {
        assertThatThrownBy(() -> Alphabet.of("!a!"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet symbol '!' (U+0021) at index 2 duplicates index 0");
        assertThatThrownBy(() -> Alphabet.of("~a~"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet symbol '~' (U+007E) at index 2 duplicates index 0");
    }

    // --- contains ---------------------------------------------------------

    @Test
    void containsOnlyItsOwnSymbolsAndNeverThrows() {
        Alphabet hex = Alphabet.HEXADECIMAL_LOWERCASE;
        for (char c = 0; c < Character.MAX_VALUE; c++) {
            int code = c;
            assertThat(hex.contains(c))
                    .as(() -> "char U+" + Integer.toHexString(code))
                    .isEqualTo("0123456789abcdef".indexOf(c) >= 0);
        }
        assertThat(hex.contains(Character.MAX_VALUE)).isFalse();
        assertThat(Alphabet.of(allPrintable()).contains('\u007f')).isFalse();
    }

    // --- bytes and bits ----------------------------------------------------------

    @Test
    void symbolReturnsEachSymbolByIndex() {
        Alphabet alphabet = Alphabet.of("a!~");
        assertThat(alphabet.symbol(0)).isEqualTo((byte) 'a');
        assertThat(alphabet.symbol(1)).isEqualTo((byte) '!');
        assertThat(alphabet.symbol(2)).isEqualTo((byte) '~');
    }

    @Test
    void bitsPerSymbolIsExactForEveryPowerOfTwo() {
        // Guards the "21 URL-safe characters = exactly 126.0 bits" promise on every CI JDK.
        for (int bits = 1; bits <= 6; bits++) {
            String symbols = allPrintable().substring(0, 1 << bits);
            assertThat(Alphabet.of(symbols).bitsPerSymbol()).as(symbols).isEqualTo((double) bits);
        }
        assertThat(21 * Alphabet.URL_ALPHABET.bitsPerSymbol()).isEqualTo(126.0);
    }

    @Test
    void bitsPerSymbolIsLog2Otherwise() {
        assertThat(Alphabet.NUMBERS.bitsPerSymbol()).isEqualTo(Math.log(10) / Math.log(2));
        assertThat(Alphabet.ALPHANUMERIC.bitsPerSymbol()).isEqualTo(Math.log(62) / Math.log(2));
    }

    // --- value semantics ----------------------------------------

    @Test
    void equalWhenSameSymbolsInSameOrder() {
        Alphabet copy = Alphabet.of(Alphabet.URL_ALPHABET.symbols());
        assertThat(copy).isEqualTo(Alphabet.URL_ALPHABET);
        assertThat(copy.hashCode()).isEqualTo(Alphabet.URL_ALPHABET.hashCode());
    }

    @Test
    void notEqualWhenOrderOrSymbolsDiffer() {
        // Direct equals calls: AssertJ's isNotEqualTo(null) never invokes equals.
        assertThat(Alphabet.of("ab").equals(Alphabet.of("ba"))).isFalse();
        assertThat(Alphabet.of("ab").equals(Alphabet.of("abc"))).isFalse();
        assertThat(Alphabet.of("ab").hashCode()).isNotEqualTo(Alphabet.of("ba").hashCode());
        Object sameText = "ab";
        assertThat(Alphabet.of("ab").equals(sameText)).isFalse();
        assertThat(Alphabet.of("ab").equals(null)).isFalse();
    }

    @Test
    void hashCodeIsTheSymbolsHashCode() {
        assertThat(Alphabet.NUMBERS.hashCode()).isEqualTo("0123456789".hashCode());
    }

    @Test
    void symbolsRoundTrip() {
        assertThat(Alphabet.NUMBERS.symbols()).isSameAs(Alphabet.NUMBERS.symbols());
        assertThat(Alphabet.NUMBERS.symbols()).isEqualTo("0123456789");
    }

    @Test
    void toStringShowsSizeAndSymbols() {
        assertThat(Alphabet.HEXADECIMAL_LOWERCASE).hasToString("Alphabet[size=16, symbols=0123456789abcdef]");
    }

    static String allPrintable() {
        var sb = new StringBuilder();
        for (char c = '!'; c <= '~'; c++) {
            sb.append(c);
        }
        return sb.toString();
    }
}
