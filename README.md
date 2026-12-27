# java-nanoid

Secure random IDs for Java 25 and later. They are safe in URLs without encoding.

- This library is a Java port of [nanoid](https://github.com/ai/nanoid) by Andrey Sitnik.
- Use it for tokens, short URLs, and IDs that reveal nothing, such as a time or a counter.

```java
String id = NanoId.randomNanoId();   // "ANt12Wvwo7UOfJ-7240Nj" (21 characters, 126 bits)
```

Each character of an ID is picked at random from a fixed set of characters. This set is the *alphabet*.

- The default alphabet has 64 characters: `A-Z`, `a-z`, `0-9`, `_`, and `-`.
- You can choose another alphabet, for example digits only.

## Features

- **Secure.** Every ID comes from `SecureRandom`. There is no fast, predictable mode.
- **No bias.** Each character in the alphabet has the same chance, for any alphabet size. Chi-square tests check this.
- **Small.** Three public types and no runtime dependencies.
- **Strict.** Bad input throws `IllegalArgumentException`. The message names the problem.
- **No hangs.** A broken custom random source (for example, one that returns the same byte every time) throws `RandomSourceException`, not an endless loop. This works for alphabet sizes that are not a power of two.

## When to use it

Use it for:

- API tokens.
- Session tokens and invite tokens.
- Public IDs in URLs.
- Short links.

Do not use it for database keys or JPA entity IDs. Random keys slow down inserts into a database index.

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

## Quick start

Start with `NanoId.randomNanoId()`. Use `NanoId.of(...)` to choose the alphabet, the length, or the random source (the `SecureRandom` that supplies the random bytes).

### Default alphabet and length

This is like `nanoid()` and `nanoid(size)` in JavaScript. The alphabet is `URL_ALPHABET`.

```java
String id = NanoId.randomNanoId();          // "ANt12Wvwo7UOfJ-7240Nj"
String shortId = NanoId.randomNanoId(10);   // "bnvKjfgHJh"
```

### Choose the alphabet

This is like `customAlphabet(alphabet)`. The default length is 21 characters.

```java
NanoId inviteCodes = NanoId.of(Alphabet.NO_LOOKALIKES_SAFE);
inviteCodes.generate();   // "RqrWbjQWQ7BwGCkq9hMFk"
```

### Choose the length and the random source

This is like `customAlphabet(alphabet, size)` and `customRandom`. The second example passes your own `SecureRandom`.

```java
NanoId shortCodes = NanoId.of(Alphabet.ALPHANUMERIC, 8);
shortCodes.generate();   // "4NZBPERd"

NanoId customIds = NanoId.of(Alphabet.URL_ALPHABET, 21, SecureRandom.getInstance("DRBG"));
customIds.generate();    // "Ou7zMAz0pfurolHfBua4d"
```

`SecureRandom.getInstance` throws the checked `NoSuchAlgorithmException`. Catch it or declare it.

If you must use certified cryptography (FIPS 140):

- Give your certified `SecureRandom` to `NanoId.of(alphabet, size, random)`.
- Do not use `randomNanoId()` or the other factory methods. They request `NativePRNG` by name, which can bypass the certified generator that your setup configures.
- See [docs/SECURITY-MODEL.md](docs/SECURITY-MODEL.md#fips).

### Strength

Strength tells you how hard an ID is to guess. It is measured in bits:

- An ID with N bits has 2^N possible values. To guess it, an attacker must try up to 2^N values.
- Each extra bit doubles that work.
- Each character adds log₂(alphabet size) bits.
- `URL_ALPHABET` has 64 characters, so each character adds 6 bits. 21 characters give 126 bits.
- `NUMBERS` has 10 characters, so each digit adds log₂(10) ≈ 3.32 bits. 21 digits give about 69.76 bits. That is why bits can be fractions.
- For anything that grants access (session, reset, or API tokens), use `strongSize()`. It gives the shortest length with at least 126 bits, the strength of the default ID.

```java
NanoId.of(Alphabet.NUMBERS).entropyBits();   // 69.76048999263462
Alphabet.NUMBERS.strongSize();               // 38

NanoId tokens = NanoId.of(Alphabet.NUMBERS, Alphabet.NUMBERS.strongSize());
tokens.generate();      // "85115925437432077205236501114687192741"
tokens.entropyBits();   // 126.23326760571977
```

### Create a generator once, then reuse it

Do not call `NanoId.of(...)` for each ID. Create the generator once, for example in a `static final` field or a Spring bean. Then call `generate()` from any thread. A `NanoId` is immutable, so you do not need a lock.

```java
class InviteService {
    private static final NanoId INVITES = NanoId.of(Alphabet.NO_LOOKALIKES_SAFE);

    String newInvite() {
        return INVITES.generate();   // "RqrWbjQWQ7BwGCkq9hMFk"
    }
}
```

A `NanoId` is also a `Supplier<String>`, so you can pass it where Java expects a supplier:

```java
Stream.generate(INVITES).limit(3).toList();   // [kWMNMBnzTgJcQGr9tNLTj, kp6CkHhz8G8LGH6gJwfwg, p79RNtfgNj7GrKknCmzMk]
```

### Check untrusted input

- `isValid` checks the length and the characters.
- It returns `false` for `null`. It never throws.
- It does not prove that you issued the ID. Look up the ID in your database for that.

```java
NanoId ids = NanoId.of(Alphabet.URL_ALPHABET);

ids.isValid("ANt12Wvwo7UOfJ-7240Nj");   // true
ids.isValid(null);                      // false
ids.isValid("abc");                     // false: wrong length
ids.isValid("ANt12Wvwo7UOfJ+7240Nj");   // false: '+' is not in URL_ALPHABET
```

## Alphabets

- `URL_ALPHABET` is the nanoid default.
- The other nine come from [nanoid-dictionary](https://github.com/CyberAP/nanoid-dictionary).
- All alphabets keep the characters and order of the JavaScript libraries.
- The default length is 21 characters for each alphabet, as in JavaScript.

| Constant | Characters | Bits at 21 characters | `strongSize()` | Example (21 characters) |
|---|---|---|---|---|
| `URL_ALPHABET` | 64: `A–Z a–z 0–9 _ -` | 126.0 | 21 | `X9GnB0On2vrKtTUSdkeqU` |
| `ALPHANUMERIC` | 62: `0–9 a–z A–Z` | 125.0 | 22 | `g6uSqdzpZcjWU8G5Kc5YH` |
| `NO_LOOKALIKES` | 49: no `1 l I 0 O o u v 5 S s 2 Z` | 117.9 | 23 | `N9dQDAgACLY8TDYtUcJwY` |
| `NO_LOOKALIKES_SAFE` | 36: also no `3 4 A E U V X Y a e i x y` | 108.6 | 25 | `kkMGDbMgQNQdh8QMw699m` |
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

NanoId.of(crockford, 10).generate();   // "WKQE50SHEA"
```

### Errors

- Bad input throws `IllegalArgumentException`. The message names the problem.
- [docs/GUIDE.md](docs/GUIDE.md#errors) lists all the error messages.

## Differences from JavaScript nanoid

- [docs/DESIGN.md](docs/DESIGN.md) gives the full reasons.
- [docs/UPSTREAM.md](docs/UPSTREAM.md) compares each upstream export and test with the port.

| JavaScript nanoid | java-nanoid | Why |
|---|---|---|
| Has a `nanoid/non-secure` build. | Always uses `SecureRandom`. | People use an insecure option for tokens by mistake. |
| Accepts any characters, up to 256 in an alphabet. | Accepts printable ASCII only, 2 to 94 different characters. | Invisible characters can split log lines. Non-ASCII characters change in URLs. |
| Size 0 gives `""`. There is no maximum. | Size is 1 to 1024. | An empty ID or a very large ID is always a bug. |
| `customAlphabet(a, size)` returns a function that takes a size on each call. | The size of a generator does not change. `randomNanoId(size)` takes a size. | A generator makes IDs of one length, so `entropyBits()` describes every ID it makes. |
| Keeps a pool of characters between calls. | Gets new bytes on each call. | A JVM snapshot copies the pool into every restored copy. The copies then give the same IDs. |
| Has the `cookieUnsafe` dictionary. | Does not have it. | Upstream says that it might not be suitable for servers. |
| Has `random(bytes)` and the `nanoid` command-line tool. | Does not have them. | The JDK has `SecureRandom.nextBytes`. A library jar has no command line. |
| The retry loop has no limit. | Throws `RandomSourceException` after 1,000 requests for bytes that give no usable byte. | A broken source must fail, not hang. |
| Has no validator. | Has `isValid`. | Check untrusted input before you query your database. |
| Links to an external calculator. | Has `Alphabet.sizeFor`. | Choose the length of short IDs in code. |
| `nanoid()`, `customAlphabet`, `customRandom` | `randomNanoId()`, `NanoId.of(...)` | Java naming. |
| Uses random bytes in its own order. | Uses them in a different order. The same bytes give a different ID. | IDs are random. Nobody needs both libraries to make the same ID. |

## Security

- The library keeps no random bytes between calls, so a JVM snapshot copies none from the library.
- We have not tested the library on AWS Lambda SnapStart, Coordinated Restore at Checkpoint, or any other JVM snapshot tool. We make no claim about unique IDs after a restore. See [the guide](docs/GUIDE.md#jvm-snapshots).
- [docs/SECURITY-MODEL.md](docs/SECURITY-MODEL.md) tells what the library guarantees and what it does not.
- [SECURITY.md](SECURITY.md) tells how to report a vulnerability.

## Documentation

[docs/GUIDE.md](docs/GUIDE.md) covers how to choose a length, store and check tokens, decide when the JDK alone is enough, share IDs with JavaScript, handle errors, use JVM snapshots, and set up Spring. It also has performance numbers.

## Build

```sh
./mvnw verify          # tests, compiler warnings as errors, Error Prone, formatting
./mvnw -Ppit verify    # also mutation testing (100% required)
./mvnw spotless:apply  # fix formatting
```

## Credits and license

- License: MIT. See [LICENSE](LICENSE).
- Based on [nanoid](https://github.com/ai/nanoid) by Andrey Sitnik.
- The alphabets come from [nanoid-dictionary](https://github.com/CyberAP/nanoid-dictionary) by Stanislav Lashmanov.
