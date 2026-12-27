package io.github.ajaygodbole7.jnanoid;

import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * The random source every generator uses unless the caller supplies one.
 *
 * <p>One shared {@link SecureRandom} that requests {@code NativePRNG} by name, so a
 * {@code java.security.egd} setting cannot silently switch it to DRBG. Only where
 * the JVM does not provide {@code NativePRNG} (Windows, setups without the SUN provider, or a
 * JVM that cannot read {@code /dev/random} and {@code /dev/urandom}) does it fall back to
 * {@code new SecureRandom()}, silently. It is created on first use, not when this class loads; a
 * native-image build that initializes this class at build time would still create it there.
 *
 * <p>This class is the single place that decides the default source.
 */
final class DefaultSource {

    /** The algorithm requested by name. */
    static final String ALGORITHM = "NativePRNG";

    private DefaultSource() {}

    /** Returns the shared default source, creating it on first use. */
    static SecureRandom get() {
        return Holder.INSTANCE;
    }

    /**
     * Returns a new source of {@code algorithm} if the JVM provides it, otherwise the JVM's
     * default {@code SecureRandom}.
     */
    static SecureRandom create(String algorithm) {
        try {
            return SecureRandom.getInstance(algorithm);
        } catch (NoSuchAlgorithmException e) {
            return new SecureRandom();
        }
    }

    /** Lazy holder: the JVM initializes it on the first call to {@link #get()}. */
    private static final class Holder {
        static final SecureRandom INSTANCE = create(ALGORITHM);
    }
}
