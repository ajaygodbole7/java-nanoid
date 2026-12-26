---
name: verify
description: Verify java-nanoid builds cleanly and prove it with printed evidence. Use before every commit and at the end of every phase.
---

Run every step with JDK 25, from the repository root:

```sh
export JAVA_HOME="$HOME/.sdkman/candidates/java/25.0.5.1+2-tem"
```

1. **Full build:** `./mvnw -q clean verify`. Must pass: compile with `-Xlint:all -Werror`, doclint, Error Prone, tests, Spotless, Enforcer. `clean` removes class files and test reports left by deleted classes, which would otherwise inflate the test and mutant counts.
2. **Mutation testing:** `./mvnw -q -Ppit verify`. Must report a 100% mutation score. Line coverage is reported, not gated.
3. **Reproducibility:** build the jar twice (`./mvnw -q clean package -DskipTests` each time) and compare `shasum -a 256 target/*.jar`. Hashes must match.

## Evidence to print

- Test count, failures, and skips (from `target/surefire-reports`).
- PIT mutation score (and line coverage, for information) (from `target/pit-reports/mutations.xml` or the build log), plus any surviving mutant.
- Chi-square statistics printed by the statistical tests, if any ran.
- The two jar hashes.

## Rules

- Never edit a test, golden value, statistical threshold, or the PIT threshold to make a step pass. If one looks wrong, stop and report it (`docs/DESIGN.md`, section 9).
- A genuinely equivalent mutant goes in `docs/mutation-exceptions.md` with the reason. It is never excluded silently.
