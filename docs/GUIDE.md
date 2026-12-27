# Guide

This guide gives the details behind the [README](../README.md).

- The reasons for each choice are in [DESIGN.md](DESIGN.md).
- The security guarantees are in [SECURITY-MODEL.md](SECURITY-MODEL.md).

## Choose a length

`entropyBits()` tells you the strength of a generator. Use this table as a guide:

| Use | Strength | Example |
|---|---|---|
| Tokens, API keys, IDs that reveal nothing (such as a time or a counter) | 126 bits or more | `NanoId.of(Alphabet.URL_ALPHABET)` (21 characters). For other alphabets, use `NanoId.of(a, a.strongSize())`. |
| Short URLs and share links | Enough to prevent collisions (two IDs that are the same). Use `sizeFor`. | `NanoId.of(Alphabet.ALPHANUMERIC, 14)` |
| Confirmation codes | Low. 6 digits give about 20 bits. Use only with rate limits, lockouts, and expiry. | `NanoId.of(Alphabet.NUMBERS, 6)` |

About short IDs:

- The library accepts short IDs. It cannot know if you limit how many guesses an attacker gets.
- The 21-character default gives 126 bits only with `URL_ALPHABET`.
- For other alphabets, check `entropyBits()` or use `strongSize()`.

### Short IDs that must not collide

- `sizeFor(expectedIds, maxCollisionProbability)` gives the shortest length for your collision limit.
- The limit applies to the chance of any collision among all `expectedIds` IDs.

```java
int len = Alphabet.ALPHANUMERIC.sizeFor(1_000_000_000L, 1e-6);   // 14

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
- The chance of a retry is at most the chance in the table.

## Use IDs as tokens

The library makes tokens. Your code stores and checks them with standard JDK classes:

- Store a SHA-256 fingerprint, not the token. If your database leaks, the fingerprints do not work as tokens.
- To check a token, calculate the fingerprint of the presented token and look it up.

```java
static final NanoId TOKENS = NanoId.of(Alphabet.URL_ALPHABET); // 126 bits

static String fingerprint(String token) throws NoSuchAlgorithmException {
    return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
}

// Issue: give the token to the user, and store only fingerprint(token).
// Check: if TOKENS.isValid(presented), look up fingerprint(presented).
```

If you compare a secret in memory, use `MessageDigest.isEqual`, not `String.equals`. `String.equals` stops at the first different character, so its time tells an attacker how much matched.

### Short codes need a keyed hash

- A 6-digit code has only one million possible values.
- A person with a copy of the database can hash all of them and find the codes.
- Plain SHA-256 does not stop this. Use a keyed hash (HMAC-SHA256) with a key that stays on the server.

```java
Mac mac = Mac.getInstance("HmacSHA256");
mac.init(new SecretKeySpec(serverKey, "HmacSHA256"));
String fingerprint = HexFormat.of().formatHex(mac.doFinal(code.getBytes(StandardCharsets.US_ASCII)));
```

`isValid` checks only the length and the characters. It tells an attacker nothing about which tokens are real. Call it before the lookup.

## Why not `SecureRandom` and Base64?

For a plain URL-safe token, the JDK is sufficient:

```java
byte[] bytes = new byte[16];
new SecureRandom().nextBytes(bytes);
String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes); // 22 characters, 128 bits
```

If that is all you need, use it. java-nanoid adds these features:

- **Any alphabet, with no bias.**
  - Base64 gives only its own 64 characters.
  - For other sets, a hand-written `byte % n` makes some characters more likely than others. With 10 digits, `byte % 10` makes 0 to 5 about 4% more likely than 6 to 9, because 256 is not a multiple of 10.
  - java-nanoid gives each character the same chance, for any alphabet of 2 to 94 characters.
- **Validation.** `isValid` checks the length and characters of untrusted input before you look it up.
- **Sizing.** `entropyBits()`, `strongSize()`, and `sizeFor()` tell you the necessary length.
- **A default source that JVM flags do not change.**
  - `new SecureRandom()` depends on the `java.security.egd` setting.
  - Some Dockerfiles set `-Djava.security.egd=file:/dev/./urandom`.
  - With that setting, `new SecureRandom()` gives the JDK `DRBG` algorithm (deterministic random bit generator), not `NativePRNG`.
  - AWS documentation says that `DRBG` values are not guaranteed unique after a Lambda SnapStart restore. See [JVM snapshots](#jvm-snapshots).
  - java-nanoid requests `NativePRNG` by name, for any `java.security.egd` value.
- **Errors for bad input.** A size of 0 or a duplicate character throws an exception. The message names the problem.

## Share IDs with JavaScript

- Both libraries use the same alphabets and the same default length (21).
- `isValid` accepts IDs from a JavaScript generator with the same alphabet and length.
- Example: `NanoId.of(Alphabet.ALPHANUMERIC).isValid(id)` returns `true` for an ID from `customAlphabet(alphanumeric)()` in JavaScript.
- If you use `strongSize()` or a different length on one side, use the same length on the other side.
- The same random bytes do not give the same ID in both libraries.

## Errors

- Each bad argument throws `IllegalArgumentException`.
- The message names the parameter or the problem.
- One `catch` covers all bad input.
- No public method throws `NullPointerException`, unless a `SecureRandom` that you supply throws one.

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

- This error comes from the random source, not from your arguments.
- A `SecureRandom` that you supply can return only bytes that the library rejects to keep the result fair.
- For alphabet sizes that are not a power of two, `generate()` throws `RandomSourceException` after 1,000 requests for bytes in a row that give no usable byte. It does not loop forever.
- For alphabets of 2, 4, 8, 16, 32, or 64 characters, every byte is usable. The library cannot detect a broken source there. For example, a source that gives only `0xFF` makes `999999999999999999999` with `URL_ALPHABET`.
- `RandomSourceException` extends `IllegalStateException`.
- The default source would need to return only rejected bytes for 1,000 requests in a row.

## JVM snapshots

These tools freeze a running JVM and start many copies from the same image:

- AWS Lambda SnapStart.
- Coordinated Restore at Checkpoint (CRaC), which includes the Spring Boot checkpoint and restore support.
- Container or virtual machine checkpoints.

Each copy gets the same memory, including random-number state and any stored random bytes. Then the copies can make the same IDs.

### What we tested

- Nothing. We have not run this library on any snapshot platform.
- We make no claim that IDs stay unique after a restore.

### What the library does

- It keeps no random bytes between calls. Each `generate()` gets new bytes into a local array.
- JavaScript nanoid keeps a pool of characters between calls. This library does not.
- The default source requests `NativePRNG` by name.
  - AWS documentation lists `new SecureRandom()` with `NativePRNG` as unique after a SnapStart restore, for Lambda managed runtimes. See [AWS: Handling uniqueness with Lambda SnapStart](https://docs.aws.amazon.com/lambda/latest/dg/snapstart-uniqueness.html).
  - That is a statement by AWS, not by this project.
  - `NativePRNG` keeps its own buffer of bytes from `/dev/urandom`. We have not tested its behavior after a restore.

### What you must do

- If IDs must stay unique after a restore, test that on your platform.
- Make IDs after the restore, not during init or priming (code that runs before the snapshot to warm up the JVM). An ID made before the snapshot is in every copy.
- If you supply your own `SecureRandom`, check its behavior after a restore. AWS documentation says that the `DRBG` and `SHA1PRNG` algorithms are not guaranteed unique after a SnapStart restore.
- `NativePRNG` does not exist in these cases:
  - On Windows.
  - Without the SUN provider (the JDK security provider that supplies `NativePRNG`).
  - When the JVM cannot read `/dev/random` and `/dev/urandom`.
- Then the default source uses the JVM default `SecureRandom`, usually `DRBG`.
- The library does not tell you about this change.

### The cost of the shared default source

- All `NativePRNG` instances in a JVM share one buffer of bytes from `/dev/urandom`.
- Each call takes two locks, one after the other.
- On the test machines, one JVM made about 3.5 to 4.3 million IDs per second. More threads did not increase this.
- Test machines: Apple M2 Pro (10 cores), and 6-vCPU Linux in Docker. We did not test more cores. See `benchmarks/`.
- With 10,000 virtual threads at the same time, Linux made about 0.3 million IDs per second and macOS about 1.0 million. We did not profile the cause.
- With default settings, `UUID.randomUUID()` also uses `NativePRNG` and takes the same locks. We did not measure UUID with many threads.

## Performance

Test setup:

- JMH 1.37 on JDK 25.0.5.1 (Temurin).
- `randomNanoId()` against `UUID.randomUUID().toString()`.
- One thread.
- The ± values are 99.9% confidence intervals from the benchmark tool (JMH).
- The full results and scripts are in [`benchmarks/`](../benchmarks/).
- The benchmarks ran on an earlier version of the code (December 2026). The code changed after that. We have not run them again.

| Machine | `randomNanoId()` | `UUID.randomUUID().toString()` |
|---|---|---|
| Apple M2 Pro (6 performance and 4 efficiency cores), macOS, on AC power | 4.34 ± 0.55 M IDs/s (about 230 ns) | 5.39 ± 0.63 M IDs/s |
| Same machine, Docker `eclipse-temurin:25-jdk`, 6 vCPU, Linux arm64 | 3.86 ± 0.34 M IDs/s (about 260 ns) | 6.09 ± 0.41 M IDs/s |

- Both use the shared default source. In the benchmark with many threads, more threads did not add throughput for `randomNanoId()`.
- For more speed, give each platform thread its own generator with a `DRBG` source: `ThreadLocal.withInitial(() -> NanoId.of(alphabet, size, SecureRandom.getInstance("DRBG")))`. Handle the checked exception inside the lambda.
- Use `DRBG`, not `NativePRNG`. All `NativePRNG` instances share one buffer and its locks.
- Do not do this with virtual threads. Each virtual thread has its own `ThreadLocal` value, so each task makes and seeds a new `DRBG`.
- In the same benchmarks, this gave 15 to 23 M IDs/s with 6 to 10 threads.
- AWS documentation says that `DRBG` is not guaranteed unique after a SnapStart restore. See [JVM snapshots](#jvm-snapshots).
- These numbers come from one machine. Measure on your own hardware.

## Use it with Spring

- There is no Spring module. A plain `@Bean` method works.
- Make one generator bean for each type of token.
- With more than one `NanoId` bean, inject by name with `@Qualifier`. Otherwise Spring cannot choose and fails at startup.

```java
@Configuration
class TokenConfig {
    @Bean
    NanoId inviteTokens() {
        return NanoId.of(Alphabet.URL_ALPHABET);
    }

    @Bean
    NanoId confirmationCodes() {
        return NanoId.of(Alphabet.NUMBERS, 6);
    }
}

@Service
class InviteService {
    private final NanoId inviteTokens;

    InviteService(@Qualifier("inviteTokens") NanoId inviteTokens) {
        this.inviteTokens = inviteTokens;
    }
}
```
