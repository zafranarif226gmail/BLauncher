# Clockwork / Trackwork / Eureka source rebuild experiment

Target: Minecraft 1.20.1 / Forge 47.4.2 / Java 17 / Android 11+ (API 30), 64-bit.

Status: source changes and build tooling prepared; hosted source builds pending. **No completed Android port, native physics replacement or phone gameplay verification is claimed.**

See [the source-build manifest, patch, tests and notices](../third_party/mods/README.md) for exact upstream revisions and scope. Clockwork has a focused removal of its gyro's AWT Point dependency. Trackwork and Eureka are source-build/dependency verification targets; there is no invented runtime fix for them.

The launcher already enforces Android 11+ for wow! without removing support for older Android versions from unrelated launcher features. Java mod JARs do not have an APK minimum-SDK setting. No VS/native gate is bypassed and none of these source outputs is activated in wow!.

The workflow uploads reports and logs only, not rebuilt JARs. Source compilation and bytecode checks must not be presented as evidence that any of the three runs on Android.
