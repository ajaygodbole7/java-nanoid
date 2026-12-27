# Upstream coverage

This document compares java-nanoid with each export and each test of upstream.

- The reference is nanoid 6.0.2 (git tag `6.0.2`, commit `3167e10`).
- The alphabets come from nanoid-dictionary 5.0.0.
- [DESIGN.md](DESIGN.md) §1 tells what the port keeps.
- Line numbers in this document refer to upstream `index.js` and `test/index.test.js` at that commit.

Status values:

- **Ported**: the same behavior, with a Java test.
- **Adapted**: the same purpose, with a different Java form. The note tells the difference.
- **Omitted**: not in the port, on purpose. The note tells why.
- **Not applicable**: the upstream item is about JavaScript or the pool, which the port does not have.

## Exports

The source of this list is `package.json` (`exports`, `bin`) and `index.d.ts`.

| Upstream | Status | java-nanoid | Note |
|---|---|---|---|
| `nanoid(size?)` | Ported | `NanoId.randomNanoId()`, `NanoId.randomNanoId(size)` | Java naming |
| `customAlphabet(alphabet, size?)` | Adapted | `NanoId.of(alphabet)`, `NanoId.of(alphabet, size)` | The size is fixed for each generator, so `entropyBits()` stays true. The alphabet is a validated `Alphabet` |
| `customRandom(alphabet, size, getRandom)` | Adapted | `NanoId.of(alphabet, size, random)` | Takes a `SecureRandom`, not a function |
| `urlAlphabet` | Ported | `Alphabet.URL_ALPHABET` | Same characters, same order |
| `random(bytes)` | Omitted | none | The JDK has `SecureRandom.nextBytes` |
| `nanoid/non-secure` (`nanoid`, `customAlphabet`) | Omitted | none | People use an insecure option for tokens by mistake |
| `nanoid` command-line tool (`bin`) | Omitted | none | A Java library jar has no command line |
| Browser and React Native build (`index.browser.js`) | Not applicable | none | The port runs on the JVM only |
| Minified build (`nanoid.js`) | Not applicable | none | JavaScript bundle size |
| nanoid-dictionary: 9 alphabets | Ported | 9 `Alphabet` constants | Same characters, same order (`AlphabetTest.constantMatchesUpstreamExactly`) |
| nanoid-dictionary: `cookieUnsafe` | Omitted | none | Upstream says that it might not be suitable for servers |

## Tests

- Upstream runs `test/index.test.js` two times: for Node and for the browser build.
- These tables list each test one time.
- Test names in the java-nanoid column are `Class.method`.

### `nanoid`

| Upstream test | Status | java-nanoid test | Note |
|---|---|---|---|
| is ready for 0 size | Adapted | `NanoIdTest.rejectsSizesOutsideOneTo1024` | Size 0 throws `IllegalArgumentException` |
| generates URL-friendly IDs | Ported | `NanoIdTest.randomNanoIdIs21UrlAlphabetCharacters` | |
| changes ID length | Ported | `NanoIdTest.randomNanoIdWithSizeGivesThatManyUrlAlphabetCharacters` | |
| generates large IDs | Ported | `NanoIdTest.acceptsEverySizeFromOneTo1024` | Upstream uses 1,000. The port tests up to 1,024 |
| generates IDs bigger than pool size | Not applicable | `NanoIdTest.rejectsSizesOutsideOneTo1024` | No pool. The largest size is 1,024 |
| accepts string | Not applicable | none | Java sizes are `int` |
| has no collisions | Ported | `NanoIdTest.randomNanoIdDiffersEachCall`, `ConcurrencyTest` | `ConcurrencyTest` checks 1,000,000 IDs |
| avoids pool pollution, infinite loop | Not applicable | none | No pool, and sizes are `int` |
| throws on negative or too big ID length | Adapted | `NanoIdTest.rejectsSizesOutsideOneTo1024` | Sizes outside 1 to 1,024 throw `IllegalArgumentException` |
| has flat distribution | Ported | `UniformityTest`, `SamplerKnownAnswersTest.everyByteOnce…` | More tests: chi-square by symbol, position, and pair. Each byte value goes through each alphabet size from 2 to 94 |
| prevent collision with proxy number | Not applicable | none | JavaScript `valueOf` coercion and the pool |
| recovers from crypto errors | Ported | `RandomSourceExceptionTest.anExceptionFromTheSourceReachesTheCallerUnchangedAndTheNextCallWorks` | Both samplers. `theGeneratorWorksAgainOnceTheSourceRecovers` also covers a source that returns only rejected bytes |

### `customAlphabet`

| Upstream test | Status | java-nanoid test | Note |
|---|---|---|---|
| has options | Adapted | `AlphabetTest.rejectsFewerThanTwoSymbols` | A one-symbol alphabet gives 0 bits, so the port rejects it |
| has flat distribution | Ported | `UniformityTest`, `SamplerKnownAnswersTest.everyByteOnce…` | Upstream uses 26 letters. The exact test covers each size from 2 to 94 |
| changes size | Adapted | `NanoIdPropertiesTest.idsHaveTheConfiguredLengthAndOnlyAlphabetSymbols` | The size is fixed for each generator |
| is ready for 0 size | Adapted | `NanoIdTest.rejectsSizesOutsideOneTo1024`, `AlphabetTest.rejectsFewerThanTwoSymbols` | Size 0 and an empty alphabet throw |
| does not hang when default size is 0 | Not applicable | none | Size 0 and non-ASCII alphabets are rejected |
| avoids pool pollution, infinite loop | Not applicable | none | No pool |
| supports non-integer size | Not applicable | none | Java sizes are `int` |
| supports multi-byte characters | Omitted | `AlphabetPropertiesTest.anyNonPrintableCharacterIsRejectedAtItsIndex` | Printable ASCII only (`DESIGN.md` §4) |
| supports alphabets bigger than 256 symbols | Omitted | `AlphabetTest.rejectsMoreThanNinetyFourSymbols` | 2 to 94 symbols |
| supports non-string alphabets | Not applicable | none | Alphabets are `Alphabet` objects |
| does not fall in infinite loop | Adapted | `NanoIdTest.rejectsSizesOutsideOneTo1024` | Size 0 throws |

### `customRandom`

| Upstream test | Status | java-nanoid test | Note |
|---|---|---|---|
| supports generator | Adapted | `NanoIdTest.suppliedSecureRandomIsActuallyUsed`, `SamplerKnownAnswersTest.rejectionRejectsTheCutoffAndAboveAndMapsByModulo` | Same rule, but a different byte order and request size. Upstream's bytes give `cccc` there (upstream `test/index.test.js:297`) and `cdcc` here |
| is ready for 0 size | Adapted | `NanoIdTest.rejectsSizesOutsideOneTo1024` | Size 0 throws |
| does not hang when default size is 0 | Not applicable | none | Size 0 is rejected |
| supports power-of-two alphabets | Adapted | `SamplerKnownAnswersTest.powerOfTwoMasksEachByteIncludingNegativeOnes` | Upstream reads its bytes from the end, so the same bytes give the reversed ID: `dddc` there (upstream `test/index.test.js:322`), `cddd` here |

### `urlAlphabet`

| Upstream test | Status | java-nanoid test | Note |
|---|---|---|---|
| is string | Not applicable | none | Java types |
| has 64 symbols | Ported | `AlphabetTest.constantMatchesUpstreamExactly` | |
| has no duplicates | Ported | `AlphabetTest.rejectsDuplicatesNamingBothIndexes` | `Alphabet.of` rejects duplicates when the constant is made |

### Other upstream test files

| Upstream test | Status | Note |
|---|---|---|
| `random`: 3 tests (`index.test.js`) | Omitted | `random` is not ported |
| `pool.test.js`: pool pollution | Not applicable | No pool |
| `non-secure.test.js`: all tests | Omitted | `nanoid/non-secure` is not ported |
| `bin.test.js`: all tests | Omitted | The command-line tool is not ported |

## Gaps

There are no open gaps. One upstream check has a different form in the port.

**Upstream's `customRandom` known answers:**

- They do not apply to the port. The byte order and request size are different.
- `UpstreamConformanceTest` checks the shared rules instead.
- For each alphabet size from 2 to 94 and each byte value, upstream's code and the port do the same thing:
  - Both accept the byte, or both reject it.
  - Both map an accepted byte to the same symbol.
