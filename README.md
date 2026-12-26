# java-nanoid

Secure, URL-friendly random IDs for Java 25+. A port of
[nanoid](https://github.com/ai/nanoid) by Andrey Sitnik, built for tokens,
opaque IDs, and short URLs.

```java
String id = NanoId.randomNanoId();   // "7s-WuervzXploCW7guStt": 21 characters, 126 bits
```

- **Secure.** Every ID comes from `SecureRandom`. There is no "fast but predictable" mode.
- **Unbiased.** Every symbol is equally likely, for any alphabet size (tested with chi-square).
- **Small.** Three public types, no runtime dependencies, and a few hundred lines of code.
- **Strict.** Bad input fails at once with `IllegalArgumentException` naming the problem. A broken random
  source fails with `RandomSourceException` instead of hanging.

**Use it for** API tokens, session and invite tokens, public IDs in URLs, and short links.
**Don't use it for database or JPA entity IDs.** Random keys land all over an index, which slows inserts at
scale. Use a time-ordered ID instead: UUIDv7, [TSID](https://github.com/vladmihalcea/hypersistence-tsid), or
MongoDB's ObjectId.

> **Status:** 0.1.0, unreleased and not yet published. The API may change before 1.0.0.

## Requirements and installation

Java 25 or later. No runtime dependencies.

The library isn't on Maven Central yet. Build it and install it locally:

```sh
./mvnw install
```

```xml
<dependency>
    <groupId>io.github.ajaygodbole7</groupId>
    <artifactId>java-nanoid</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

The module name is `io.github.ajaygodbole7.jnanoid`.

## Quick start

There are three levels. Pick the simplest one that works.

```java
// 1. One-liner, like nanoid() and nanoid(10): URL-safe alphabet, 21 characters (126 bits) by default.
String id = NanoId.randomNanoId();
String shortId = NanoId.randomNanoId(10);

// 2. A generator for your alphabet, like customAlphabet(alphabet): 21 characters.
NanoId inviteCodes = NanoId.of(Alphabet.NO_LOOKALIKES_SAFE);
String invite = inviteCodes.generate();

// 3. A generator with an explicit length, and optionally your own SecureRandom (like customRandom).
NanoId shortCodes = NanoId.of(Alphabet.ALPHANUMERIC, 8);
NanoId fipsIds = NanoId.of(Alphabet.URL_ALPHABET, 21, myFipsSecureRandom);
```

21 characters is 126 bits only with the 64-symbol URL alphabet. Smaller alphabets give less (21 digits is about
70 bits). For tokens, ask for the length that gives at least 126 bits:

```java
NanoId tokens = NanoId.of(Alphabet.NUMBERS, Alphabet.NUMBERS.strongSize());   // 38 digits
```

> **FIPS:** pass your certified `SecureRandom` with level 3. Don't use `randomNanoId()` or the other
> factories, which ask for `NativePRNG` by name. See [docs/SECURITY-MODEL.md](docs/SECURITY-MODEL.md#fips).

A `NanoId` is immutable and thread-safe. Create it once, keep it in a `static final` field or a bean, and
share it. It also works as a `Supplier<String>`:

```java
List<String> batch = Stream.generate(inviteCodes).limit(100).toList();
```

Check untrusted input before you look it up:

```java
if (!inviteCodes.isValid(input)) {   // null, wrong length, or a character outside the alphabet
    return badRequest();             // 400; a well-formed ID that doesn't exist is a 404 from your database
}
```

`isValid` checks the shape only. It doesn't prove that you issued the ID.

## Alphabets

`URL_ALPHABET` is nanoid's own default. The other nine are the
[nanoid-dictionary](https://github.com/CyberAP/nanoid-dictionary) alphabets. All keep upstream's characters and
order. Every generator defaults to 21 characters, as in JavaScript; `strongSize()` is the shortest length that
gives at least 126 bits.

| Constant | Symbols | Bits at 21 characters | `strongSize()` | Example (21 characters) |
|---|---|---|---|---|
| `URL_ALPHABET` | 64: `A–Z a–z 0–9 _ -` | 126.0 | 21 | `hgk9WRGpSZNBRZZ1x29JD` |
| `ALPHANUMERIC` | 62: `0–9 a–z A–Z` | 125.0 | 22 | `RIgHRYKyvHGrTgU2Qr9QU` |
| `NO_LOOKALIKES` | 49: no `1 l I 0 O o u v 5 S s 2 Z` | 117.9 | 23 | `drxFPVHVV9LVktHrUGB7V` |
| `NO_LOOKALIKES_SAFE` | 36: also no vowels and a few more | 108.6 | 25 | `qfBcgdLmjMDpnfFMG7tWp` |
| `UPPERCASE` / `LOWERCASE` | 26 | 98.7 | 27 | `RURMLDCLZYXYQSMLZJVXG` |
| `HEXADECIMAL_LOWERCASE` / `_UPPERCASE` | 16 | 84.0 | 32 | `c300ea28a9ae17e775b61` |
| `NUMBERS` | 10 | 69.8 | 38 | `943606443180585899130` |
| `COOKIE_SAFE` | 77: alphanumerics and ``!#$%&'*+-.^_`\|~`` | 131.6 | 21 | `tvAEJhhF6DM2eIzbbfRP$` |

- `NO_LOOKALIKES` suits IDs that people or AI agents copy by hand.
- `NO_LOOKALIKES_SAFE` makes accidental words in customer-facing codes less likely, but doesn't prevent them.
- `COOKIE_SAFE` contains `'`, `&` and `%`. Encode it for HTML, SQL or URLs like any other text. `URL_ALPHABET`
  needs no encoding in URLs, headers or JSON.

Your own alphabet: `Alphabet.of("0123456789ABCDEFGHJKMNPQRSTVWXYZ")`. It must have 2 to 94 distinct printable
ASCII characters (`!` to `~`). Spaces, control characters and non-ASCII are rejected, and the error names the
character and its position.

## Differences from JavaScript nanoid

Each one is deliberate. The reasons are in [docs/DESIGN.md](docs/DESIGN.md).
[docs/UPSTREAM.md](docs/UPSTREAM.md) checks every upstream export and test.

| JavaScript nanoid | java-nanoid | Why |
|---|---|---|
| `nanoid/non-secure` build | none; always `SecureRandom` | an insecure option eventually gets used for tokens |
| any characters, up to 256 symbols | printable ASCII only, 2–94 distinct symbols | no invisible or accented characters in IDs |
| size 0 gives `""`; no upper limit | size 1–1024 | an empty or multi-gigabyte ID is always a bug |
| `customAlphabet(a, size)` returns a function that takes a size per call | a generator's size is fixed; `randomNanoId(size)` takes one | `entropyBits()` stays true for a generator |
| pools pre-generated characters between calls | fresh bytes on every call | a pool is cloned by JVM snapshots |
| `cookieUnsafe` dictionary | not ported | upstream warns it isn't for servers |
| `random(bytes)` and the `nanoid` command-line tool | not ported | the JDK has `SecureRandom.nextBytes`; a library jar has no command line |
| rejection loop has no bound | `RandomSourceException` after 1,000 empty rounds | a broken source must fail, not hang |
| no validator | `isValid` | screen untrusted input at the edge |
| links to an external calculator | `Alphabet.sizeFor` | size short IDs in code |
| `nanoid()`, `customAlphabet`, `customRandom` | `randomNanoId()`, `NanoId.of(...)` | Java naming |
| uses random bytes in its own order | uses them in a different order, so the same bytes give a different ID | IDs are random, so no one needs both libraries to make the same ID |

## Security

- The default source is snapshot-safe on [AWS Lambda SnapStart](https://docs.aws.amazon.com/lambda/latest/dg/snapstart-uniqueness.html). Generate IDs inside the
  handler, not during init. [Details](docs/GUIDE.md#aws-lambda-snapstart-and-other-jvm-snapshots).
- [docs/SECURITY-MODEL.md](docs/SECURITY-MODEL.md): what the library guarantees, and what it doesn't.
- [SECURITY.md](SECURITY.md): how to report a vulnerability.

## More

[docs/GUIDE.md](docs/GUIDE.md) covers choosing a length (`sizeFor`), using IDs as tokens, when the JDK alone is
enough, sharing IDs with JavaScript, the error rules, JVM snapshots, and measured performance.

## Build

```sh
./mvnw verify          # tests, compiler strictness, Error Prone, formatting
./mvnw -Ppit verify    # plus mutation testing (100% required)
./mvnw spotless:apply  # fix formatting
```

## Credits and license

MIT. Based on [nanoid](https://github.com/ai/nanoid) by Andrey Sitnik. The alphabets come from
[nanoid-dictionary](https://github.com/CyberAP/nanoid-dictionary) by Stanislav Lashmanov. See [LICENSE](LICENSE).
