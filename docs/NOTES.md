# Session notes (hand-off between Claude sessions)

Read this after `CLAUDE.md` when picking up work, and after any context reset.
Update it at the end of every phase. It records what the other docs don't:
how we got here, what didn't work, and what's next.
Decisions live in `DESIGN.md`. The Q numbers below (Q1–Q30) refer to the old `docs/DESIGN-DECISIONS.md` and
`docs/BUILD-PLAN.md`, which were replaced by `DESIGN.md`; read them in git history if needed.

## How we got here (2026-12-20)

1. Goal: a Java port of JavaScript nanoid, written from scratch: a new repo, Java 25 floor
   (Foundations, Q1, Q2).
2. A design interview, one question at a time, produced Q1–Q28. Then the build plan.
3. **Independent review 1** (of the plan) found three wrong claims: the JEP 513 rationale, "can't pass a
   weak RNG", and calling the birthday formula "exact". It led to Q29 (`RandomSourceException`) and many
   "Revision (independent review)" notes.
4. The owner read a post on agent workflows, which led to Q30: the working agreement, `CLAUDE.md`, the
   `verify` skill, and the rule that tests can't be bent.
5. Phase 1 and Phase 2 were built and committed.
6. **Independent review 2** (of the code plus plan, judged as a port) scored it **3/10 now and
   7.5/10 if the plan is executed**. The owner's answers:
   - Java 25 floor reaffirmed.
   - JS interop: document passing an explicit size.
   - FIPS: document bring-your-own `SecureRandom`.
   - `NanoId implements Supplier<String>`.
   - Doc errors were fixed, and the supply-chain items done.
7. **Phase 3** was built as one hand-off (2026-12-20). Mid-phase the owner switched assertions to
   **AssertJ everywhere** (Q16 revision); Phase 2 tests were converted one-for-one with unchanged counts.
   Known answers came first: `oracle.py` gained a Python reference sampler (`sampler.csv`) and
   chi-square critical values. One fresh-eyes review round found one weak test (fixed, see below).

8. **Phase 4 (done)**: the owner set the Q5/Q7 decision rules before any run (Q15). Benchmarks ran on
   macOS and in Docker. Q7 closed (keep cutoff). Q5 escalated. Along the way the owner cut CI to two jobs,
   switched to classic Javadoc, and asked for the default source to be extracted (`DefaultSource`).
   The owner's standing rule: never reshape code or tests to satisfy a tool (see below). Q5 closed as "keep as
   is" after the owner argued, rightly, that JS nanoid is fine with the same design; snapshot
   safety reaffirmed. Avoid overkill: measure enough to decide, then stop.

9. **Phase 5 (done)**: README, `docs/SECURITY-MODEL.md`, `SECURITY.md`, CHANGELOG. The owner fixed the scope:
   **opaque tokens, public IDs and URLs; not database primary keys** (use UUIDv7, TSID or Mongo ObjectId).
   Not for JPA entity IDs either, so no Hibernate or JPA recipe, only a Spring `@Bean`. Labelled IDs dropped
   (Q22 revision). "A faithful port of the JS library": code kept, README shortened to upstream's shape, and the
   detail moved to `docs/GUIDE.md` (Foundations, "Documentation layout"). Every README
   number was produced by running the built jar in jshell, never by hand. One review round found three
   wording issues (missing error margins, "pools bytes", URL_ALPHABET's origin), all fixed. The owner
   skipped a tail-latency benchmark as irrelevant for that scope.

10. **Independent review 3** ("would you use this as a Java port?", 2026-12-21): "only if". Blockers it named:
   not published, Java 25 floor (both owner-settled), and two port-feel mistakes. The owner chose to match
   JavaScript (Q10 revision): `randomNanoId(size)`, 21-character `of(alphabet)`, `Alphabet.strongSize()` as the
   126-bit opt-in. Its doc fixes were applied: no "macOS" in snapshot claims (SnapStart is Linux), AWS link added.

11. **Attribution (2026-12-24).** A provenance check (git history, plus a line-by-line comparison) found no
   code copied from other Java ports. `LICENSE` and the README now credit only nanoid (Andrey Sitnik) and
   nanoid-dictionary (Stanislav Lashmanov). `CLAUDE.md` now requires checking JDK APIs against the Java 25 docs.

12. **Port contract (2026-12-24).** `DESIGN.md` §1 pins nanoid 6.0.2 and nanoid-dictionary 5.0.0 and lists
   what the port keeps. Read from the published npm packages: all 10 alphabet constants match upstream exactly;
   upstream `customRandom` uses the same cutoff and mask rules as the port, but reads its byte buffer from the end
   backwards; `customAlphabet` uses mask-and-retry with a pool. So the contract is "same rules", not "same
   bytes give the same ID". Next: a differential test against upstream's own code for the four §1 properties.

13. **Upstream coverage (2026-12-25).** `docs/UPSTREAM.md` maps every upstream 6.0.2 export and test to the port.
   Two gaps: no test makes `SecureRandom.nextBytes` throw, and upstream's `customRandom` known answers don't carry
   over (byte order and request size differ; upstream's `abcd` bytes give `dddc` there, `cddd` here). The GUIDE
   gained "Why not `SecureRandom` and Base64?". The verify skill now starts with `clean`.

14. **Upstream oracle (2026-12-25).** `docs/known-answers/upstream/` pins nanoid 6.0.2 and nanoid-dictionary 5.0.0
   by `package-lock.json` integrity hash; `upstream.mjs` writes `upstream-{alphabets,sampling,ids}.csv`, and
   `UpstreamConformanceTest` (323 cases) checks them. Run by hand (owner's choice), so CI stays Java-only. Red
   check: a cutoff one too low failed 87 cases (every non-power-of-two size). Found along the way: with a `#`
   header line, `numLinesToSkip = 1` also skips the first data row, so the three older CSV tests each skip one
   known answer. Fixed with the owner's approval: `numLinesToSkip` removed; the three skipped rows pass.

15. **Throwing source (2026-12-25).** New test: an exception from `SecureRandom.nextBytes` reaches the caller
   unchanged and the next call works, for both samplers (closes `UPSTREAM.md` gap 1). `DESIGN.md` §7 now states
   this existing behavior. Red check: wrapping the exception failed both cases. Note: `ScriptedRandom` counts a
   request only after its script returns, so a script that throws needs its own call counter.

16. **Java audit (2026-12-25, report only, then fixes).** Jar: class files 69.0, requires only `java.base`, no
   deprecated API use. Tests pass on JDK 25, 26 and 27, but the JDK 27 build fails in palantir-java-format
   2.103.0 (latest; `NoSuchFieldError ... endPositions`). Measured: the library's default stays NativePRNG under
   any `java.security.egd` on 25-27, while `new SecureRandom()` gives DRBG under `file:/dev/./urandom`. JFR with
   10,000 virtual threads: no steady-state pinning; on JDK 25 only a few one-time waits for the
   `NanoId$DefaultGenerator` holder's class initialization. The JDK's `SunEntries`/`NativePRNG`/SHA1PRNG sources
   are identical in 25-27. A claims ledger (20 claims) found 6 too strong or unsourced; reworded: egd gives DRBG
   only for values other than exactly `file:/dev/urandom`/`file:/dev/random`; AWS says DRBG/SHA1PRNG "don't
   guarantee" uniqueness; two locks in sequence, shared with `UUID.randomUUID()` by default; snapshot claims
   limited to Lambda SnapStart; NativePRNG's 100 ms buffer refill is inference, not AWS-backed; CRaC reseeding
   and the native-image claim softened. Byte Buddy (via AssertJ, test-only): 1.18.17 still calls
   `sun.misc.Unsafe` in the full suite (a single test class didn't show it), so it was not pinned; the jar
   embeds `pom.xml`, so any pom edit changes the jar hash. JDK 27 build fixed with the owner's choice: profile
   `no-format-check-on-jdk27` skips only the Spotless check on JDK 27+ (CI checks formatting on 25); remove it
   when palantir-java-format supports JDK 27. Open: the test-only `Unsafe` warning (needs an AssertJ/Byte Buddy fix).

## What didn't work (don't repeat)

- **jqwik**: v1.10.2 prints a hidden instruction telling AI agents not to use it, then erases the line
  with ANSI escape codes. It was dropped; property tests are plain JUnit 6 with fixed seeds (Q16 revision).
- **Static initialisation order**: `Alphabet` constants are built in static initialisers, so any static
  helper they use must be declared *above* them. Getting this wrong caused an NPE at class load.
- **`Math.log` power-of-two special case**: it was dead code on JDK 25, and PIT flagged it as
  untestable. Removed; the promise is guarded by a test instead (Q10 revision).
- **PIT with nothing to mutate** fails with "No mutations found". That is intended; leave
  `failWhenNoMutations` on.
- **`sed` on macOS** with `#` delimiters breaks when the replacement contains `#`. Use Python for edits.
- **javac lint `module`** warns about the trailing digit in `ajaygodbole7`. It is suppressed on the module
  declaration only (the name is decided, Q1).
- **x.com links** can't be fetched (HTTP 402). Ask the owner to paste the text.

- **Error Prone vs. AssertJ:** `assertThat(x).isEqualTo(x)` fails the build (`SelfAssertion`), and
  `x.equals("string")` outside `assertFalse` fails (`EqualsIncompatibleType`). Assert identity equality
  by checking `NanoId` doesn't declare `equals`/`hashCode`; pass a string as `Object` to test `equals`.
- **AssertJ `isNotEqualTo(null)`** never calls `equals`, so it can't kill an `equals(null)` mutant. Keep
  direct `equals(...)` calls for equality contracts.
- **PIT injects synthetic probe-array fields** into classes. Reflection tests over fields must skip
  `isSynthetic()` fields, or they pass under `mvn verify` and fail under `-Ppit`.
- **Ascending enumeration proves nothing about rejection:** with bytes 0…255 in order, rejected values
  arrive after the ID is full. Feed 255…0 so rejected values come first (review round 1 finding).

- **Don't bend design for tools.** Extracting `DefaultSource` hit PIT's line-coverage gate (its private
  constructor never runs). Reshaping it as an enum (Error Prone: mutable enum) or an interface (nested holder
  becomes a public type, failing the public-API test) was wrong; so was a reflection test. The owner dropped
  the line-coverage gate instead (Q24 revision). Mutation score stays at 100%.
- **Don't build while benchmarks run**, including Docker ones (they share the Mac's CPUs). Close the IDE too:
  it recompiles on save.
- **Benchmark script gotchas:** `lscpu` on ARM reports the model name as `-`; JMH creates the result file
  empty at the start of a run, so an empty JSON file means "still running".

## Environment facts

- JDK 25: `$HOME/.sdkman/candidates/java/25.0.5.1+2-tem` (SDKMAN `current` is 26; also installed:
  `26.0.2.1+1-tem`). Always `export JAVA_HOME` to 25 for builds.
- Maven via the wrapper (3.10.3, SHA-256 verified). Error Prone needs `.mvn/jvm.config` (present).
- Mac: Apple M2 Pro, 6P+4E cores, 32 GB. Docker 29.5.2, linux/arm64, 6 vCPU (for Phase 4).
- Upstream reference sources (may be gone after a reboot; re-download from npm if needed):
  nanoid 6.0.2 and nanoid-dictionary 5.0.0.

## Phase 3 as built

The code matches the plan. Quick map:

- `NanoId`: factories validate nulls first, then size (`create`); `DefaultRandom` and `DefaultGenerator`
  are lazy holder classes; `newRandom(String)` is package-private so the fallback is testable.
- `Sampler.of` picks `PowerOfTwoSampler` (`Integer.bitCount(n) == 1`) or `RejectionSampler`. Samplers
  hold the `Alphabet`, never a `byte[]`, so the Q17 reflection test is simply "no array fields".
- Tests: `ScriptedRandom` (scripted/LCG/counting `SecureRandom`, records request lengths, fails after
  5,000 calls so runaway loops are failures, not PIT timeouts), `SamplerKnownAnswersTest`, `NanoIdTest`,
  `NullSweepTest`, `NanoIdPropertiesTest`, and `@Tag("heavy")` `UniformityTest` and `ConcurrencyTest`.
- Chi-square evidence (seeds 1–5): n=10 pooled 6.9–13.3, worst position ≤ 19.4 (< 27.877), pairs ≤ 113.6
  (< 148.23); n=64 pooled 43.0–61.3, worst position ≤ 91.6 (< 103.442), pairs ≤ 4159.8 (< 4380.37).

## Open items

- **Default source kept as is** (DESIGN.md section 2 states the limits).
- **Property tests: measured and kept** (PIT is 148/148 with or without them).
- **Owner questions still open:** the two reviewer concerns listed next.
- **Reviewer concerns, unverified, for the owner to weigh (not acted on):**
  - Chi-square covers n = 10 and 64 only, as planned; the worst rejection rate (n = 86, 33%) is covered by
    the exact enumeration and the oracle, not statistically.
  - `RandomSourceException`'s message calls `getAlgorithm()` on the caller's `SecureRandom`; a subclass that
    throws there would replace the exception. Theoretical.
- **How to run benchmarks:** `./mvnw -q install -DskipTests && ./mvnw -q -f benchmarks/pom.xml package`, then
  `benchmarks/run.sh` (≈ 17 min) and `benchmarks/docker/run.sh` (≈ 15 min); `QUICK=1` for a smoke test (never
  evidence). `python3 benchmarks/analyze.py <run-dir>...` applies the recorded rules.
- **Upstream pooling, checked in source:** nanoid 6.x `index.js` keeps a string pool of pre-generated ID
  characters, not raw bytes. The docs say so.
- **`Limits` dissolved (architecture review):** each constant moved to the class that checks it. The ID
  length range 1–1024 lives in `NanoId`; `Alphabet.sizeFor` reads `NanoId.MAX_ID_SIZE`. No test changed.
- **All five phases are done.** What's left is the owner's call: GitHub repo and push, publishing, the open
  questions above.
- **Report evidence honestly:** "N example tests + 4 properties × 500 seeds", and PIT as
  "killed / timed out" separately.
- **Deferred by the owner:** publishing to Maven Central (review 2 calls this the main adoption barrier),
  and creating or pushing to the GitHub repo.
- **Docs rewritten in STE bullets (2026-12-26):** README, GUIDE, DESIGN, SECURITY-MODEL, UPSTREAM, SECURITY,
  CHANGELOG. Style only, no decision changed. Each README example shows real output from the jar in a comment.
  Before you add an example, run it in jshell (`jshell --class-path target/*.jar`). Do not write the output
  from memory: 21 `a` characters pass `URL_ALPHABET`. GUIDE headings are now imperative ("Use IDs as tokens"),
  and SECURITY-MODEL links to `#use-ids-as-tokens`. README order follows a survey of 9 repos: caffeine, guava,
  jackson-databind, assertj, uuid-creator, tsid-creator, hypersistence-tsid, JUG, and ai/nanoid.
- **Claims audit (2026-12-27):** the owner ruled that we make no AWS guarantee, because nothing was tested on AWS.
  AWS statements stay only as attributed quotes ("AWS documentation says..."), scoped to Lambda managed runtimes.
  An independent audit then found these, all now fixed:
  - The `Alphabet` Javadoc gave `strongSize()` as the "default ID length", a leftover from the old
    `defaultSize()` design.
  - `RandomSourceException` cannot occur for power-of-two alphabets, because every byte is usable there.
  - A third NativePRNG fallback exists: the JVM cannot read `/dev/random` and `/dev/urandom`.
  - Scaling, UUID and benchmark claims were narrowed to what was measured.
  Upstream claims now cite `index.js` and `test/index.test.js` lines at nanoid 6.0.2. To check them, run
  `npm ci --ignore-scripts` in a scratch copy of `docs/known-answers/upstream`, then clone tag `6.0.2`.
  The benchmarks ran on commit `84abebe`, before later code changes, and have not been run again.
  Each doc example that shows output must be run first: the guessed `0xFF` example was wrong.
