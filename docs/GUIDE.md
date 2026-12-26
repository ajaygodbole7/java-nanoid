# Guide

This guide gives the details behind the [README](../README.md).

- The reasons for each choice are in [DESIGN.md](DESIGN.md).
- The security guarantees are in [SECURITY-MODEL.md](SECURITY-MODEL.md).

## Choose a length

`entropyBits()` tells you the strength of a generator. Use this table as a guide:

| Use | Strength | Example |
|---|---|---|
| Tokens, API keys, opaque IDs | 126 bits or more | `NanoId.of(Alphabet.URL_ALPHABET)` (21 characters). For other alphabets, use `NanoId.of(a, a.strongSize())`. |
| Short URLs and share links | Enough to prevent collisions. Use `sizeFor`. | `NanoId.of(Alphabet.ALPHANUMERIC, 14)` |
| Confirmation codes | Low. 6 digits give about 20 bits. Use only with rate limits, lockouts, and expiry. | `NanoId.of(Alphabet.NUMBERS, 6)` |

About short IDs:

- The library accepts short IDs. It cannot know if you limit guesses.
- The 21-character default gives 126 bits only with `URL_ALPHABET`.
- For other alphabets, check `entropyBits()` or use `strongSize()`.

### Short IDs that must not collide

- `sizeFor(expectedIds, maxCollisionProbability)` gives the shortest length for your collision limit.
- The limit applies to the chance of any collision among all `expectedIds` IDs.

```java
int len = Alphabet.ALPHANUMERIC.sizeFor(1_000_000_000L, 1e-6);
System.out.println(len);
// 14

NanoId links = NanoId.of(Alphabet.ALPHANUMERIC, len);
```

| IDs you expect | Maximum chance of any collision | `ALPHANUMERIC` or `URL_ALPHABET` | `NO_LOOKALIKES_SAFE` |
|---|---|---|---|
| 1 million | 1 in a million | 10 | 12 |
| 1 million | 1 in a billion | 12 | 14 |
| 100 million | 1 in a million | 13 | 14 |
| 1 billion | 1 in a million | 14 | 16 |
| 1 billion | 1 in a billion | 15 | 18 |

- A collision is still possible.
- Keep a unique constraint in your database. Retry when it rejects an insert.
- With these lengths, retries almost never occur.

## Use IDs as tokens

- The library makes tokens.
- Your code compares and stores them.
- The JDK has the tools for both tasks.

```java
static final NanoId TOKENS = NanoId.of(Alphabet.URL_ALPHABET); // 126 bits

// Compare in constant time.
// String.equals stops at the first different character. The time it takes tells an attacker how much matched.
boolean ok = MessageDigest.isEqual(
        expected.getBytes(StandardCharsets.US_ASCII), presented.getBytes(StandardCharsets.US_ASCII));

// Store a fingerprint, not the token.
// If your database leaks, the fingerprints do not work as tokens.
String fingerprint = HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
```

### Short codes need HMAC

- A 6-digit code has only one million possible values.
- A person with a copy of the database can hash all of them and find the codes.
- Plain SHA-256 does not stop this. Use HMAC with a key that stays on the server.

```java
Mac mac = Mac.getInstance("HmacSHA256");
mac.init(new SecretKeySpec(serverKey, "HmacSHA256"));
String fingerprint = HexFormat.of().formatHex(mac.doFinal(code.getBytes(StandardCharsets.US_ASCII)));
```

`isValid` does not compare secrets. You can call it on tokens.

## Why not `SecureRandom` and Base64?

For a plain URL-safe token, the JDK is sufficient:

```java
byte[] bytes = new byte[16];
new SecureRandom().nextBytes(bytes);
String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
// 22 characters, 128 bits
```

If that is all you need, use it. java-nanoid adds these features:

- **Any alphabet, with no bias.**
  - Base64 gives only its own 64 characters.
  - For other sets, a hand-written `byte % n` makes some characters more likely than others.
  - java-nanoid gives each character the same chance, for any alphabet of 2 to 94 characters.
- **Validation.** `isValid` checks the length and characters of untrusted input before you look it up.
- **Sizing.** `entropyBits()`, `strongSize()`, and `sizeFor()` tell you the necessary length.
- **A default source that JVM flags do not change.**
  - `new SecureRandom()` depends on the `java.security.egd` setting.
  - Some Dockerfiles set `-Djava.security.egd=file:/dev/./urandom`.
  - With that setting, `new SecureRandom()` gives DRBG, not NativePRNG.
  - DRBG is secure. But AWS does not guarantee unique DRBG values after a snapshot restore. See [AWS Lambda SnapStart](#aws-lambda-snapstart-and-other-jvm-snapshots).
  - java-nanoid requests NativePRNG by name.
- **Errors for bad input.** A size of 0, a duplicate character, or a broken random source throws an exception. The message names the problem.

## Share IDs with JavaScript

- Both libraries use the same alphabets and the same default length (21).
- A Java generator accepts IDs from a JavaScript generator, and the opposite.
- Example: `NanoId.of(Alphabet.ALPHANUMERIC).isValid(id)` returns `true` for an ID from `customAlphabet(alphanumeric)()` in JavaScript.
- If you use `strongSize()` or a different length on one side, use the same length on the other side.
- The same random bytes do not give the same ID in both libraries. Do not rely on that.

## Errors

- Each bad argument throws `IllegalArgumentException`.
- The message names the parameter or the problem.
- One `catch` covers all bad input.
- No public method throws `NullPointerException`.

| Call | Result |
|---|---|
| `isValid(null)` | `false`. It never throws. |
| `NanoId.of(null)`, `NanoId.of(null, size)` | "alphabet must not be null" |
| `NanoId.of(alphabet, size, null)` | "random must not be null" |
| `Alphabet.of(null)` | "alphabet must not be null" |
| `NanoId.of(alphabet, 0)` | "size must be from 1 to 1024, but was 0" |
| `Alphabet.of("aab")` | "alphabet symbol 'a' (U+0061) at index 1 duplicates index 0" |
| `Alphabet.of("a b")` | "alphabet symbol U+0020 at index 1 is not printable ASCII ('!' to '~')" |
| `sizeFor(0, 0.5)` | "expectedIds must be at least 1, but was 0" |

### A broken random source

- This failure is not bad input.
- A `SecureRandom` that you supply can return only bytes that the library cannot use.
- After 1,000 such rounds, `generate()` throws `RandomSourceException`. It does not loop forever.
- `RandomSourceException` extends `IllegalStateException`.
- The default source cannot realistically cause this error.

## AWS Lambda SnapStart and other JVM snapshots

These tools freeze a running JVM and start many copies from the same image:

- Lambda SnapStart.
- CRaC, which includes the Spring Boot checkpoint and restore support.
- Container or VM checkpoints.

The copies also get the random-number state and any stored random bytes. Then the copies can make the same IDs.

### What java-nanoid does

- **The default source is safe on AWS Lambda SnapStart.**
  - `randomNanoId()`, `NanoId.of(alphabet)`, and `NanoId.of(alphabet, size)` share one `SecureRandom`.
  - That `SecureRandom` requests `NativePRNG` by name.
  - AWS lists `new SecureRandom()` with NativePRNG as unique after a SnapStart restore. See [AWS: Handling uniqueness with Lambda SnapStart](https://docs.aws.amazon.com/lambda/latest/dg/snapstart-uniqueness.html).
- **The library keeps no random bytes between calls.**
  - Each `generate()` gets new bytes.
  - JavaScript nanoid keeps a pool of characters between calls. This library does not.

### What you must do

- **Make IDs inside the handler, not during init or priming.** An ID made before the snapshot is in every copy.
- **If you supply your own `SecureRandom`, you own snapshot safety.** AWS does not guarantee unique values from DRBG or SHA1PRNG after a SnapStart restore.
- **On Windows, or without the SUN provider, the guarantee does not apply.**
  - NativePRNG does not exist there. Some FIPS configurations remove the SUN provider.
  - The default then uses the JVM default `SecureRandom`, usually DRBG.
- **CRaC and other snapshot tools are not tested.** The only claim is the AWS documentation for Lambda SnapStart.

### The cost

- All NativePRNG instances in a JVM share one source.
- Each call takes two locks, one after the other.
- One JVM makes at most about 3.5 to 4 million IDs per second. More cores do not help.
- Test machines: Apple M2 Pro, and 6-vCPU Linux in Docker. See `benchmarks/`.
- With thousands of virtual threads at the same time, Linux makes about 0.3 million IDs per second. The locks move from thread to thread.
- With default settings, `UUID.randomUUID()` also uses NativePRNG. It has the same locks and limits.

## Performance

Test setup:

- JMH 1.37 on JDK 25.0.5.1 (Temurin).
- `randomNanoId()` against `UUID.randomUUID().toString()`.
- One thread.
- Error margins are the JMH 99.9% values.
- The full results and scripts are in [`benchmarks/`](../benchmarks/).

| Machine | `randomNanoId()` | `UUID.randomUUID().toString()` |
|---|---|---|
| Apple M2 Pro (6P + 4E cores), macOS, on AC power | 4.34 ± 0.55 M IDs/s (about 230 ns) | 5.39 ± 0.63 M IDs/s |
| Same machine, Docker `eclipse-temurin:25-jdk`, 6 vCPU, Linux arm64 | 3.86 ± 0.34 M IDs/s (about 260 ns) | 6.09 ± 0.41 M IDs/s |

- The shared default source limits both. More threads do not add throughput.
- For more speed, give each thread its own `SecureRandom.getInstance("DRBG")` through `NanoId.of(alphabet, size, random)`.
- In the same benchmarks, this gave 15 to 23 M IDs/s with 6 to 10 threads.
- Do not do this on snapshot platforms. See [the snapshot section](#aws-lambda-snapstart-and-other-jvm-snapshots).
- These numbers come from one machine. Measure on your own hardware.

## Use it with Spring

- You do not need framework support.
- Make one generator for each type of token.
- Inject it as a bean.

```java
@Configuration
class TokenConfig {
    @Bean
    NanoId inviteTokens() {
        return NanoId.of(Alphabet.URL_ALPHABET);
    }
}
```
