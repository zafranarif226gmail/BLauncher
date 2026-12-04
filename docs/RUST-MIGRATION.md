# Full Rust launcher rewrite — staged work, not yet complete

The user selected an experimental full Rust migration after being told that a
language change does not guarantee Minecraft FPS gains. Work stays on
`arena/3d10ec35-blauncher`. No separate branch or replacement app was created.

## Scope and non-goals

The long-term goal is a Rust-owned launcher core and UI, not just renaming the
existing Kotlin app. A minimal Android/platform adapter may remain where Android
APIs require it. Minecraft Java, the JVM, LWJGL and third-party renderer binaries
are separate dependencies: this project is not rewriting Minecraft in Rust.

No Rust migration stage is an FPS-boost claim without a reproducible on-device
before/after benchmark. Stage 1 is a correctness/architecture migration, **not**
a rendering optimization. It adds a small JNI boundary at launch and per sample;
it is not on the game's per-frame render path and may add small overhead.

CurseForge native search still needs an authorized API credential. Rust does not
remove service authorization. No borrowed key, proxy, scraping or bypass is added.
The explicit manual browser fallback and Modrinth alternative remain.

## Stage 1 — implemented, validation results recorded after build

`BLauncherCore` is a new Android library packaging an independently testable Rust
`cdylib`/`rlib`, `blauncher_core`:

- Rust owns FPS options parsing and transformation, including duplicate handling,
  override/restore decisions, 1–900 target bounds and original VSync restoration.
- Rust owns the bounded measured-FPS history: unavailable versus measured zero,
  retention and no clamp of measured samples to the requested target.
- The actual game launch and FPS display paths call the Rust core. There is no
  silent Kotlin substitute if a library is missing or incompatible.
- The JNI adapter checks ABI version 1, validates null/bounded inputs, preserves
  pending JVM exceptions and contains Rust panics. It does not log file contents.
- Android still owns options file I/O, atomic writes, fsync/readback and the
  existing Java-properties backup format, preserving upgrades/restores.
- Kotlin still owns UI state/min/max display and lifecycle observation; C still
  owns verified presentation hooks and monotonic sampling. These are not falsely
  counted as migrated Rust components.
- Four ABI libraries are built with cargo-ndk and checked inside the APK.
- JVM tests load the host Rust library with `-Xcheck:jni`; existing options/history
  regressions therefore exercise real Rust, not mocks. Rust unit tests cover the
  independent domain logic. Clippy warnings are errors.

## Remaining migration milestones (not implemented)

| Stage | Work | Acceptance gate |
| --- | --- | --- |
| 2 | Move native FPS sampling/state behind a stable Rust C ABI; keep driver hooks thin | Clock/failure/pause/dedup parity, ABI stress tests, independent phone trace |
| 3 | Move launcher metadata, safe path and install planning into Rust | Corrupt-input/fuzz tests, traversal/zip-slip checks, rollback and compatibility |
| 4 | Move download queue and resource-install orchestration | Real downloads, cancellation/retry/checksum tests, offline preservation, no key leakage |
| 5 | Move game launch arguments/runtime selection and supervision | Supported Minecraft/JVM/renderer launch matrix and physical-device tests |
| 6 | Migrate backup/archive and account-domain operations | Old encrypted backups restore, transactional recovery, security review; no auth regressions |
| 7 | Implement Rust-owned Android UI and navigation | Complete feature parity, accessibility/IME/controller/lifecycle tests, creator credits and intro |
| 8 | Remove superseded launcher Kotlin/C domain implementations | Parity inventory signed off, supported-device validation, migration/rollback release |

These are acceptance-based stages, not promised completion dates. The current
working Android shell is retained until each replacement passes its gate.

## Preservation checklist for every stage

- Actual uploaded optional startup video, then launcher; no Google sign-in UI.
- Offline local launcher features without requiring internet.
- Password-encrypted ZIP create/export/restore, own Dropbox sharing, existing
  saved cloud transfers and Minecraft/Microsoft account handling.
- Backup under Settings → Other, directly below the linked red creator credit.
- Honest measured FPS, explicit target limits and advisory hardware safeguards.
- Website downloads point to a real verified APK; both linked creator credits stay.

## Build and test

Prerequisites: Rust stable, clippy, Java 21, Android SDK/NDK, cargo-ndk 4.1.2 and
Android Rust targets for arm64-v8a, armeabi-v7a, x86 and x86_64.

```sh
cargo test --manifest-path BLauncherCore/rust/Cargo.toml --locked
cargo clippy --manifest-path BLauncherCore/rust/Cargo.toml --locked --all-targets -- -D warnings
python3 .github/scripts/verify_rust_migration.py
./gradlew :ZalithLauncher:testDebugUnitTest --tests '*RustLauncherCoreTest' --tests '*GameFpsOptionsTest' --tests '*MeasuredFpsHistoryTest' :ZalithLauncher:assembleDebug
```

The local sandbox has no Rust/Java toolchain; source/preservation checks run
locally, and Rust/JNI/Android execution is verified by the hosted APK workflow.
A passing hosted build does not establish physical-device performance or feature
parity of the unfinished full rewrite.
