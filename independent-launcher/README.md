# BLauncher Next — independent Rust foundation

**Not a working Android launcher/APK yet.** This is the first independently authored,
zero-dependency Rust program for the requested rewrite. It neither imports nor calls
the existing Zalith-based application, `BLauncherCore`, or another launcher's engine.
No Minecraft installation or user files are modified by the diagnostic executable.

## Confirmed direction

- Keep BLauncher's approved doorway-B logo in `../brand/`; do not generate a new logo.
- Write new launcher program and backend in Rust, not a re-skinned clone or a wrapper
  around the old launcher. Reference projects are for study, not copied implementations.
- Keep the current released Android app operational during development. Same repository
  and branch; this directory is not included in the old Android Gradle settings.
- Own loading UI/theme to follow. Initial presentation tokens preserve BLauncher's green,
  cream, and exact creator credit. Tokens are not a completed graphical interface.
- Minecraft Java and its JVM remain dependencies. A third-party JVM is not launcher
  source. If literally every runtime/OS dependency must also be Rust, Java Minecraft
  compatibility is not a feasible promise. Native Android graphics/input integration
  must be demonstrated rather than hidden behind a mock Play button.

## Implemented

- Instance ID validation and lexical portable-path validation.
- SHA-256 string parsing and comparison to an externally computed digest (**not** a
  hashing implementation or a working download integrity checker).
- Install plan size/overflow/staging budgets and duplicate/file-directory collision checks.
- Exact Java-major/ABI compatibility gate until device-tested compatibility exists.
- Memory-budget and Java-class validation; Android-style classpath/argument planning
  without invoking a shell. This is an offline skeleton, **not a complete Minecraft
  launch command**: no credentials, natives, metadata rules, or renderer integration.
- Event-driven loading state: verification and preparation must occur before Ready.
  Invalid transitions do not mutate state; cancellation/failure require explicit restart.
- Host diagnostic CLI and deterministic domain tests. CLI demo explicitly labels its
  synthetic events; it does not perform real installation work.

## Run / test

Requires Rust stable and its standard library; no crates.io dependencies.

```sh
cargo test --manifest-path independent-launcher/Cargo.toml --locked --offline
cargo clippy --manifest-path independent-launcher/Cargo.toml --locked --offline --all-targets -- -D warnings
cargo fmt --manifest-path independent-launcher/Cargo.toml
cargo run --manifest-path independent-launcher/Cargo.toml --locked --offline -- --help
cargo run --manifest-path independent-launcher/Cargo.toml --locked --offline -- --demo-loading
```

The CI job also checks the Rust library against Android's arm64, armv7, x86_64 and x86 targets. A target
library check is **not** APK packaging, Android runtime execution or gameplay proof.

## Required security/integration work before connecting to real files

`RelativePath` is lexical validation only. No file creation/extraction is implemented.
A real installer must use handle-relative no-follow I/O, defend against symlinks and
TOCTOU races, enforce archive/decompression quotas, hash streamed bytes, stage safely,
and commit/rollback transactionally. Free-space budgets are not space reservations.
Install byte counters never replace real hashing; `Verified` must only be emitted by
the future integrity verifier. An orchestrator must reject stale job-generation events
before sending them to the loading state machine. Diagnostic failure strings must be
credential-free. The current planner never spawns a process.

## Next acceptance gates

1. Review actual runtime/surface/input source paths in the approved reference projects,
   documenting interfaces and licenses without importing launcher implementations.
2. Real Rust Android application entry, lifecycle and surface spike; evaluate a Rust
   UI toolkit for native text input, accessibility, touch/controller and renderer coexistence.
3. Build a genuine loading screen/navigation using the approved logo, bounded state,
   and actual initialization events. No fabricated progress/delays.
4. Metadata parser, version/rule resolution, validated download transport and hashing,
   transactional installer, runtime discovery, account/authentication domain.
5. Independently written JVM invocation and graphics/input bridge integration. No
   copied launch backend; document platform/native dependency boundaries honestly.
6. Physical-device vanilla launch before modloader/support/performance claims, followed
   by data-safe import/migration and rollback. No automatic overwrite of existing worlds.

See `../docs/INDEPENDENT-RUST-LAUNCHER.md` for initial reference survey and provenance.
