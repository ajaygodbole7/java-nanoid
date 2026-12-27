package io.github.ajaygodbole7.jnanoid;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * A generator of secure random IDs with a fixed alphabet and length.
 *
 * <pre>{@code
 * String id = NanoId.randomNanoId();                     // 21 chars, URL-safe, 126 bits
 * String shortId = NanoId.randomNanoId(10);               // 10 chars, URL-safe
 *
 * NanoId invites = NanoId.of(Alphabet.NO_LOOKALIKES);     // 21 chars, like customAlphabet
 * NanoId codes = NanoId.of(Alphabet.NUMBERS, 6);           // explicit length
 * String invite = invites.generate();
 * if (!invites.isValid(input)) {
 *     // reject with 400
 * }
 * }</pre>
 *
 * <p>Generators are immutable and safe to share between threads, including virtual
 * threads. Create one per kind of ID and keep it, for example in a static field.
 *
 * <p><b>Randomness.</b> Unless a {@link SecureRandom} is passed in, every generator draws from
 * one shared {@code SecureRandom} that requests the {@code NativePRNG} algorithm by name and falls
 * back to {@code new SecureRandom()} only where the JVM does not provide {@code NativePRNG} (Windows,
 * setups without the SUN provider, or a JVM that cannot read {@code /dev/random} and
 * {@code /dev/urandom}). Random bytes are never stored between calls. This library is not
 * tested on JVM snapshot platforms such as AWS Lambda SnapStart, and makes no claim about uniqueness
 * after a restore. Generate IDs after a restore, not during snapshot initialization.
 *
 * <p><b>Bring your own source.</b> FIPS deployments should pass their certified
 * {@code SecureRandom} to {@link #of(Alphabet, int, SecureRandom)} and not use {@link #randomNanoId()}.
 * The quality and snapshot behavior of a supplied source are the caller's responsibility.
 *
 * <p>Two generators are equal only if they are the same object. Generators are not
 * serializable. See {@code docs/DESIGN.md}.
 */
public final class NanoId implements Supplier<String> {

    /** Shortest allowed ID. {@link Alphabet#sizeFor} uses the same range. */
    static final int MIN_ID_SIZE = 1;

    /** Longest allowed ID. {@link Alphabet#sizeFor} uses the same range. */
    static final int MAX_ID_SIZE = 1024;

    /** Default ID length, the same as JavaScript nanoid's for every alphabet. */
    private static final int DEFAULT_ID_SIZE = 21;

    private final Alphabet alphabet;
    private final int size;
    private final SecureRandom random;
    private final Sampler sampler;

    private NanoId(Alphabet alphabet, int size, SecureRandom random) {
        this.alphabet = alphabet;
        this.size = size;
        this.random = random;
        this.sampler = Sampler.of(alphabet, size);
    }

    /**
     * Returns a new 21-character ID from {@link Alphabet#URL_ALPHABET}: 126 bits of randomness,
     * the same shape as JavaScript nanoid's {@code nanoid()}.
     *
     * @return a new random ID
     */
    public static String randomNanoId() {
        return DefaultGenerator.INSTANCE.generate();
    }

    /**
     * Returns a new ID of {@code size} characters from {@link Alphabet#URL_ALPHABET}, like
     * JavaScript nanoid's {@code nanoid(size)}.
     *
     * <p>To make many IDs of the same length, create a generator once with
     * {@link #of(Alphabet, int)} and reuse it.
     *
     * @param size the ID length, from 1 to 1024
     *
     * @return a new random ID
     *
     * @throws IllegalArgumentException if {@code size} is out of range
     */
    public static String randomNanoId(int size) {
        return of(Alphabet.URL_ALPHABET, size).generate();
    }

    /**
     * Creates a generator of 21-character IDs, like JavaScript nanoid's {@code customAlphabet(alphabet)}.
     *
     * <p>With {@link Alphabet#URL_ALPHABET} that is 126 bits. Smaller alphabets give less, for
     * example about 70 bits for {@link Alphabet#NUMBERS}. For tokens, use
     * {@code of(alphabet, alphabet.strongSize())} to get at least 126 bits.
     *
     * @param alphabet the symbols to build IDs from
     *
     * @return a generator using the shared default random source
     *
     * @throws IllegalArgumentException if {@code alphabet} is {@code null}
     */
    public static NanoId of(Alphabet alphabet) {
        return of(alphabet, DEFAULT_ID_SIZE);
    }

    /**
     * Creates a generator of IDs with exactly {@code size} characters.
     *
     * <p>Short lengths are allowed but weak: check {@link #entropyBits()}, and see
     * {@link Alphabet#sizeFor(long, double)} for sizing against collisions.
     *
     * @param alphabet the symbols to build IDs from
     *
     * @param size the ID length, from 1 to 1024
     *
     * @return a generator using the shared default random source
     *
     * @throws IllegalArgumentException if {@code alphabet} is {@code null} or {@code size} is out of range
     */
    public static NanoId of(Alphabet alphabet, int size) {
        requireAlphabet(alphabet);
        return create(alphabet, size, DefaultSource.get());
    }

    /**
     * Creates a generator that draws from the given random source, for example a
     * FIPS-certified or HSM-backed {@code SecureRandom}.
     *
     * <p>The source must be safe for concurrent use if the generator is shared between
     * threads. Its quality, and its uniqueness across JVM snapshot restores, are the
     * caller's responsibility.
     *
     * @param alphabet the symbols to build IDs from
     *
     * @param size the ID length, from 1 to 1024
     *
     * @param random the source of random bytes
     *
     * @return a generator using {@code random}
     *
     * @throws IllegalArgumentException if an argument is {@code null} or {@code size} is out of range
     */
    public static NanoId of(Alphabet alphabet, int size, SecureRandom random) {
        requireAlphabet(alphabet);
        if (random == null) {
            throw new IllegalArgumentException("random must not be null");
        }
        return create(alphabet, size, random);
    }

    /**
     * Returns a new random ID of {@link #size()} characters from {@link #alphabet()}.
     *
     * @return a new random ID
     *
     * @throws RandomSourceException if a supplied random source keeps returning bytes
     *     that cannot be used fairly (only possible for alphabet sizes that are not a power of
     *     two); the default source does not realistically do this
     */
    public String generate() {
        return new String(sampler.sample(random), StandardCharsets.ISO_8859_1);
    }

    /**
     * Same as {@link #generate()}, so a generator can be used wherever a {@link Supplier Supplier&lt;String&gt;}
     * is expected, for example {@code Stream.generate(ids)}.
     *
     * @return a new random ID
     *
     * @throws RandomSourceException as for {@link #generate()}
     */
    @Override
    public String get() {
        return generate();
    }

    /**
     * Returns {@code true} if {@code text} has the shape of an ID from this generator: exactly
     * {@link #size()} characters, all from {@link #alphabet()}. Never throws; {@code null} gives {@code false}.
     *
     * <p>This is a cheap screen for untrusted input. It does not prove the ID was issued
     * by this system (look it up), and it is not a secret comparison: compare tokens
     * with {@link java.security.MessageDigest#isEqual(byte[], byte[]) MessageDigest.isEqual}.
     *
     * @param text the text to check; may be {@code null}
     *
     * @return whether {@code text} is a well-formed ID for this generator
     */
    public boolean isValid(String text) {
        if (text == null || text.length() != size) {
            return false;
        }
        for (int i = 0; i < size; i++) {
            if (!alphabet.contains(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns the randomness of each ID in bits: {@code size() × log2(alphabet().size())}.
     * For example 126.0 for the default generator.
     *
     * @return the entropy of one ID, in bits
     */
    public double entropyBits() {
        return size * alphabet.bitsPerSymbol();
    }

    /**
     * Returns the alphabet IDs are built from.
     *
     * @return the alphabet
     */
    public Alphabet alphabet() {
        return alphabet;
    }

    /**
     * Returns the length of every ID.
     *
     * @return the ID length, from 1 to 1024
     */
    public int size() {
        return size;
    }

    /**
     * Returns a description such as {@code NanoId[size=21, alphabet=57X6…KW9]}. It never
     * includes the random source or any generated ID.
     */
    @Override
    public String toString() {
        return "NanoId[size=" + size + ", alphabet=" + alphabet.symbols() + "]";
    }

    private static NanoId create(Alphabet alphabet, int size, SecureRandom random) {
        if (size < MIN_ID_SIZE || size > MAX_ID_SIZE) {
            throw new IllegalArgumentException(String.format(
                    Locale.ROOT, "size must be from %d to %d, but was %d", MIN_ID_SIZE, MAX_ID_SIZE, size));
        }
        return new NanoId(alphabet, size, random);
    }

    private static void requireAlphabet(Alphabet alphabet) {
        if (alphabet == null) {
            throw new IllegalArgumentException("alphabet must not be null");
        }
    }

    /** The generator behind {@link #randomNanoId()}. */
    private static final class DefaultGenerator {
        static final NanoId INSTANCE = of(Alphabet.URL_ALPHABET, DEFAULT_ID_SIZE);
    }
}
