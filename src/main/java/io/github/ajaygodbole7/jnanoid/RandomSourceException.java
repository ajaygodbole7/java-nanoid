package io.github.ajaygodbole7.jnanoid;

import java.io.Serial;
import java.util.Locale;

/**
 * Thrown when a random source keeps producing bytes that cannot be used.
 *
 * <p>For an alphabet whose size is not a power of two, fair sampling rejects some random bytes
 * and asks for more. A working
 * {@code SecureRandom} makes a long run of rejections astronomically unlikely, so
 * after a fixed number of rounds with no usable byte, the generator gives up
 * and throws this exception instead of looping forever.
 *
 * <p>In practice this signals a broken or fake caller-supplied {@link java.security.SecureRandom}
 * (for example, one that always returns {@code 0xFF}). The default source does not
 * realistically trigger it.
 *
 * <p>For alphabets of 2, 4, 8, 16, 32, or 64 symbols, every byte is usable, so this exception
 * never occurs. The library cannot detect a broken source for those alphabets.
 *
 * <p>Bad <i>arguments</i> never cause this exception; they cause
 * {@link IllegalArgumentException}. See {@code docs/DESIGN.md}, section 7.
 */
public final class RandomSourceException extends IllegalStateException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param source a description of the random source, such as its algorithm name
     *
     * @param attempts how many rounds produced no usable byte
     */
    RandomSourceException(String source, int attempts) {
        super(String.format(
                Locale.ROOT, "SecureRandom (%s) returned no usable bytes after %,d attempts", source, attempts));
    }
}
