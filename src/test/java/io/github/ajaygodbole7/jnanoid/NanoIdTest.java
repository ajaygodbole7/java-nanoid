package io.github.ajaygodbole7.jnanoid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.Serializable;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Example-based tests for {@code NanoId}: factories, validation, {@code isValid}, accessors,
 * the default random source, and structural rules.
 */
class NanoIdTest {

    private static final String URL_SYMBOLS = "57X6y3wQZNzYjJB2L_10pxbackgroundhimselfUTF-8DEMOGRAPHICSVqvt4KW9";

    // --- randomNanoId ----------------------------------------------------

    @Test
    void randomNanoIdIs21UrlAlphabetCharacters() {
        for (int i = 0; i < 1_000; i++) {
            String id = NanoId.randomNanoId();
            assertThat(id).hasSize(21);
            assertThat(id.chars()).allMatch(c -> URL_SYMBOLS.indexOf(c) >= 0);
        }
    }

    @Test
    void randomNanoIdDiffersEachCall() {
        assertThat(Stream.generate(NanoId::randomNanoId).limit(1_000)).doesNotHaveDuplicates();
    }

    // --- factories -----------------------------------------------------

    static Stream<Alphabet> constants() {
        return AlphabetTest.constants().map(arguments -> (Alphabet) arguments.get()[1]);
    }

    @ParameterizedTest
    @MethodSource("constants")
    void ofAlphabetUses21CharactersLikeJavaScriptAndGeneratesValidIds(Alphabet alphabet) {
        NanoId ids = NanoId.of(alphabet);

        assertThat(ids.size()).isEqualTo(21);
        assertThat(ids.alphabet()).isSameAs(alphabet);
        for (int i = 0; i < 100; i++) {
            String id = ids.generate();
            assertThat(id).hasSize(ids.size());
            assertThat(id.chars()).allMatch(c -> alphabet.contains((char) c.intValue()));
        }
    }

    @ParameterizedTest
    @MethodSource("constants")
    void strongSizeGivesAtLeast126BitsAndOneFewerDoesNot(Alphabet alphabet) {
        int strong = alphabet.strongSize();

        assertThat(NanoId.of(alphabet, strong).entropyBits()).isGreaterThanOrEqualTo(126.0);
        assertThat(NanoId.of(alphabet, strong - 1).entropyBits()).isLessThan(126.0);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 10, 21, 1024})
    void randomNanoIdWithSizeGivesThatManyUrlAlphabetCharacters(int size) {
        for (int i = 0; i < 100; i++) {
            String id = NanoId.randomNanoId(size);
            assertThat(id).hasSize(size);
            assertThat(id.chars()).allMatch(c -> Alphabet.URL_ALPHABET.contains((char) c.intValue()));
        }
    }

    @Test
    void randomNanoIdWithSizeDiffersEachCall() {
        assertThat(Stream.generate(() -> NanoId.randomNanoId(21)).limit(1_000)).doesNotHaveDuplicates();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 21, 1023, 1024})
    void acceptsEverySizeFromOneTo1024(int size) {
        assertThat(NanoId.of(Alphabet.NUMBERS, size).generate()).hasSize(size);
        assertThat(NanoId.of(Alphabet.URL_ALPHABET, size, new SecureRandom()).generate())
                .hasSize(size);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 1025, Integer.MIN_VALUE, Integer.MAX_VALUE})
    void rejectsSizesOutsideOneTo1024(int size) {
        String message = "size must be from 1 to 1024, but was " + size;
        assertThatThrownBy(() -> NanoId.of(Alphabet.NUMBERS, size))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessage(message);
        assertThatThrownBy(() -> NanoId.of(Alphabet.NUMBERS, size, new SecureRandom()))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessage(message);
        assertThatThrownBy(() -> NanoId.randomNanoId(size))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessage(message);
    }

    // --- null table, nulls checked before anything else ---------------------------

    @Test
    void ofNullAlphabet() {
        assertThatThrownBy(() -> NanoId.of(null))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet must not be null");
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 0, 2_000})
    void ofNullAlphabetAndSizeReportsTheNullFirst(int size) {
        assertThatThrownBy(() -> NanoId.of(null, size))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet must not be null");
        assertThatThrownBy(() -> NanoId.of(null, size, new SecureRandom()))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet must not be null");
        assertThatThrownBy(() -> NanoId.of(null, size, null))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessage("alphabet must not be null");
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 0, 2_000})
    void ofNullRandomReportsTheNullBeforeTheSize(int size) {
        assertThatThrownBy(() -> NanoId.of(Alphabet.NUMBERS, size, null))
                .isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessage("random must not be null");
    }

    // --- generate, get, and the supplied source ------------------------------

    @Test
    void suppliedSecureRandomIsActuallyUsed() {
        var counting = ScriptedRandom.counting(new SecureRandom());
        NanoId ids = NanoId.of(Alphabet.URL_ALPHABET, 21, counting);

        ids.generate();
        ids.get();

        assertThat(counting.requests()).containsExactly(21, 21);
    }

    @Test
    void getDelegatesToGenerate() {
        NanoId ids = NanoId.of(Alphabet.HEXADECIMAL_LOWERCASE, 4, ScriptedRandom.sequence(0x00, 0x1F, 0xA5, 0xFF));

        assertThat(ids.get()).isEqualTo("0f5f");
    }

    @Test
    void worksAsASupplier() {
        Supplier<String> ids = NanoId.of(Alphabet.NUMBERS, 6);

        assertThat(Stream.generate(ids).limit(5)).hasSize(5).allMatch(id -> id.matches("[0-9]{6}"));
    }

    // --- isValid --------------------------------------------------------------------

    @Test
    void isValidAcceptsGeneratedIds() {
        NanoId ids = NanoId.of(Alphabet.NO_LOOKALIKES);
        for (int i = 0; i < 1_000; i++) {
            assertThat(ids.isValid(ids.generate())).isTrue();
        }
    }

    @Test
    void isValidChecksLengthExactly() {
        NanoId ids = NanoId.of(Alphabet.NUMBERS, 4);

        assertThat(ids.isValid("1234")).isTrue();
        assertThat(ids.isValid("123")).isFalse();
        assertThat(ids.isValid("12345")).isFalse();
        assertThat(ids.isValid("")).isFalse();
    }

    @Test
    void isValidChecksEveryPosition() {
        NanoId ids = NanoId.of(Alphabet.NUMBERS, 4);

        assertThat(ids.isValid("a234")).isFalse();
        assertThat(ids.isValid("12a4")).isFalse();
        assertThat(ids.isValid("123a")).isFalse();
    }

    @Test
    void isValidNeverThrowsOnNullOrNonAsciiCharacters() {
        NanoId ids = NanoId.of(Alphabet.URL_ALPHABET, 3);

        assertThat(ids.isValid(null)).isFalse();
        assertThat(ids.isValid("éab")).isFalse();
        assertThat(ids.isValid("ab\uFFFF")).isFalse();
        assertThat(ids.isValid("a\u0000b")).isFalse();
        assertThat(ids.isValid("a b")).isFalse();
        assertThat(ids.isValid("a\u007Fb")).isFalse();
    }

    @Test
    void isValidRejectsSymbolsOfOtherAlphabets() {
        assertThat(NanoId.of(Alphabet.HEXADECIMAL_LOWERCASE, 2).isValid("AF")).isFalse();
        assertThat(NanoId.of(Alphabet.HEXADECIMAL_UPPERCASE, 2).isValid("AF")).isTrue();
    }

    // --- entropyBits, accessors, toString -----------------------------------

    @Test
    void entropyBitsIsSizeTimesBitsPerSymbol() {
        assertThat(NanoId.of(Alphabet.URL_ALPHABET).entropyBits()).isEqualTo(126.0);
        assertThat(NanoId.of(Alphabet.HEXADECIMAL_LOWERCASE, 1).entropyBits()).isEqualTo(4.0);
        assertThat(NanoId.of(Alphabet.HEXADECIMAL_LOWERCASE, 3).entropyBits()).isEqualTo(12.0);
        assertThat(NanoId.of(Alphabet.NUMBERS, 38).entropyBits()).isEqualTo(38 * (Math.log(10) / Math.log(2)));
    }

    @Test
    void accessorsReturnTheConfiguration() {
        NanoId ids = NanoId.of(Alphabet.ALPHANUMERIC, 8);

        assertThat(ids.alphabet()).isSameAs(Alphabet.ALPHANUMERIC);
        assertThat(ids.size()).isEqualTo(8);
    }

    @Test
    void toStringShowsSizeAndAlphabetOnly() {
        assertThat(NanoId.of(Alphabet.HEXADECIMAL_LOWERCASE, 4, ScriptedRandom.constant(0)))
                .hasToString("NanoId[size=4, alphabet=0123456789abcdef]");
    }

    @Test
    void equalityIsIdentity() throws NoSuchMethodException {
        assertThat(NanoId.class.getMethod("equals", Object.class).getDeclaringClass())
                .isEqualTo(Object.class);
        assertThat(NanoId.class.getMethod("hashCode").getDeclaringClass()).isEqualTo(Object.class);
        assertThat(NanoId.of(Alphabet.URL_ALPHABET, 21)).isNotEqualTo(NanoId.of(Alphabet.URL_ALPHABET, 21));
    }

    @Test
    void neitherPublicValueTypeIsSerializable() {
        assertThat(Serializable.class.isAssignableFrom(NanoId.class)).isFalse();
        assertThat(Serializable.class.isAssignableFrom(Alphabet.class)).isFalse();
    }

    // --- structure ----------------------------------------------------------

    @Test
    void powerOfTwoAlphabetsUseTheMaskSamplerAndOthersRejection() {
        for (int n = 2; n <= 94; n++) {
            Sampler sampler = Sampler.of(AlphabetKnownAnswersTest.alphabetOfSize(n), 21);
            Class<?> expected = Integer.bitCount(n) == 1 ? PowerOfTwoSampler.class : RejectionSampler.class;
            assertThat(sampler).as("n=%d", n).isExactlyInstanceOf(expected);
        }
    }

    @ParameterizedTest
    @ValueSource(
            classes = {NanoId.class, Sampler.class, PowerOfTwoSampler.class, RejectionSampler.class, DefaultSource.class
            })
    void noFieldCanHoldRandomBytes(Class<?> type) {
        // Buffers are call-local. No array fields at all, and every instance field is final.
        // Synthetic fields are skipped: coverage tools such as PIT inject probe arrays.
        for (Field field : type.getDeclaredFields()) {
            if (field.isSynthetic()) {
                continue;
            }
            assertThat(field.getType().isArray()).as(field.toString()).isFalse();
            assertThat(Modifier.isFinal(field.getModifiers()))
                    .as(field.toString())
                    .isTrue();
        }
    }

    @Test
    void thePublicApiIsExactlyThreeTypes() throws IOException, URISyntaxException {
        Path dir = Path.of(NanoId.class
                        .getProtectionDomain()
                        .getCodeSource()
                        .getLocation()
                        .toURI())
                .resolve(NanoId.class.getPackageName().replace('.', '/'));
        try (Stream<Path> files = Files.list(dir)) {
            var publicTypes = files.map(f -> f.getFileName().toString())
                    .filter(name -> name.endsWith(".class"))
                    .map(name -> load(NanoId.class.getPackageName() + "." + name.replace(".class", "")))
                    .filter(c -> Modifier.isPublic(c.getModifiers()))
                    .map(Class::getSimpleName)
                    .toList();
            assertThat(publicTypes).containsExactlyInAnyOrder("NanoId", "Alphabet", "RandomSourceException");
        }
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }
}
