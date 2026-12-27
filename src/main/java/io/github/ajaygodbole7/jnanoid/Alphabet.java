package io.github.ajaygodbole7.jnanoid;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Locale;

/**
 * A validated set of symbols that IDs are built from.
 *
 * <p>An alphabet has 2 to 94 distinct symbols, each a printable ASCII character
 * from {@code !} to {@code ~}. Spaces, control characters, and non-ASCII characters are
 * rejected because they break URLs, logs, and copy-paste. Instances are
 * immutable and safe to share between threads.
 *
 * <p>The constants are the alphabets from upstream nanoid and its companion
 * package nanoid-dictionary, with the same characters in the same order:
 *
 * <pre>{@code
 * NanoId ids = NanoId.of(Alphabet.NO_LOOKALIKES_SAFE);
 * Alphabet custom = Alphabet.of("0123456789abcdef");
 * }</pre>
 *
 * <p>Two alphabets are equal when they have the same symbols in the same order.
 *
 * <p>See {@code docs/DESIGN.md}, section 4.
 */
public final class Alphabet {

    /** Fewest symbols an alphabet may have. */
    private static final int MIN_ALPHABET_SIZE = 2;

    /** Most symbols an alphabet may have: every printable ASCII character. */
    private static final int MAX_ALPHABET_SIZE = 94;

    /** First allowed alphabet character, {@code '!'}. */
    private static final char FIRST_SYMBOL = '!';

    /** Last allowed alphabet character, {@code '~'}. */
    private static final char LAST_SYMBOL = '~';

    /** Strength target for {@link #strongSize()}: 21 URL-safe characters. */
    private static final int STRONG_ENTROPY_BITS = 126;

    // Declared before the alphabet constants: static fields initialize top to bottom,
    // and building each constant computes its strong size from STRONG.
    private static final BigInteger STRONG = BigInteger.ONE.shiftLeft(STRONG_ENTROPY_BITS);
    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    /**
     * The default nanoid alphabet: {@code A-Z}, {@code a-z}, {@code 0-9}, {@code _}, and {@code -}, in
     * upstream's order.
     * Safe in URLs, file names, and JSON without encoding. 64 symbols; shortest length for 126 bits ({@link #strongSize()}): 21.
     */
    public static final Alphabet URL_ALPHABET = of("57X6y3wQZNzYjJB2L_10pxbackgroundhimselfUTF-8DEMOGRAPHICSVqvt4KW9");

    /** {@code A} to {@code Z}. 26 symbols; shortest length for 126 bits ({@link #strongSize()}): 27. */
    public static final Alphabet UPPERCASE = of("ABCDEFGHIJKLMNOPQRSTUVWXYZ");

    /** {@code a} to {@code z}. 26 symbols; shortest length for 126 bits ({@link #strongSize()}): 27. */
    public static final Alphabet LOWERCASE = of("abcdefghijklmnopqrstuvwxyz");

    /** {@code 0} to {@code 9}. 10 symbols; shortest length for 126 bits ({@link #strongSize()}): 38. */
    public static final Alphabet NUMBERS = of("0123456789");

    /** {@code 0-9}, {@code a-z}, {@code A-Z}. 62 symbols; shortest length for 126 bits ({@link #strongSize()}): 22. */
    public static final Alphabet ALPHANUMERIC = of("0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ");

    /** {@code 0-9} and {@code a-f}. 16 symbols; shortest length for 126 bits ({@link #strongSize()}): 32. */
    public static final Alphabet HEXADECIMAL_LOWERCASE = of("0123456789abcdef");

    /** {@code 0-9} and {@code A-F}. 16 symbols; shortest length for 126 bits ({@link #strongSize()}): 32. */
    public static final Alphabet HEXADECIMAL_UPPERCASE = of("0123456789ABCDEF");

    /**
     * Letters and digits without look-alikes such as {@code 1}, {@code l}, {@code I}, {@code 0}, and {@code O}.
     * Useful when people read and retype IDs. 49 symbols; shortest length for 126 bits ({@link #strongSize()}): 23.
     */
    public static final Alphabet NO_LOOKALIKES = of("346789ABCDEFGHJKLMNPQRTUVWXYabcdefghijkmnpqrtwxyz");

    /**
     * Like {@link #NO_LOOKALIKES}, but also without vowels and some other characters, which makes
     * accidental words, including offensive ones, less likely. It does not rule them
     * out: consonant-only strings such as {@code WTF} can still appear. 36 symbols; shortest length for 126 bits ({@link #strongSize()}): 25.
     */
    public static final Alphabet NO_LOOKALIKES_SAFE = of("6789BCDFGHJKLMNPQRTWbcdfghjkmnpqrtwz");

    /**
     * Alphanumerics plus {@code !#$%&'*+-.^_`|~}: the punctuation that is valid both in an
     * HTTP token (RFC 9110) and in a cookie value (RFC 6265). 77 symbols; default ID
     * length 21. Contains {@code '}, {@code &}, and {@code %}: encode for HTML, SQL, or URLs when an ID is
     * written into one.
     */
    public static final Alphabet COOKIE_SAFE =
            of("0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&'*+-.^_`|~");

    private final String symbols;
    private final byte[] bytes;
    private final boolean[] members;
    private final int strongSize;

    private Alphabet(String symbols, byte[] bytes, boolean[] members) {
        this.symbols = symbols;
        this.bytes = bytes;
        this.members = members;
        this.strongSize = computeStrongSize(bytes.length);
    }

    /**
     * Creates an alphabet from the given symbols, in the given order.
     *
     * @param alphabet 2 to 94 distinct printable ASCII characters ({@code !} to {@code ~})
     *
     * @return the validated alphabet
     *
     * @throws IllegalArgumentException if {@code alphabet} is {@code null}, has fewer than 2 or more
     *     than 94 characters, or contains a duplicate or a character outside {@code !} to {@code ~}.
     *     The message names the offending character and its index.
     */
    public static Alphabet of(String alphabet) {
        if (alphabet == null) {
            throw new IllegalArgumentException("alphabet must not be null");
        }
        int length = alphabet.length();
        if (length < MIN_ALPHABET_SIZE || length > MAX_ALPHABET_SIZE) {
            throw new IllegalArgumentException(String.format(
                    Locale.ROOT,
                    "alphabet must have %d to %d symbols, but has %d",
                    MIN_ALPHABET_SIZE,
                    MAX_ALPHABET_SIZE,
                    length));
        }
        byte[] bytes = new byte[length];
        boolean[] members = new boolean[LAST_SYMBOL + 1];
        int[] firstIndex = new int[LAST_SYMBOL + 1];
        for (int i = 0; i < length; i++) {
            char c = alphabet.charAt(i);
            if (c < FIRST_SYMBOL || c > LAST_SYMBOL) {
                throw new IllegalArgumentException(String.format(
                        Locale.ROOT,
                        "alphabet symbol %s at index %d is not printable ASCII ('!' to '~')",
                        describe(c),
                        i));
            }
            if (members[c]) {
                throw new IllegalArgumentException(String.format(
                        Locale.ROOT,
                        "alphabet symbol %s at index %d duplicates index %d",
                        describe(c),
                        i,
                        firstIndex[c]));
            }
            members[c] = true;
            firstIndex[c] = i;
            bytes[i] = (byte) c;
        }
        return new Alphabet(alphabet, bytes, members);
    }

    /**
     * Returns the symbols as a string, in order.
     *
     * @return the symbols; {@code Alphabet.of(alphabet.symbols())} equals this alphabet
     */
    public String symbols() {
        return symbols;
    }

    /**
     * Returns the number of symbols.
     *
     * @return a number from 2 to 94
     */
    public int size() {
        return bytes.length;
    }

    /**
     * Returns the shortest ID length that keeps the chance of <b>any</b> collision
     * among {@code expectedIds} random IDs at or below {@code maxCollisionProbability}.
     *
     * <p>Uses the union bound {@code p ≤ n(n−1) / (2·N)}, where {@code N} is the number of
     * possible IDs. It never understates the risk. For example, one billion
     * alphanumeric IDs with at most a one-in-a-million chance of any collision:
     *
     * <pre>{@code
     * int size = Alphabet.ALPHANUMERIC.sizeFor(1_000_000_000L, 1e-6); // 14
     * }</pre>
     *
     * <p>Collisions stay possible, so keep a unique constraint in the database.
     *
     * @param expectedIds how many IDs will ever be generated; at least 1
     *
     * @param maxCollisionProbability the largest acceptable chance of any collision;
     *     greater than 0 and less than 1
     *
     * @return a length from 1 to 1024
     *
     * @throws IllegalArgumentException if an argument is out of range, or if more than
     *     1024 symbols would be needed
     */
    public int sizeFor(long expectedIds, double maxCollisionProbability) {
        if (expectedIds < 1) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, "expectedIds must be at least 1, but was %d", expectedIds));
        }
        if (!(maxCollisionProbability > 0 && maxCollisionProbability < 1)) {
            throw new IllegalArgumentException(String.format(
                    Locale.ROOT,
                    "maxCollisionProbability must be greater than 0 and less than 1, but was %s",
                    maxCollisionProbability));
        }
        // Exact arithmetic: pairs ≤ 2·p·n^L, with p taken as its exact binary value.
        BigDecimal pairs =
                new BigDecimal(BigInteger.valueOf(expectedIds).multiply(BigInteger.valueOf(expectedIds - 1)));
        BigDecimal twoP = TWO.multiply(new BigDecimal(maxCollisionProbability));
        BigInteger base = BigInteger.valueOf(size());
        BigInteger possibleIds = base;
        for (int length = NanoId.MIN_ID_SIZE; length <= NanoId.MAX_ID_SIZE; length++) {
            if (pairs.compareTo(twoP.multiply(new BigDecimal(possibleIds))) <= 0) {
                return length;
            }
            possibleIds = possibleIds.multiply(base);
        }
        throw new IllegalArgumentException(String.format(
                Locale.ROOT,
                "%d IDs with collision probability at most %s need more than %d symbols",
                expectedIds,
                maxCollisionProbability,
                NanoId.MAX_ID_SIZE));
    }

    /**
     * Returns the shortest ID length that gives at least 126 bits of randomness with this
     * alphabet: as strong as a default 21-character {@link #URL_ALPHABET} ID.
     *
     * <p>Generators default to 21 characters for every alphabet, like JavaScript nanoid. With
     * fewer than 64 symbols that is weaker (21 {@link #NUMBERS} digits give about 70 bits), so use
     * this length when the IDs must be hard to guess:
     *
     * <pre>{@code
     * NanoId tokens = NanoId.of(Alphabet.NUMBERS, Alphabet.NUMBERS.strongSize()); // 38 digits
     * }</pre>
     *
     * @return a length from 1 to 1024; for example 21 for {@link #URL_ALPHABET}, 22 for
     *     {@link #ALPHANUMERIC}, and 38 for {@link #NUMBERS}
     */
    public int strongSize() {
        return strongSize;
    }

    /**
     * Bits of randomness per symbol: {@code log2(size())}. Exact for powers of two; a test
     * guards that on every JDK in CI.
     */
    double bitsPerSymbol() {
        return Math.log(size()) / Math.log(2);
    }

    /** Whether {@code c} is one of the symbols. Safe for any {@code char}, including non-ASCII. */
    boolean contains(char c) {
        return c < members.length && members[c];
    }

    /** The symbol at {@code index} (0 to {@code size() - 1}) as an ASCII byte; the array itself never leaves this class. */
    byte symbol(int index) {
        return bytes[index];
    }

    /** Returns {@code true} if {@code other} is an {@code Alphabet} with the same symbols in the same order. */
    @Override
    public boolean equals(Object other) {
        return other instanceof Alphabet that && symbols.equals(that.symbols);
    }

    @Override
    public int hashCode() {
        return symbols.hashCode();
    }

    /** Returns a description such as {@code Alphabet[size=16, symbols=0123456789abcdef]}. */
    @Override
    public String toString() {
        return "Alphabet[size=" + size() + ", symbols=" + symbols + "]";
    }

    private static int computeStrongSize(int n) {
        BigInteger base = BigInteger.valueOf(n);
        BigInteger possibleIds = base;
        int length = 1;
        while (possibleIds.compareTo(STRONG) < 0) {
            possibleIds = possibleIds.multiply(base);
            length++;
        }
        return length;
    }

    /** Describes a character for error messages without echoing control characters. */
    private static String describe(char c) {
        String code = String.format(Locale.ROOT, "U+%04X", (int) c);
        return c >= FIRST_SYMBOL && c <= LAST_SYMBOL ? "'" + c + "' (" + code + ")" : code;
    }
}
