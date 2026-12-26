# Changelog

This file records all notable changes to the project.

- The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).
- The project uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 0.1.0 – Unreleased

### Added

- A Java 25 port of [nanoid](https://github.com/ai/nanoid) 6.0.2.
- `Alphabet`:
  - Validated alphabets of printable ASCII characters.
  - The ten upstream alphabets.
  - `strongSize()`, the shortest length that gives 126 bits.
  - `sizeFor`, the shortest length for a collision limit.
- `NanoId`:
  - `randomNanoId()` and `randomNanoId(size)`.
  - `of(alphabet)` with 21 characters, the same as JavaScript.
  - `of(alphabet, size)` and `of(alphabet, size, SecureRandom)`.
  - `generate()`, `get()`, `isValid`, and `entropyBits`.
  - Sampling without bias: a bit mask, or a cutoff and the remainder.
  - A shared `NativePRNG` default source.
  - No random bytes kept between calls.
- `RandomSourceException` for a supplied random source that gives only unusable bytes.
- Documentation: the README, `docs/GUIDE.md`, `docs/DESIGN.md`, `docs/SECURITY-MODEL.md`, `docs/UPSTREAM.md`,
  and `SECURITY.md`.
