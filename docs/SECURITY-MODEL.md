# Security model

This page tells you what java-nanoid guarantees and what it does not guarantee.

- The reasons for each point are in [DESIGN.md](DESIGN.md).
- To report a problem, see [SECURITY.md](../SECURITY.md).

## Guaranteed

### Unpredictable output

- Every ID comes from a `SecureRandom`.
- There is no insecure mode.
- The default source is one shared `NativePRNG` instance.
- The library requests `NativePRNG` by name. A `java.security.egd` setting cannot change it to DRBG.

### Uniform symbols

- Each symbol in the alphabet has the same probability.
- For alphabets of 2, 4, 8, 16, 32, or 64 symbols, the library uses a bit mask.
- For other sizes, the library discards each byte at or above the largest multiple of the alphabet size. Then it takes the remainder.
- Chi-square tests check single positions and pairs of positions.

### Snapshot uniqueness on AWS Lambda SnapStart

- This guarantee applies to the default source only.
- The default source is `NativePRNG`.
- AWS lists `new SecureRandom()` with `NativePRNG` as unique after a SnapStart restore.
- The library keeps no random bytes between calls. Each buffer is local to one call.

### Bad input fails immediately

- Each bad argument throws `IllegalArgumentException`.
- The message names the bad argument.
- No public method throws `NullPointerException`.
- `isValid(null)` returns `false`.

### Safe validation

- `isValid` never throws.
- `isValid` does not compare secrets.
- `isValid` never puts its input in a message.

### Thread safety

- `NanoId` and `Alphabet` are immutable.
- You can share one instance between threads.
- The library starts no threads.
- The library uses no `ThreadLocal`.

### A broken random source fails with an error

- A source can return bytes that the library cannot use, for example only `0xFF`.
- After 1,000 rounds with no usable byte, `generate()` throws `RandomSourceException`.
- The library does not loop forever.

### No third-party code

- The library has no runtime dependencies.
- Maven Enforcer checks this in each build.

## Not guaranteed

| Not guaranteed | What to do |
|---|---|
| No collisions | Collisions are a matter of probability. Use `Alphabet.sizeFor` to choose a length. Keep a unique constraint in your database. |
| Strength at the default length | 21 characters give 126 bits only with `URL_ALPHABET`. With `NUMBERS`, 21 characters give about 70 bits. Use `strongSize()` for tokens. |
| Short IDs resist guessing | The library accepts any length from 1 to 1024. `entropyBits()` tells you the real strength. Protect short codes with rate limits, lockouts, and expiry. |
| A `SecureRandom` that you supply | If you use `NanoId.of(alphabet, size, random)`, you must check its quality, certification, and snapshot behavior. |
| Snapshot safety on Windows or without the SUN provider | `NativePRNG` does not exist on Windows. Some FIPS setups remove the SUN provider. Then the default uses `new SecureRandom()`, usually DRBG. AWS does not guarantee unique DRBG values after a restore. |
| Snapshot safety for IDs made before the snapshot | An ID made during Lambda init or priming is in every restored copy. Make IDs inside the handler. |
| CRaC and other snapshot tools | Not tested. The only claim is the AWS documentation for Lambda SnapStart. |
| `isValid` proves that you issued an ID | `isValid` checks length and characters only. Look up the ID to know that it is real. |
| Token comparison and storage | Compare tokens with `MessageDigest.isEqual`. Store a SHA-256 hash of full-strength tokens. Store an HMAC-SHA256 of short codes. [GUIDE.md](GUIDE.md#use-ids-as-tokens) shows how. |
| Safety in each output context | All symbols are printable ASCII, so an ID cannot split a log line or a header. `COOKIE_SAFE` and custom alphabets can contain `"`, `'`, `<`, `;`, `%`, or `&`. Encode IDs for HTML, SQL, and URLs as usual. |
| JDK buffering | "No stored bytes" applies to this library only. `NativePRNG` keeps a buffer of up to 64 KB from `/dev/urandom`. It refills the buffer when the bytes are 100 ms old by the wall clock. After a restore, it normally reads new bytes. AWS does not mention this buffer. No test here checks it. |

## FIPS

- In a FIPS 140 validated environment, get a certified `SecureRandom` from your FIPS provider.
- Give it to `NanoId.of(alphabet, size, random)`.
- Do not use `randomNanoId()`, `NanoId.of(alphabet)`, or `NanoId.of(alphabet, size)`.
- These methods request `NativePRNG` by name.
- If the SUN provider is still registered, they can bypass the certified generator that your operator configured.
