# Design

This document gives the design of java-nanoid and the reason for each decision. java-nanoid is a Java port
of [JavaScript nanoid](https://github.com/ai/nanoid). Where the port is different from nanoid, this document
tells why.

## 1. Scope

java-nanoid is a modern Java port of JavaScript nanoid 6.0.2. The alphabets come from nanoid-dictionary
5.0.0. All statements in this document about upstream refer to these versions.

The port keeps these properties of upstream:

- The same alphabets, with the same characters in the same order.
- The same default length: 21 characters for every alphabet.
- The same sampling rules as `customRandom`: a bit mask for alphabets of 2, 4, 8, 16, 32, or 64 symbols,
  and a cutoff, then the remainder, for other sizes. Each symbol has the same probability.
- IDs that both libraries accept: an ID from one library has the correct alphabet and length for the other.

The port does not give the same ID for the same random bytes. Upstream reads bytes in a different order and
keeps a pool between calls. The README section "Differences from JavaScript nanoid" lists each difference and
its reason. `docs/UPSTREAM.md` compares the port with each upstream export and test.

Where the port is different from upstream, the reason is specific to Java: no pool (JVM snapshots copy it),
`SecureRandom` only, a default source that JVM flags cannot change, and Java 25 idioms.

The library makes and validates random IDs for opaque tokens, URLs, and temporary IDs. This is the same
purpose as JavaScript nanoid.

The library does not make database keys. Random keys put rows in random index positions, and this makes
inserts slow at scale. Use a time-ordered ID (UUIDv7, TSID, or MongoDB ObjectId) for a database key.

The library does not compare tokens, store tokens, or add prefixes such as `pay_`. The JDK and one line of
caller code do these tasks. `docs/GUIDE.md` shows how.

The library requires Java 25 or later. It has no runtime dependencies.

## 2. Random source

**Every ID comes from `SecureRandom`.** There is no fast, predictable mode like `nanoid/non-secure`. An
insecure option is easy to use for tokens by mistake. The parameter type for a caller's source is
`SecureRandom`, not `Random`.

**The default source is one shared `NativePRNG`.** The library requests it by name. If `NativePRNG` is not
available, the library uses `new SecureRandom()`. `NativePRNG` is not available on Windows, or where the SUN
provider is removed, as some FIPS configurations do. The library creates the source when it first needs it,
not when its class loads. A native-image build that initializes this class at build time still creates the
source in the image, so do not mark this package for build-time initialization.

Reasons:

- AWS states that `new SecureRandom()`, which uses `NativePRNG`, gives unique values after a Lambda
  SnapStart restore. AWS states that DRBG and SHA1PRNG do not guarantee unique values. Duplicate IDs are not
  acceptable, so this decision is more important than speed.
- A request by name gives `NativePRNG` for any `java.security.egd` value. `new SecureRandom()` gives
  `NativePRNG` only when the value is exactly `file:/dev/urandom` or `file:/dev/random`. Other values, such as
  the common `file:/dev/./urandom`, give DRBG.

Cost: all `NativePRNG` instances in a JVM share one buffer of bytes from `/dev/urandom` and one SHA1PRNG
mixer, and each has its own lock. Every call takes both locks, one after the other. One JVM makes approximately 3.5 to 4 million IDs per second, for any number
of cores. With 10,000 virtual threads at the same time, Linux makes approximately 0.3 million IDs per second,
because the locks move from thread to thread. With the default settings, `UUID.randomUUID()` also uses
`NativePRNG`, so it shares these locks and limits with this library.
A caller who needs more speed can give each thread its own `SecureRandom`.

For FIPS, the caller must give a certified `SecureRandom` to `NanoId.of(alphabet, size, random)`. A request
for `NativePRNG` by name can bypass the certified generator.

**The library keeps no random bytes between calls.** Each call gets new bytes into a local array. JavaScript
nanoid keeps a pool of pre-generated ID characters. A JVM snapshot copies such a pool into each copy of the
JVM, and the copies then make the same IDs.

## 3. From bytes to symbols

**Power-of-two alphabets use a bit mask.** For an alphabet of 2, 4, 8, 16, 32, or 64 symbols, `byte & (n - 1)`
gives each symbol the same probability, because 256 is a multiple of `n`.

**Other alphabets use a cutoff, then the remainder.** The library rejects each byte at or above
`256 - 256 % n`. It maps each remaining byte to `byte % n`. Each symbol then has the same probability.
This is the same rule as upstream's `customRandom`. Upstream's `customAlphabet` uses a bit mask, then retry,
for these alphabets.

The library does not use the mask method of `customAlphabet` for these alphabets. In benchmarks, the mask
method was 29% to 38% slower on macOS and on Linux.

The library requests enough bytes for one round in almost all cases. If a round does not give enough
usable bytes, the library requests more.

## 4. Alphabets

**An alphabet is a validated `Alphabet` object.** `Alphabet.of(String)` checks the symbols one time. A
generator then cannot get a bad alphabet.

**An alphabet has 2 to 94 different printable ASCII characters (`!` to `~`).** JavaScript nanoid accepts
any characters. The port rejects them for these reasons:

- Control characters (newline, NUL, ESC) let an attacker split log lines and HTTP headers.
- Non-ASCII characters change to `%XX` sequences in URLs. Many keyboards cannot type them. Unicode
  normalization can change them, and then a stored ID does not match.
- JavaScript nanoid indexes the alphabet by UTF-16 unit, so emoji break into halves.

Printable ASCII does not make an ID safe in all contexts. `COOKIE_SAFE` and custom alphabets can contain
`"`, `'`, `<`, `;`, `%`, and `&`. The caller must encode IDs for HTML, SQL, and URLs.

**The constants are the upstream alphabets.** `URL_ALPHABET` is the nanoid default, in the same order. The
other nine constants come from nanoid-dictionary, with the same characters and order. The port does not
include `cookieUnsafe`, because upstream states that it is possibly not safe for servers.

## 5. ID length

**The default length is 21 characters for all alphabets**, the same as JavaScript nanoid. A Java generator
and a JavaScript generator then accept the IDs of each other. With `URL_ALPHABET`, 21 characters give 126
bits. With a smaller alphabet, 21 characters give less (approximately 70 bits for 10 digits).

**`Alphabet.strongSize()` gives the shortest length with at least 126 bits.** Use it for tokens with small
alphabets: `NanoId.of(NUMBERS, NUMBERS.strongSize())` gives 38 digits.

**The length of a generator does not change.** A generator means one type of ID, so `entropyBits()` is
always correct. `NanoId.randomNanoId(size)` gives the one-call form of `nanoid(size)`.

**The length is 1 to 1024.** JavaScript nanoid returns an empty string for length 0 and has no maximum. An
empty ID is always an error. A very large length is almost always a typing error.

**Short IDs are permitted.** A 6-digit code is correct if the system limits guesses. The library cannot
know this. `entropyBits()` gives the strength of each generator.

**`Alphabet.sizeFor(expectedIds, maxCollisionProbability)` gives the shortest length for a collision limit.**
It uses the union bound `p ≤ n(n−1) / (2N)`, which never gives a risk that is too low. It calculates with
exact arithmetic. Collisions are still possible, so a database must have a unique constraint.

All length calculations use exact integer arithmetic. They do not use floating point in a comparison.

## 6. Validation

**`isValid(text)` checks the shape of an ID.** It returns `true` only if the length is correct and each
character is in the alphabet. It returns `false` for `null`. It never throws an exception.

`isValid` screens input at an API boundary. One check sends junk, injection attempts, and missing values to
a 400 response. `isValid` does not prove that the system issued the ID. A database lookup does that.

## 7. Errors

**Bad input throws `IllegalArgumentException`.** The message names the parameter or the problem. The library
checks `null` first, then the other rules. No public method throws `NullPointerException`. One exception
type lets a caller use one `catch` for all bad input.

**A broken random source throws `RandomSourceException`.** If a caller's source gives no usable byte in
1,000 rounds, `generate()` stops. JavaScript nanoid has no limit and can loop forever. A loop that does not
stop holds a thread and gives no sign of the problem. An exception is visible in logs.
`RandomSourceException` extends `IllegalStateException`, so general handlers also catch it.

**An exception from the random source reaches the caller unchanged.** The library does not wrap it. The
library keeps no state between calls, so the next call works when the source works again. JavaScript nanoid
does the same.

## 8. Public API

**The public API has three types:** `NanoId`, `Alphabet`, and `RandomSourceException`. All other classes
are package-private. The module exports one package.

| JavaScript nanoid | java-nanoid |
|---|---|
| `nanoid()` | `NanoId.randomNanoId()` |
| `nanoid(size)` | `NanoId.randomNanoId(size)` |
| `customAlphabet(alphabet)` | `NanoId.of(alphabet)` |
| `customAlphabet(alphabet, size)` | `NanoId.of(alphabet, size)` |
| `customRandom(alphabet, size, random)` | `NanoId.of(alphabet, size, random)` |

- `NanoId` implements `Supplier<String>`. `get()` calls `generate()`.
- `Alphabet` compares by symbols. `NanoId` compares by identity, because two generators with the same
  alphabet and size can have different random sources.
- Neither type is `Serializable`. Serialization of a generator would copy its random source.
- `toString()` shows the alphabet and the size. It never shows random data.

The version starts at 0.1.0. The API can change before 1.0.0.

## 9. Tests

- Known answers come from an independent oracle (`docs/known-answers/oracle.py`) before the code exists.
  Nobody changes a known answer to make code pass.
- A second oracle runs upstream itself (`docs/known-answers/upstream/upstream.mjs`, pinned to nanoid 6.0.2
  and nanoid-dictionary 5.0.0). `UpstreamConformanceTest` checks the four properties of section 1 against its
  output. The owner runs it again only when the pinned versions change. CI does not need Node.
- An exact test sends each byte value from 0 to 255 through each alphabet size from 2 to 94. This test
  proves that the mapping has no bias.
- Chi-square tests check real output for bias by symbol, by position, and by pairs of positions. They use
  fixed seeds, so they give the same result each time. The limit is p = 0.001. Nobody raises a limit to
  make code pass.
- Property tests check general rules with many generated inputs and fixed seeds.
- Mutation testing (PIT) must detect 100% of mutants.
- A reflection test calls each public method with `null` in each reference parameter.
- If a test looks wrong, stop and ask the owner. Do not change the test.
