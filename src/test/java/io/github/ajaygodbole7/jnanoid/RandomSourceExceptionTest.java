package io.github.ajaygodbole7.jnanoid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.ProviderException;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

/**
 * {@link RandomSourceException} as callers meet it: thrown by {@link NanoId#generate()} when a
 * supplied random source keeps returning bytes that can't be used fairly.
 *
 * <p>{@link Alphabet#NUMBERS} rejects every byte from 250 to 255, so a source that only
 * returns {@code 0xFF} never yields a usable byte.
 */
class RandomSourceExceptionTest {

    private static final String MESSAGE = "SecureRandom (Scripted, io.github.ajaygodbole7.jnanoid.ScriptedRandom)"
            + " returned no usable bytes after 1,000 attempts";

    @Test
    void generateThrowsWhenTheSourceReturnsOnlyRejectedBytes() {
        NanoId ids = NanoId.of(Alphabet.NUMBERS, 21, ScriptedRandom.constant(0xFF));

        assertThatThrownBy(ids::generate)
                .isExactlyInstanceOf(RandomSourceException.class)
                .hasMessage(MESSAGE);
    }

    @Test
    void getThrowsTheSameException() {
        NanoId ids = NanoId.of(Alphabet.NUMBERS, 21, ScriptedRandom.constant(0xFF));

        assertThatThrownBy(ids::get)
                .isExactlyInstanceOf(RandomSourceException.class)
                .hasMessage(MESSAGE);
    }

    @Test
    void isAnIllegalStateExceptionSoGeneralHandlersStillCatchIt() {
        NanoId ids = NanoId.of(Alphabet.NUMBERS, 21, ScriptedRandom.constant(0xFF));

        assertThatThrownBy(ids::generate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theGeneratorWorksAgainOnceTheSourceRecovers() {
        // The first 1,000 requests return only 0xFF; after that, only 0x00 (symbol '0').
        var random = ScriptedRandom.of((call, bytes) -> Arrays.fill(bytes, (byte) (call < 1_000 ? 0xFF : 0x00)));
        NanoId ids = NanoId.of(Alphabet.NUMBERS, 5, random);

        assertThatThrownBy(ids::generate).isExactlyInstanceOf(RandomSourceException.class);
        assertThat(ids.generate()).isEqualTo("00000");
    }

    /** One alphabet for each sampler: rejection ({@code NUMBERS}) and mask ({@code URL_ALPHABET}). */
    static final List<Alphabet> BOTH_SAMPLERS = List.of(Alphabet.NUMBERS, Alphabet.URL_ALPHABET);

    /**
     * Like upstream's "recovers from crypto errors": an exception from the source reaches the caller
     * unchanged, not wrapped, and the next call works. NativePRNG throws {@code ProviderException} when
     * it cannot read {@code /dev/urandom}.
     */
    @ParameterizedTest
    @FieldSource("BOTH_SAMPLERS")
    void anExceptionFromTheSourceReachesTheCallerUnchangedAndTheNextCallWorks(Alphabet alphabet) {
        var failure = new ProviderException("nextBytes() failed");
        int[] calls = {0}; // ScriptedRandom counts a request only after its script returns
        var random = ScriptedRandom.of((call, bytes) -> {
            if (calls[0]++ == 0) {
                throw failure;
            }
            Arrays.fill(bytes, (byte) 0); // byte 0 maps to the first symbol in both samplers
        });
        NanoId ids = NanoId.of(alphabet, 5, random);

        assertThatThrownBy(ids::generate).isSameAs(failure);
        assertThat(ids.generate())
                .isEqualTo(String.valueOf(alphabet.symbols().charAt(0)).repeat(5));
    }

    @Test
    void badArgumentsThrowIllegalArgumentExceptionNotThisOne() {
        assertThatThrownBy(() -> NanoId.of(Alphabet.NUMBERS, 0, ScriptedRandom.constant(0xFF)))
                .isExactlyInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void powerOfTwoAlphabetsNeverThrowBecauseNoByteIsRejected() {
        NanoId ids = NanoId.of(Alphabet.HEXADECIMAL_LOWERCASE, 4, ScriptedRandom.constant(0xFF));

        assertThat(ids.generate()).isEqualTo("ffff");
    }
}
