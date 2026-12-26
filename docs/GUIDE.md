# Guide

Details behind the [README](../README.md). The reasons for each choice are in [DESIGN.md](DESIGN.md).

## Choosing a length

`entropyBits()` tells you how strong a generator is. A rough guide:

| Use | Strength | Example |
|---|---|---|
| Tokens, API keys, opaque IDs | **126 bits or more** | `NanoId.of(Alphabet.URL_ALPHABET)`: 21 characters, or `of(a, a.strongSize())` for other alphabets |
| Short URLs and share links | enough to avoid collisions; use `sizeFor` | `NanoId.of(Alphabet.ALPHANUMERIC, 14)` |
| Confirmation codes | low (6 digits ≈ 20 bits): only with rate limits, lockouts and expiry | `NanoId.of(Alphabet.NUMBERS, 6)` |

Short IDs are allowed, because the library can't know whether you limit guessing. The 21-character default is
126 bits only with `URL_ALPHABET`; check `entropyBits()`, or use `strongSize()`.

**Short IDs that must not collide.** `sizeFor(expectedIds, maxCollisionProbability)` gives the shortest length
that keeps the chance of *any* collision among `expectedIds` IDs at or below the limit:

```java
int len = Alphabet.ALPHANUMERIC.sizeFor(1_000_000_000L, 1e-6);   // 14
NanoId links = NanoId.of(Alphabet.ALPHANUMERIC, len);
```

| IDs you expect | Max chance of any collision | `ALPHANUMERIC` / `URL_ALPHABET` | `NO_LOOKALIKES_SAFE` |
|---|---|---|---|
| 1 million | 1 in a million | 10 | 12 |
| 1 million | 1 in a billion | 12 | 14 |
| 100 million | 1 in a million | 13 | 14 |
| 1 billion | 1 in a million | 14 | 16 |
| 1 billion | 1 in a billion | 15 | 18 |

A collision is still possible, so keep a **unique constraint** in your database and retry on conflict. With
these lengths, retries almost never happen.

## Using IDs as tokens

The library generates tokens. Comparing and storing them is your code's job, and the JDK already has the tools.

```java
static final NanoId TOKENS = NanoId.of(Alphabet.URL_ALPHABET);   // 126 bits

// Compare in constant time. String.equals stops at the first mismatch, which leaks timing.
boolean ok = MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.US_ASCII), presented.getBytes(StandardCharsets.US_ASCII));

// Store a fingerprint, not the token, so a database leak doesn't hand out working tokens.
String fingerprint = HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
```

**Short codes need HMAC, not plain SHA-256.** A 6-digit code has only a million possibilities, so anyone with
the database can hash them all. Use a server-side key:

```java
Mac mac = Mac.getInstance("HmacSHA256");
mac.init(new SecretKeySpec(serverKey, "HmacSHA256"));
String fingerprint = HexFormat.of().formatHex(mac.doFinal(code.getBytes(StandardCharsets.US_ASCII)));
```

`isValid` compares nothing secret, so it's safe to call on tokens.

## Why not `SecureRandom` and Base64?

For a plain URL-safe token, the JDK alone is enough:

```java
byte[] bytes = new byte[16];
new SecureRandom().nextBytes(bytes);
String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);   // 22 characters, 128 bits
```

If that is all you need, use it. java-nanoid adds these things:

- **Any alphabet, without bias.** Base64 gives only its own 64 characters. For digits, no look-alikes, or your
  own set, a hand-written `byte % n` makes some characters more likely than others. java-nanoid gives every
  character the same chance, for any alphabet of 2 to 94 characters.
- **Validation.** `isValid` checks the length and characters of untrusted input before you look it up.
- **Sizing.** `entropyBits()`, `strongSize()`, and `sizeFor()` tell you how long an ID must be.
- **A default source that JVM flags don't change.** `new SecureRandom()` depends on the `java.security.egd`
  setting. Some Dockerfiles set `-Djava.security.egd=file:/dev/./urandom`, and with that setting
  `new SecureRandom()` gives DRBG, not NativePRNG. DRBG is secure, but AWS says it doesn't guarantee unique values after a snapshot restore
  (see [below](#aws-lambda-snapstart-and-other-jvm-snapshots)). java-nanoid asks for NativePRNG by name.
- **Errors for bad input.** A size of 0, a duplicate character, or a broken random source throws an exception
  that names the problem.

## Sharing IDs with JavaScript

IDs are plain text from the same alphabets with the same default length (21), so a Java generator and a
JavaScript one accept each other's IDs. `NanoId.of(Alphabet.ALPHANUMERIC).isValid(id)` is true for an ID made by
`customAlphabet(alphanumeric)()` in JavaScript. If you use `strongSize()` or another length on one side, use the
same length on the other.

The same random bytes don't give the same ID in both libraries. Nobody should rely on that anyway.

## Errors

Every bad argument throws `IllegalArgumentException` with a message naming the parameter or the problem, so
one `catch` covers them all. No public method throws `NullPointerException`.

| Call | Result |
|---|---|
| `isValid(null)` | `false`, never throws |
| `NanoId.of(null)`, `NanoId.of(null, size)` | "alphabet must not be null" |
| `NanoId.of(alphabet, size, null)` | "random must not be null" |
| `Alphabet.of(null)` | "alphabet must not be null" |
| `NanoId.of(alphabet, 0)` | "size must be from 1 to 1024, but was 0" |
| `Alphabet.of("aab")` | "alphabet symbol 'a' (U+0061) at index 1 duplicates index 0" |
| `Alphabet.of("a b")` | "alphabet symbol U+0020 at index 1 is not printable ASCII ('!' to '~')" |
| `sizeFor(0, 0.5)` | "expectedIds must be at least 1, but was 0" |

One failure isn't bad input: if a `SecureRandom` you supplied returns only unusable bytes for 1,000 rounds,
`generate()` throws `RandomSourceException` (an `IllegalStateException`) instead of looping forever. The
default source can't realistically trigger it.

## AWS Lambda SnapStart and other JVM snapshots

Lambda SnapStart, CRaC (including Spring Boot's checkpoint/restore support), and container or VM
checkpointing freeze a running JVM and start many copies from the same image. Any random-number state
or stored random bytes are copied too, so the copies can hand out **the same IDs**.

What java-nanoid does about it:

- **The default source is snapshot-safe on AWS Lambda SnapStart.** `randomNanoId()`, `NanoId.of(alphabet)`
  and `NanoId.of(alphabet, size)` share one `SecureRandom` that asks for `NativePRNG` by name. AWS lists
  `new SecureRandom()`, which uses NativePRNG, among the generators that stay unique after a SnapStart restore
  ([AWS: Handling uniqueness with Lambda SnapStart](https://docs.aws.amazon.com/lambda/latest/dg/snapstart-uniqueness.html)).
- **No random bytes are kept between calls.** Every `generate()` draws fresh bytes (JavaScript nanoid
  pools pre-generated characters between calls; this library deliberately doesn't).

What you need to do:

- **Generate IDs inside the handler, not during init or priming.** An ID created before the snapshot
  exists in every copy.
- **If you pass your own `SecureRandom`** (`NanoId.of(alphabet, size, random)`), snapshot safety is your
  responsibility. AWS says DRBG and SHA1PRNG **don't guarantee** unique values after a SnapStart restore.
- **On Windows, or where the SUN provider is removed** (some FIPS configurations), NativePRNG doesn't exist,
  and the default falls back to the JVM's default `SecureRandom` (usually DRBG), so the guarantee above
  doesn't hold there.
- **CRaC and other snapshot tools are not verified.** This library makes no claim beyond AWS's documentation
  for Lambda SnapStart.

The cost of this safety: all NativePRNG instances in a JVM share one source, and every call takes its two
locks, one after the other. So a single JVM tops out at
roughly **3.5–4 million IDs per second** no matter how many cores it has (measured on an Apple M2 Pro and
in 6-vCPU Linux Docker; `benchmarks/`). With **thousands of virtual threads** generating at the same moment,
handing those locks from thread to thread drops it to about **0.3 million IDs per second** on Linux. With
default settings, `UUID.randomUUID()` also uses NativePRNG, so it shares these locks and limits.

## Performance

Measured with JMH 1.37 on JDK 25.0.5.1 (Temurin), `randomNanoId()` against `UUID.randomUUID().toString()`,
one thread, with JMH's 99.9% error margins. Full results and the scripts that produced them are in [`benchmarks/`](../benchmarks/).

| Machine | `randomNanoId()` | `UUID.randomUUID().toString()` |
|---|---|---|
| Apple M2 Pro (6P + 4E cores), macOS, on AC power | 4.34 ± 0.55 M IDs/s (≈ 230 ns) | 5.39 ± 0.63 M IDs/s |
| Same machine, Docker `eclipse-temurin:25-jdk`, 6 vCPU, Linux arm64 | 3.86 ± 0.34 M IDs/s (≈ 260 ns) | 6.09 ± 0.41 M IDs/s |

Both are limited by the shared default source, so more threads don't add throughput (see the snapshot section above).
If you need more and don't run on snapshot platforms, give each thread or service its own
`SecureRandom.getInstance("DRBG")` through `NanoId.of(alphabet, size, random)`: in the same benchmarks that
reached 15–23 M IDs/s across 6–10 threads.

These numbers come from one machine. Measure on your own hardware before relying on them.

## Using it with Spring

No framework support is needed. Make one generator per kind of token and inject it.

```java
@Configuration
class TokenConfig {
    @Bean
    NanoId inviteTokens() {
        return NanoId.of(Alphabet.URL_ALPHABET);
    }
}
```
