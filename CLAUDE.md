# java-nanoid

A Java 25+ port of JavaScript nanoid: secure random IDs for tokens, opaque IDs, and short URLs.

## Read first

1. `docs/DESIGN.md`: the design and the reason for each decision, on one page.
2. `docs/NOTES.md`: hand-off notes: how we got here, what didn't work, open items. This is where history goes. **Update it after every change of substance.**

## Invariants (never break these)

- **No silent decision changes.** A ✅ decision changes only with the user's approval. Record it by editing `docs/DESIGN.md` in place, so it always reads cold: no revision notes, dates, or review history. History lives in git and `docs/NOTES.md`.
- **No surprise `NullPointerException`.** Null arguments throw `IllegalArgumentException` naming the parameter; `isValid(null)` returns `false`.
- **No stored random bytes.** No field holds random output between calls; buffers are call-local.
- **No runtime dependencies.** Enforced by Maven Enforcer.
- **Public API is three types:** `NanoId`, `Alphabet`, `RandomSourceException`. Everything else is package-private.
- **Tests can't be bent.** Known answers are computed independently before the code and never edited to make code pass. Statistical cut-offs and the 100% PIT threshold are never relaxed. If a test looks wrong, stop and ask.

## Working with the owner

- **Goal:** a world-class, modern Java port of JavaScript nanoid 6.0.2 (alphabets from nanoid-dictionary 5.0.0) that the owner can use in their Java backends. `docs/DESIGN.md` §1 defines what the port keeps from upstream.
- **Decisions belong to the owner.** Ask **one question at a time**, in plain language, with options and a recommendation. Record each answer in `docs/DESIGN.md`, edited in place.
- **Settled, don't reopen:** Java 25 is the floor (no 17/21). No jqwik (its maintainer forbids AI agents; use plain JUnit 6 with fixed seeds). Assertions are AssertJ. Publishing is deferred. JSpecify skipped.
- **Upstream differences** go in the README section "Differences from JavaScript nanoid".
- **Docs style:** ASD-STE100 Simplified Technical English for design and user docs; no AI filler.
- **Git:** commit locally; never push or rewrite history without asking. Commits are authored with the owner's GitHub no-reply email; **no `Co-Authored-By: Claude` or other Claude attribution** in commit messages or PRs.

## Verify

Use the `verify` skill before every commit. Build with JDK 25 (`.sdkmanrc`); SDKMAN's `current` may be newer.

## Style

- Classic Javadoc (`/** ... */`, with `{@code}`, `{@link}`, `<p>`, `<pre>{@code ...}</pre>`) on all public and protected members, following Oracle's "How to Write Doc Comments" conventions. No `///` Markdown comments.
- Formatting is palantir-java-format; run `./mvnw spotless:apply`.
- Modern Java features only where they're the clearest expression. No preview features.
- **Java 25 docs are the reference, not memory.** Before you use a JDK API, or describe JDK behavior in Javadoc or docs, check it against Java 25: use LSP hover (jdtls reads the JDK 25 `src.zip`) or https://docs.oracle.com/en/java/javase/25/. Don't use an API added after Java 25. Link to the `javase/25` docs, not `26` or later.
- Clean structure over bolted-on features: if something can't be built cleanly within the design, stop and propose a refactor.
