# Design

This document gives the design of java-nanoid and the reason for each decision.

- java-nanoid is a Java port of [JavaScript nanoid](https://github.com/ai/nanoid).
- Where the port is different from nanoid, this document tells why.

## 1. Scope

### Upstream versions

- java-nanoid is a Java port of JavaScript nanoid 6.0.2.
- The alphabets come from nanoid-dictionary 5.0.0.
- All statements in this document about upstream refer to these versions.

### What the port keeps

- The same alphabets, with the same characters in the same order.
- The same default length: 21 characters for every alphabet.
- The same sampling rules as `customRandom`:
  - A bit mask for alphabets of 2, 4, 8, 16, 32, or 64 characters.
  - A cutoff, then the remainder, for other sizes.
  - Each character has the same probability.
- IDs that both libraries accept. An ID from one library has the correct alphabet and length for the other.

### What the port does not keep

- The port does not give the same ID for the same random bytes.
  - Upstream reads bytes from the end of each batch (upstream `index.js:36,51`).
  - Upstream keeps a pool between calls.
- Each difference from upstream has a reason that is specific to Java:
  - No pool, because JVM snapshots copy it.
  - `SecureRandom` only.
  - A default source that JVM flags cannot change.
- The README section "Differences from JavaScript nanoid" lists each difference and its reason.
- `docs/UPSTREAM.md` compares the port with each upstream export and test.

### Purpose

- The library makes and validates random IDs for tokens, API keys, short URLs, and IDs that reveal nothing (such as a time or a counter).
- This is the same purpose as JavaScript nanoid.
- The library requires Java 25 or later.
- It has no runtime dependencies.

### Out of scope

- **Database keys.**
  - Each insert goes to a random place in the index, so inserts slow down as the table grows.
  - Use a time-ordered ID for a database key: UUIDv7, TSID, or MongoDB ObjectId.
- **Token comparison, token storage, and prefixes such as `pay_`.**
  - The JDK classes `MessageDigest` and `Mac` do these tasks.
  - `docs/GUIDE.md` shows how.

## 2. Random source

### Every ID comes from `SecureRandom`

- There is no mode that uses a non-cryptographic generator, like `nanoid/non-secure`.
- An insecure option is easy to use for tokens by mistake.
- The parameter type for a caller's source is `SecureRandom`, not `Random`.

### The default source is one shared `NativePRNG`

- The library requests `NativePRNG` by name.
- If `NativePRNG` is not available, the library uses `new SecureRandom()`.
- `NativePRNG` is not available on Windows.
- `NativePRNG` is not available where the SUN provider is removed. A configuration for certified cryptography (FIPS 140) can remove it.
- `NativePRNG` is not available if the JVM cannot read `/dev/random` and `/dev/urandom`.
- The fallback is silent.
- The library creates the source when it first needs it, not when its class loads.
- GraalVM native image: if you initialize this package at build time, the source goes into the image. Do not mark this package for build-time initialization.

Reasons:

- AWS documentation states that, on Lambda managed runtimes, `new SecureRandom()` with `NativePRNG` gives unique values after a SnapStart restore.
- AWS documentation states that the JDK `DRBG` (deterministic random bit generator) and `SHA1PRNG` algorithms do not guarantee unique values after a SnapStart restore.
- We have not tested this on Lambda or any other snapshot platform. The docs make no snapshot guarantee.
- Duplicate IDs are not acceptable. Unique IDs matter more than speed.
- A request by name gives `NativePRNG` for any `java.security.egd` value.
- `new SecureRandom()` gives `NativePRNG` only when the value is exactly `file:/dev/urandom` or `file:/dev/random`.
- Other values give `DRBG`. This includes the common value `file:/dev/./urandom`.

Cost:

- All `NativePRNG` instances in a JVM share one buffer of bytes from `/dev/urandom`.
- They also share one `SHA1PRNG` instance. `NativePRNG` mixes its output with the bytes from `/dev/urandom`.
- Each of the two has its own lock. Each call takes both locks, one after the other.
- These locks limit throughput, and more threads did not increase it in our benchmarks. [GUIDE.md](GUIDE.md#the-cost-of-the-shared-default-source) gives the measured numbers.
- For more speed, a caller can give each platform thread its own `DRBG`. [GUIDE.md](GUIDE.md#performance) shows how.

FIPS:

- The caller must give a certified `SecureRandom` to `NanoId.of(alphabet, size, random)`.
- If the SUN provider is still installed, a request by name gets `NativePRNG`. `NativePRNG` is not the certified generator.

### The library keeps no random bytes between calls

- Each call gets new bytes into a local array.
- JavaScript nanoid keeps a pool of pre-generated ID characters.
- A JVM snapshot copies such a pool into each copy of the JVM. The copies then make the same IDs.

## 3. From bytes to characters

### Power-of-two alphabets use a bit mask

- This applies to alphabets of 2, 4, 8, 16, 32, or 64 characters.
- The library uses `byte & (n - 1)`.
- 256 is a multiple of `n`, so each character has the same probability.

### Other alphabets use a cutoff, then the remainder

- The library rejects each byte at or above `256 - 256 % n`.
- It maps each remaining byte to `byte % n`.
- Each character then has the same probability.
- This is the same rule as upstream's `customRandom`.
- Upstream's `customAlphabet` uses a bit mask, then retry, for these alphabets (upstream `index.js:109-110`).
- The library does not use mask-and-retry. With `NUMBERS` (10 characters), mask-and-retry was 29% to 38% slower in our benchmarks on macOS and on Linux. We did not measure other sizes.

### Byte requests

- At length 21, a second request is needed in at most about 17% of calls (an alphabet of 87 characters).
- For 10 digits, it is about 1 call in 4,000.
- If one request does not give enough usable bytes, the library requests only the missing bytes.

## 4. Alphabets

### An alphabet is a validated `Alphabet` object

- `Alphabet.of(String)` checks the characters one time.
- A generator then cannot get a bad alphabet.

### An alphabet has 2 to 94 different printable ASCII characters (`!` to `~`)

JavaScript nanoid accepts any characters. The port rejects other characters for these reasons:

- Control characters (newline, NUL, ESC) let an attacker split log lines and HTTP headers.
- Non-ASCII characters change to `%XX` sequences in URLs.
- Many keyboards cannot type non-ASCII characters.
- Unicode normalization can change non-ASCII characters. Then a stored ID does not match.
- JavaScript nanoid indexes the alphabet by UTF-16 unit. A character outside the Basic Multilingual Plane, such as an emoji, breaks into two halves (upstream `index.js:37,53`).

Limits:

- Printable ASCII does not make an ID safe in all contexts.
- `COOKIE_SAFE` and custom alphabets can contain `"`, `'`, `<`, `;`, `%`, and `&`.
- The caller must encode IDs for HTML and URLs, and use bound parameters in SQL.

### The constants are the upstream alphabets

- `URL_ALPHABET` is the nanoid default, in the same order.
- The other nine constants come from nanoid-dictionary, with the same characters and order.
- The port does not include `cookieUnsafe`. Upstream says that it might not be suitable for servers.

## 5. ID length

### The default length is 21 characters for all alphabets

- This is the same as JavaScript nanoid.
- A Java generator and a JavaScript generator then accept the IDs of each other.
- With `URL_ALPHABET`, 21 characters give 126 bits.
- With a smaller alphabet, 21 characters give less. For 10 digits, they give 69.8 bits.

### `Alphabet.strongSize()` gives the shortest length with at least 126 bits

- Use it for tokens with small alphabets.
- Example: `NanoId.of(NUMBERS, NUMBERS.strongSize())` gives 38 digits.

### The length of a generator does not change

- A generator makes one type of ID, so `entropyBits()` is always correct.
- `NanoId.randomNanoId(size)` is the one-call form of `nanoid(size)`.

### The length is 1 to 1024

- JavaScript nanoid returns an empty string for length 0. It has no maximum.
- An empty ID is always an error.
- The longest strong length is 126 (an alphabet of 2 characters). A length above 1024 is far past any real need.

### Short IDs are permitted

- A 6-digit code is correct if the system limits how many guesses an attacker gets (rate limits, lockouts, expiry).
- The library cannot know this.
- `entropyBits()` gives the strength of each generator.

### `Alphabet.sizeFor(expectedIds, maxCollisionProbability)` gives the shortest length for a collision limit

- It uses the formula `p ≤ n(n−1) / (2N)`. The real chance of a collision is never higher than this value.
- Collisions are still possible. A database must have a unique constraint.

### Arithmetic

- All length calculations use `BigInteger` and `BigDecimal`.
- No comparison uses floating point.

## 6. Validation

### `isValid(text)` checks the shape of an ID

- It returns `true` only if the length is correct and each character is in the alphabet.
- It returns `false` for `null`.
- It never throws an exception.

### Use

- `isValid` screens input at an API boundary.
- One check rejects wrong lengths, wrong characters, injection attempts, and `null` with HTTP 400 (Bad Request).
- `isValid` does not prove that the system issued the ID. A database lookup does that.

## 7. Errors

### Bad input throws `IllegalArgumentException`

- The message names the parameter or the problem.
- The library checks `null` first, then the other rules.
- No public method throws `NullPointerException`. The exception: a `SecureRandom` that you supply can throw one, and it reaches you unchanged.
- One exception type lets a caller use one `catch` for all bad input.

### A broken random source throws `RandomSourceException`

- This applies to alphabet sizes that are not a power of two.
- If a caller's source gives no usable byte in 1,000 requests for bytes in a row, `generate()` stops.
- For alphabets of 2, 4, 8, 16, 32, or 64 characters, every byte is usable. The library cannot detect a broken source there.
- JavaScript nanoid `customRandom` has no limit. With a source that gives only rejected bytes, it loops forever (upstream `index.js:48`).
- A loop that does not stop holds a thread and gives no sign of the problem.
- An exception is visible in logs.
- `RandomSourceException` extends `IllegalStateException`, so general handlers also catch it.

### An exception from the random source reaches the caller unchanged

- The library does not wrap it.
- The library keeps no state between calls, so the next call works when the source works again.
- JavaScript nanoid does the same. Its test "recovers from crypto errors" checks this.

## 8. Public API

### Three public types

- The public API has three types: `NanoId`, `Alphabet`, and `RandomSourceException`.
- All other classes are package-private.
- The module exports one package.

| JavaScript nanoid | java-nanoid |
|---|---|
| `nanoid()` | `NanoId.randomNanoId()` |
| `nanoid(size)` | `NanoId.randomNanoId(size)` |
| `customAlphabet(alphabet)` | `NanoId.of(alphabet)` |
| `customAlphabet(alphabet, size)` | `NanoId.of(alphabet, size)` |
| `customRandom(alphabet, size, random)` | `NanoId.of(alphabet, size, random)` |

### Type behavior

- `NanoId` implements `Supplier<String>`. `get()` calls `generate()`.
- `Alphabet` compares by characters.
- `NanoId` compares by identity. Two generators with the same alphabet and size can have different random sources.
- Neither type is `Serializable`. Serialization of a generator would copy its random source.
- `toString()` shows the alphabet and the size. It never shows random data.

### Version

- The version starts at 0.1.0.
- The API can change before 1.0.0.

## 9. Tests

### Known answers

- Known answers come from an independent reference program (`docs/known-answers/oracle.py`).
- The program is Python. It shares no code with the library.
- Nobody changes a known answer to make code pass.

### Upstream reference program

- A second reference program runs upstream itself: `docs/known-answers/upstream/upstream.mjs`.
- It is pinned to nanoid 6.0.2 and nanoid-dictionary 5.0.0.
- `UpstreamConformanceTest` checks the four rules in section 1, "What the port keeps", against its output.
- The owner runs this program again only when the pinned versions change.
- CI does not need Node.

### Bias tests

- An exact test sends each byte value from 0 to 255 through each alphabet size from 2 to 94. This test proves that the mapping has no bias.
- Chi-square tests check output of the public API, from a seeded `SHA1PRNG`, for bias by character, by position, and by pairs of positions.
- The chi-square tests use fixed seeds, so they give the same result each time.
- The test fails if p < 0.001. Nobody changes this limit to make code pass.

### Other tests

- Property tests check rules with many generated inputs and fixed seeds. For example, every generated ID passes `isValid`, and `sizeFor` never gives a shorter length for more IDs.
- Mutation testing (PIT) makes small changes to the code and checks that a test fails for each one. Tests must catch 100% of them.
- A reflection test calls each public method with `null` in each reference parameter.

### Rule

- If a test looks wrong, stop and ask the owner.
- Do not change the test.
