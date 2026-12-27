# java-nanoid

Secure, URL-friendly random IDs for Java 25 and later.

- This library is a Java port of [nanoid](https://github.com/ai/nanoid) by Andrey Sitnik.
- Use it for tokens, opaque IDs, and short URLs.

```java
String id = NanoId.randomNanoId();
// "ANt12Wvwo7UOfJ-7240Nj"  (21 characters, 126 bits)
```

The IDs in the examples on this page are random. Your output is different.

## Features

- **Secure.** Every ID comes from `SecureRandom`. There is no fast, predictable mode.
- **No bias.** Each symbol has the same probability, for any alphabet size. Chi-square tests check this.
- **Small.** Three public types and no runtime dependencies.
- **Strict.** Bad input throws `IllegalArgumentException`. The message names the problem.
- **No hangs.** For alphabet sizes that are not a power of two, a random source that gives only unusable bytes throws `RandomSourceException`. The library does not loop forever.

## When to use it

Use it for:

- API tokens.
- Session tokens and invite tokens.
- Public IDs in URLs.
- Short links.

Do not use it for database keys or JPA entity IDs:

- Random keys go to random positions in an index. This makes inserts slow at scale.
- Use a time-ordered ID: UUIDv7, [TSID](https://github.com/vladmihalcea/hypersistence-tsid), or MongoDB ObjectId.
- For a public ID, keep the time-ordered primary key. Put the nano ID in a separate column with a unique index.
- Store IDs with a case-sensitive collation. Some databases compare text without case by default. Then `abc` and `ABC` match.

## Install

- Version 0.1.0 is not released. It is not on Maven Central.
- The API can change before 1.0.0.
- Requires Java 25 or later.
- Has no runtime dependencies.
- The module name is `io.github.ajaygodbole7.jnanoid`.

Build the library and install it in your local Maven repository:

```sh
./mvnw install
```

Then add the dependency:

```xml
<dependency>
    <groupId>io.github.ajaygodbole7</groupId>
    <artifactId>java-nanoid</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

For Gradle, add `mavenLocal()` to `repositories`, then:

```groovy
implementation 'io.github.ajaygodbole7:java-nanoid:0.1.0-SNAPSHOT'
```

## Quick start

There are three levels. Use the simplest level that does what you need.

### Level 1: one call

This is like `nanoid()` and `nanoid(size)` in JavaScript. The alphabet is `URL_ALPHABET`.

```java
String id = NanoId.randomNanoId();
// "ANt12Wvwo7UOfJ-7240Nj"

String shortId = NanoId.randomNanoId(10);
// "bnvKjfgHJh"
```

### Level 2: your alphabet

This is like `customAlphabet(alphabet)`. The default length is 21 characters.

```java
NanoId inviteCodes = NanoId.of(Alphabet.NO_LOOKALIKES_SAFE);
inviteCodes.generate();
// "RqrWbjQWQ7BwGCkq9hMFk"
```

### Level 3: your length, and your `SecureRandom` if you want one

This is like `customAlphabet(alphabet, size)` and `customRandom`.

```java
NanoId shortCodes = NanoId.of(Alphabet.ALPHANUMERIC, 8);
shortCodes.generate();
// "4NZBPERd"

NanoId drbgIds = NanoId.of(Alphabet.URL_ALPHABET, 21, SecureRandom.getInstance("DRBG"));
drbgIds.generate();
// "Ou7zMAz0pfurolHfBua4d"
```

`SecureRandom.getInstance` throws the checked `NoSuchAlgorithmException`. Catch it or declare it.

For FIPS:

- Give your certified `SecureRandom` to level 3.
- Do not use `randomNanoId()` or the other factory methods. They request `NativePRNG` by name.
- See [docs/SECURITY-MODEL.md](docs/SECURITY-MODEL.md#fips).

### Strength

- 21 characters give 126 bits only with `URL_ALPHABET` (64 symbols).
- Smaller alphabets give fewer bits.
- For tokens, use `strongSize()`. It gives the shortest length with at least 126 bits.

```java
NanoId.of(Alphabet.NUMBERS).entropyBits();
// 69.76048999263462

Alphabet.NUMBERS.strongSize();
// 38

NanoId tokens = NanoId.of(Alphabet.NUMBERS, Alphabet.NUMBERS.strongSize());
tokens.generate();
// "85115925437432077205236501114687192741"

tokens.entropyBits();
// 126.23326760571977
```

### Share one generator

- A `NanoId` is immutable and thread-safe.
- Make it once. Keep it in a `static final` field or a bean.
- A `NanoId` is also a `Supplier<String>`.

```java
NanoId invites = NanoId.of(Alphabet.NO_LOOKALIKES_SAFE);
Stream.generate(invites).limit(3).toList();
// [kWMNMBnzTgJcQGr9tNLTj, kp6CkHhz8G8LGH6gJwfwg, p79RNtfgNj7GrKknCmzMk]
```

### Check untrusted input

- `isValid` checks the length and the characters.
- It returns `false` for `null`. It never throws.
- It does not prove that you issued the ID. Look up the ID in your database for that.

```java
NanoId ids = NanoId.of(Alphabet.URL_ALPHABET);

ids.isValid("ANt12Wvwo7UOfJ-7240Nj");
// true

ids.isValid(null);
// false

ids.isValid("abc");                    // wrong length
// false

ids.isValid("ANt12Wvwo7UOfJ+7240Nj");  // '+' is not in URL_ALPHABET
// false
```

## Alphabets

- `URL_ALPHABET` is the nanoid default.
- The other nine come from [nanoid-dictionary](https://github.com/CyberAP/nanoid-dictionary).
- All alphabets keep the upstream characters and order.
- The default length is 21 characters for each alphabet, as in JavaScript.

| Constant | Symbols | Bits at 21 characters | `strongSize()` | Example (21 characters) |
|---|---|---|---|---|
| `URL_ALPHABET` | 64: `A–Z a–z 0–9 _ -` | 126.0 | 21 | `X9GnB0On2vrKtTUSdkeqU` |
| `ALPHANUMERIC` | 62: `0–9 a–z A–Z` | 125.0 | 22 | `g6uSqdzpZcjWU8G5Kc5YH` |
| `NO_LOOKALIKES` | 49: no `1 l I 0 O o u v 5 S s 2 Z` | 117.9 | 23 | `N9dQDAgACLY8TDYtUcJwY` |
| `NO_LOOKALIKES_SAFE` | 36: also no vowels and a few more | 108.6 | 25 | `kkMGDbMgQNQdh8QMw699m` |
| `UPPERCASE`, `LOWERCASE` | 26 | 98.7 | 27 | `VDNBOAAXEHUPOZXAPGVQI` |
| `HEXADECIMAL_LOWERCASE`, `HEXADECIMAL_UPPERCASE` | 16 | 84.0 | 32 | `058a61f4bd20569d41972` |
| `NUMBERS` | 10 | 69.8 | 38 | `628513872618449712451` |
| `COOKIE_SAFE` | 77: alphanumerics and ``!#$%&'*+-.^_`\|~`` | 131.6 | 21 | `$fU9UPC1~FV-6SXUCBn1I` |

Which alphabet to use:

- `URL_ALPHABET` needs no encoding in URLs, headers, or JSON.
- `NO_LOOKALIKES` is good for IDs that people copy by hand.
- `NO_LOOKALIKES_SAFE` makes accidental words in customer codes less likely. It does not prevent them.
- `COOKIE_SAFE` contains `'`, `&`, and `%`. Encode it for HTML and URLs. Use bound parameters in SQL.

### Your own alphabet

- It must have 2 to 94 different printable ASCII characters (`!` to `~`).
- The library rejects spaces, control characters, and non-ASCII characters.
- The error message names the character and its position.

```java
Alphabet crockford = Alphabet.of("0123456789ABCDEFGHJKMNPQRSTVWXYZ");
crockford.toString();
// Alphabet[size=32, symbols=0123456789ABCDEFGHJKMNPQRSTVWXYZ]

NanoId.of(crockford, 10).generate();
// "WKQE50SHEA"

NanoId.of(Alphabet.NUMBERS, 6).toString();
// NanoId[size=6, alphabet=0123456789]
```

### Errors

All bad input throws `IllegalArgumentException`:

```java
Alphabet.of("aab");
// alphabet symbol 'a' (U+0061) at index 1 duplicates index 0

Alphabet.of("a b");
// alphabet symbol U+0020 at index 1 is not printable ASCII ('!' to '~')

NanoId.of(Alphabet.NUMBERS, 0);
// size must be from 1 to 1024, but was 0

NanoId.of(null);
// alphabet must not be null
```

[docs/GUIDE.md](docs/GUIDE.md#errors) lists all the error messages.

## Differences from JavaScript nanoid

- Each difference has a reason. The reasons are in [docs/DESIGN.md](docs/DESIGN.md).
- [docs/UPSTREAM.md](docs/UPSTREAM.md) compares each upstream export and test with the port.

| JavaScript nanoid | java-nanoid | Why |
|---|---|---|
| Has a `nanoid/non-secure` build. | Always uses `SecureRandom`. | People use an insecure option for tokens by mistake. |
| Accepts any characters, up to 256 symbols. | Accepts printable ASCII only, 2 to 94 different symbols. | IDs must not contain invisible or accented characters. |
| Size 0 gives `""`. There is no maximum. | Size is 1 to 1024. | An empty ID or a very large ID is always a bug. |
| `customAlphabet(a, size)` returns a function that takes a size on each call. | The size of a generator does not change. `randomNanoId(size)` takes a size. | `entropyBits()` stays correct for a generator. |
| Keeps a pool of characters between calls. | Gets new bytes on each call. | JVM snapshots copy a pool. |
| Has the `cookieUnsafe` dictionary. | Does not have it. | Upstream says that it might not be suitable for servers. |
| Has `random(bytes)` and the `nanoid` command-line tool. | Does not have them. | The JDK has `SecureRandom.nextBytes`. A library jar has no command line. |
| The retry loop has no limit. | Throws `RandomSourceException` after 1,000 requests for bytes that give no usable byte. | A broken source must fail, not hang. |
| Has no validator. | Has `isValid`. | Check untrusted input at the edge of your system. |
| Links to an external calculator. | Has `Alphabet.sizeFor`. | Choose the length of short IDs in code. |
| `nanoid()`, `customAlphabet`, `customRandom` | `randomNanoId()`, `NanoId.of(...)` | Java naming. |
| Uses random bytes in its own order. | Uses them in a different order. The same bytes give a different ID. | IDs are random. Nobody needs both libraries to make the same ID. |

## Security

- The library keeps no random bytes between calls.
- We have not tested the library on AWS Lambda SnapStart, CRaC, or any other JVM snapshot tool. We make no claim about unique IDs after a restore. See [the guide](docs/GUIDE.md#jvm-snapshots).
- [docs/SECURITY-MODEL.md](docs/SECURITY-MODEL.md) tells what the library guarantees and what it does not.
- [SECURITY.md](SECURITY.md) tells how to report a vulnerability.

## Documentation

[docs/GUIDE.md](docs/GUIDE.md) has these topics:

- How to choose a length with `sizeFor`.
- How to compare and store tokens.
- When the JDK alone is sufficient.
- How to share IDs with JavaScript.
- All error messages.
- JVM snapshots.
- Performance measurements.
- Spring configuration.

## Build

```sh
./mvnw verify          # tests, strict compiler, Error Prone, formatting
./mvnw -Ppit verify    # also mutation testing (100% required)
./mvnw spotless:apply  # fix formatting
```

## Credits and license

- License: MIT. See [LICENSE](LICENSE).
- Based on [nanoid](https://github.com/ai/nanoid) by Andrey Sitnik.
- The alphabets come from [nanoid-dictionary](https://github.com/CyberAP/nanoid-dictionary) by Stanislav Lashmanov.
