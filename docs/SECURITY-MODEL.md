# Security model

What java-nanoid guarantees, what it doesn't, and what is left to you. The reasons behind each point are
in [DESIGN.md](DESIGN.md).

## Guaranteed

| Guarantee | How it holds |
|---|---|
| **Unpredictable output** | Every ID comes from a `SecureRandom`; there is no insecure mode. The default is one shared `NativePRNG` instance, requested by name so a `java.security.egd` setting can't quietly swap it for DRBG. |
| **Uniform symbols** | Power-of-two alphabets use a bit mask. Others throw away the bytes at or above the largest multiple of the alphabet size, then take the remainder, so no symbol is favoured. Chi-square tests check single positions and pairs of positions. |
| **Snapshot uniqueness for the default source on AWS Lambda SnapStart** | The default asks for `NativePRNG`. AWS lists `new SecureRandom()`, which uses `NativePRNG`, as unique after a SnapStart restore. The library keeps no random bytes between calls: every buffer is local to one call. |
| **Bad input is rejected at once** | Every bad argument throws `IllegalArgumentException` naming it. No public method throws `NullPointerException`; `isValid(null)` returns `false`. |
| **Safe validation of untrusted input** | `isValid` never throws, does no secret comparison, and never echoes its input in a message. |
| **Thread safety** | `NanoId` and `Alphabet` are immutable and safe to share. The library starts no threads and uses no `ThreadLocal`. |
| **A broken random source fails loudly** | After 1,000 rounds with no usable byte, `generate()` throws `RandomSourceException` instead of looping forever. |
| **No third-party code** | No runtime dependencies, enforced by Maven Enforcer in the build. |

## Not guaranteed

| Not guaranteed | What to do |
|---|---|
| **No collisions** | Collisions are a matter of probability. Size short IDs with `Alphabet.sizeFor`, and keep a unique constraint in your database. |
| **Short IDs resist guessing** | Any length from 1 to 1024 is allowed. The 21-character default gives 126 bits only with `URL_ALPHABET` (about 70 with `NUMBERS`); use `strongSize()` for tokens. `entropyBits()` reports the real strength. Short codes need rate limits, lockouts and expiry. |
| **A `SecureRandom` you supply is good** | With `NanoId.of(alphabet, size, random)`, its quality, certification and snapshot behaviour are yours to check. |
| **Snapshot safety on Windows or without the SUN provider** | Where `NativePRNG` doesn't exist (Windows, or setups that remove the SUN provider, as some FIPS configurations do), the default falls back to `new SecureRandom()`, usually DRBG, which AWS says **doesn't guarantee** unique values after restore. |
| **Snapshot safety for IDs made before the snapshot** | An ID generated during Lambda init or priming exists in every restored copy. Generate inside the handler. |
| **CRaC and other snapshot tools** | Not verified. No claim beyond AWS's documentation for Lambda SnapStart. |
| **That `isValid` proves you issued an ID** | It checks length and characters only. Look the ID up to know it is real. |
| **Token comparison and storage** | Compare with `MessageDigest.isEqual`; store SHA-256 of full-strength tokens, or HMAC-SHA256 of short codes. [GUIDE.md](GUIDE.md#using-ids-as-tokens) shows how. |
| **Safety in every output context** | Printable ASCII rules out invisible characters, which stops log and header splitting. `COOKIE_SAFE` and custom alphabets can still contain `"`, `'`, `<`, `;`, `%` or `&`, so encode for HTML, SQL and URLs as usual. |
| **JDK-level buffering** | "No stored bytes" covers this library only. `NativePRNG` itself buffers up to 64 KB from `/dev/urandom` and refills the buffer when its bytes are 100 ms old by the wall clock, so after a restore it normally reads fresh bytes. AWS does not mention this buffer, and no test here checks it. |

## FIPS

For a FIPS 140 validated environment, **bring your own certified `SecureRandom`** from your FIPS provider
and pass it to `NanoId.of(alphabet, size, random)`. Don't use `randomNanoId()`, `NanoId.of(alphabet)` or
`NanoId.of(alphabet, size)`: they ask for `NativePRNG` by name,
which can bypass the certified generator your operator configured if the standard SUN provider is still
registered.

## Reporting a vulnerability

See [SECURITY.md](../SECURITY.md).
