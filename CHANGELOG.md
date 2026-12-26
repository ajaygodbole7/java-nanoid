# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 0.1.0 – Unreleased

- Initial Java 25 rebuild of [nanoid](https://github.com/ai/nanoid).
- `Alphabet`: validated printable-ASCII alphabets, the ten upstream alphabets, `strongSize()` (the
  shortest length giving 126 bits), and `sizeFor` collision sizing.
- `NanoId`: `randomNanoId()`, `randomNanoId(size)`, `of(alphabet)` (21 characters, as in
  JavaScript), `of(alphabet, size)`, `of(alphabet, size, SecureRandom)`,
  `generate()`/`get()`, `isValid`, `entropyBits`. Unbiased sampling (mask or cutoff-and-modulo), a shared
  `NativePRNG` default source, and no random bytes stored between calls.
- `RandomSourceException` when a supplied random source returns only unusable bytes.
- Documentation: a short README (quick start, alphabets, differences from JavaScript nanoid), `docs/GUIDE.md`
  (sizing, tokens, JavaScript interop, errors, snapshots, measured performance), `docs/SECURITY-MODEL.md`, and
  `SECURITY.md`.
