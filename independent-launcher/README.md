# BLauncher Next — independent Rust foundation

**Experimental Android shell, not a working Minecraft launcher.** This is an independently authored,
zero-Cargo-dependency Rust program for the requested rewrite. It neither imports nor calls
the existing Zalith-based application, `BLauncherCore`, or another launcher's engine.
The host diagnostic does not alter installations. The Android shell only creates its own
private `rust-shell/instances` directory; it does not read or modify the old launcher.

## Confirmed direction

- Keep BLauncher's approved doorway-B logo in `../brand/`; do not generate a new logo.
- Write new launcher program and backend in Rust, not a re-skinned clone or a wrapper
  around the old launcher. Reference projects are for study, not copied implementations.
- Keep the current released Android app operational during development. Same repository
  and branch; this directory is not included in the old Android Gradle settings.
- Original software-rendered loading and Home/Status/About UI in Rust, using the
  approved B logo and green/cream identity. A compact custom bitmap alphabet is used
  for this early shell; native accessible text/IME/controller support remains future work.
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

The original foundation CI checks the library against four Android targets. The
separate `publish_rust_shell` CI job builds/signs a real four-ABI NativeActivity APK,
then installs and exercises it on an API 29 x86_64 emulator before publication.
Neither check demonstrates Minecraft gameplay or physical-device compatibility.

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

## Rust Android shell implementation

- `src/android.rs`: independently written NDK ABI boundary, activity/window/content
  callbacks, main-looper input, back navigation, bounds-checked software blitting,
  panic containment and input/window cleanup. No custom Java/Kotlin or C app code.
  The platform-provided Android `NativeActivity`, libc/NDK and Rust std remain dependencies.
- `src/shell.rs`: own boot state, renderer, input-coordinate mapping and navigation.
  Initialization runs real domain checks and checks app-private storage. A checking
  frame is posted, then the result; there is **no fake delay or invented percentage**.
  Continue explicitly enters the shell; it does not claim the game engine is ready.
- `android/check_ndk_abi.c`: build-only static layout audit against official NDK headers;
  not linked into the APK. All app implementation is Rust.
- Logo RGB/icon assets are resized exports of the approved `brand/blauncher-logo.png`,
  not regenerated. No reference launcher code or assets are bundled.
- `../scripts/build_independent_android.py`: direct SDK/NDK packaging without invoking
  the old Gradle app. ELF entry point, four ABIs, ZIP structure, package, absence of DEX
  and network permission, alignment and debug signature are checked.
- `../scripts/smoke_independent_android.py`: actual emulator install/launch, pixels,
  touch-navigation native logs, rotation, pause/resume and cold restart. Host preview
  images are explicitly labelled host renders, not emulator screenshots.

### Safety and limitations

Package: `com.blauncher.rust.preview`, label **BLauncher Rust Preview**. Does not replace
the old app. It is development-signed; the CI cache retains only this separate preview
key. If that cache is lost, a later APK may not upgrade an earlier preview in place;
do not uninstall the existing production launcher to work around signing differences.
No Internet/storage-wide permission, accounts, tokens, games or downloaded runtimes.
**There is intentionally no functional Play/install button.** Do not treat this as the
finished full rewrite. Software rendering is a shell spike, not the game renderer.

This first UI has no Android accessibility semantics, editable text, localization,
controller navigation or save/restore across process death (safe startup is repeated).
Those are explicit release blockers, as are real JVM/graphics/input integration,
downloader/auth and supported physical-device tests. Actual game input is distinct
from touch input used to navigate this shell. Offline availability here only describes
the shell; it does not claim Minecraft installation/auth can be bypassed offline.

## Verified preview build

Source `f9701f350`: [build and emulator run 48784828835](https://github.com/zafranarif226gmail/BLauncher/actions/runs/48784828835) succeeded.
20 host integration tests, lint, four-ABI linking/static inspection and API 29 x86_64
emulator smoke checks passed. No physical-device or Minecraft game-launch testing.

[Separate experimental APK and actual emulator screenshots](https://github.com/zafranarif226gmail/BLauncher/releases/tag/rust-shell-preview-f9701f35)

APK SHA-256: `f4dac834678eda3ac82d72ef5f7987f6d0d49598b8fa3bbcfc029c4960e8cf70`.
