# Security model

This page tells you what java-nanoid guarantees and what it does not guarantee.

- The reasons for each point are in [DESIGN.md](DESIGN.md).
- To report a problem, see [SECURITY.md](../SECURITY.md).

## Guaranteed

### Unpredictable output

- Every ID comes from a `SecureRandom`.
- There is no insecure mode.
- The default source is one shared `NativePRNG` instance, if the JVM provides `NativePRNG`. See "Not guaranteed" for the cases where it does not.
- The library requests `NativePRNG` by name. A `java.security.egd` setting cannot change it to the JDK `DRBG` algorithm (deterministic random bit generator).

### Each character has the same chance

- Each character in the alphabet has the same probability.
- For alphabets of 2, 4, 8, 16, 32, or 64 characters, the library uses a bit mask.
- For other sizes, the library discards each byte at or above `256 - 256 % n`, the largest multiple of the alphabet size that is not more than 256. Then it takes the remainder.
- Chi-square tests check for bias at each position and in pairs of positions.

### No stored random bytes

- The library keeps no random bytes between calls.
- Each buffer is local to one call.

### Bad input fails immediately

- Each bad argument throws `IllegalArgumentException`.
- The message names the bad argument.
- No public method throws `NullPointerException`. The exception: a `SecureRandom` that you supply can throw one, and it reaches you unchanged.
- `isValid(null)` returns `false`.

### Safe validation

- `isValid` never throws.
- `isValid` checks only length and characters. Its result and its time tell an attacker nothing about which tokens are real.
- `isValid` never logs its input and never puts it in an exception message.

### Thread safety

- `Alphabet` is immutable.
- `NanoId` has only final fields. Its `SecureRandom` is safe for use by many threads (Java 25 `SecureRandom` docs).
- You can share one instance between threads.
- The library starts no threads.
- The library uses no `ThreadLocal`, so it keeps no data for each thread.

### No endless loop

- For alphabet sizes that are not a power of two, the library rejects some bytes.
- A source can return only rejected bytes, for example only `0xFF`.
- After 1,000 requests for bytes in a row with no usable byte, `generate()` throws `RandomSourceException`. It does not loop forever.
- For alphabets of 2, 4, 8, 16, 32, or 64 characters, every byte is usable. There is no loop to stop, and the library cannot detect a broken source.

### No third-party code

- The library has no runtime dependencies.
- Maven Enforcer checks this in each build.

## Not guaranteed

| Not guaranteed | What to do |
|---|---|
| No collisions | A collision is possible at any length. Use `Alphabet.sizeFor` to choose a length. Keep a unique constraint in your database. |
| Strength at the default length | 21 characters give 126 bits only with `URL_ALPHABET`. With `NUMBERS`, 21 characters give 69.8 bits. Use `strongSize()` for tokens. |
| Short IDs resist guessing | The library accepts any length from 1 to 1024. `entropyBits()` tells you the real strength. Protect short codes with rate limits, lockouts, and expiry. |
| A `SecureRandom` that you supply | If you use `NanoId.of(alphabet, size, random)`, you must check that it is cryptographically strong, that it is certified if you need that, and that it gives unique values after a snapshot restore if you use snapshots. |
| The default source is `NativePRNG` | The JVM does not provide `NativePRNG` on Windows, without the SUN provider, or when it cannot read `/dev/random` and `/dev/urandom`. Then the default is `new SecureRandom()`, usually `DRBG`. The fallback is silent. |
| A broken source is detected | `RandomSourceException` occurs only for alphabet sizes that are not a power of two. With alphabets of 2, 4, 8, 16, 32, or 64 characters, the library cannot detect a broken source. Test a `SecureRandom` that you supply before you use it. |
| Unique IDs after a JVM snapshot restore | Not tested on AWS Lambda SnapStart, Coordinated Restore at Checkpoint (CRaC), or any other tool. If you need this, test it on your platform. Make IDs after the restore, not before the snapshot. [GUIDE.md](GUIDE.md#jvm-snapshots) gives what AWS documentation says. |
| `isValid` proves that you issued an ID | `isValid` checks length and characters only. Look up the ID to know that it is real. |
| Token comparison and storage | Compare tokens with `MessageDigest.isEqual`. Store a SHA-256 hash of tokens of 126 bits or more. Store a keyed hash (HMAC-SHA256) of short codes. [GUIDE.md](GUIDE.md#use-ids-as-tokens) shows how. |
| Safety in each output context | All characters are printable ASCII, so an ID cannot split a log line or a header. `COOKIE_SAFE` and custom alphabets can contain `"`, `'`, `<`, `;`, `%`, or `&`. Encode IDs for HTML and URLs. Use bound parameters in SQL. |
| JDK buffering | "No stored bytes" applies to this library only. `NativePRNG` keeps a buffer of up to 64 KB from `/dev/urandom`. The JDK refills it when its bytes are 100 ms old, measured with `System.currentTimeMillis`. No test here checks this. |

## Certified cryptography (FIPS 140)

- If you must use cryptography certified under FIPS 140, get a certified `SecureRandom` from your certified provider.
- Give it to `NanoId.of(alphabet, size, random)`.
- Do not use `randomNanoId()`, `NanoId.of(alphabet)`, or `NanoId.of(alphabet, size)`.
- These methods request `NativePRNG` by name.
- If the SUN provider is still installed, these methods get `NativePRNG`. `NativePRNG` is not the certified generator.
