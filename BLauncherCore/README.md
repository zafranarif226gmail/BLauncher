# BLauncher Rust core — migration stage 1

This module contains real Rust domain operations called by the existing Android
launcher. It is **not the full Rust rewrite**, a replacement Minecraft engine,
or an FPS booster. See [the staged migration plan](../docs/RUST-MIGRATION.md).

- `rust/src/heavy.rs`: opt-in heap bounds and reversible heavy-profile options;
  see [scope and limitations](../docs/HEAVY-MODPACKS.md).
- `rust/src/fps.rs`: platform-independent options planning and measured history.
- `rust/src/bridge.rs`: panic-contained JNI exports, no Android UI or filesystem I/O.
- `src/main/java/com/blauncher/core/RustLauncherCore.java`: ABI-checked loader.
- `build.gradle.kts`: Android four-ABI packaging and host JNI-test build.

Rust dependencies are pinned in Cargo.lock. Release uses optimization/LTO but no
unsafe unchecked indexing or abort-on-panic setting. Unit tests are in the Rust
core and in the app's existing filesystem/history and new JNI integration suites.
No option contents, account data or API credentials are logged by the bridge.
