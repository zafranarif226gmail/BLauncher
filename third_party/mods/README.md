# Experimental source rebuilds for the wow! add-ons

**These are source-build experiments, not finished Android ports.** Clockwork, Trackwork and Eureka still require the separately unresolved Valkyrien Skies Android physics engine. This directory does not enable their installation or disable any native check in BLauncher.

Requested target: Minecraft **1.20.1**, Forge **47.4.2**, Android Java **17**, **Android 11+ / API 30+**, 64-bit. The launcher already enforces Android 11+ and a 64-bit process in `WowPolicy.requireDevice`. The source manifest records that same target. A Java mod JAR has no Android APK `minSdkVersion`; changing its version string or adding metadata does not enforce an Android OS version or port its dependencies. No increase to BLauncher's overall minimum Android version is made.

## Exact source baselines

| Mod | Upstream source | Build changes |
| --- | --- | --- |
| Clockwork | [release/0.5.7.2 at cae8bb20678c29d383dc2952c28d39c4dd837fba](https://github.com/ValkyrienSkies/Clockwork/tree/cae8bb20678c29d383dc2952c28d39c4dd837fba) | Replace the gyro's actual `java.awt.Point` usage with a two-integer Java-base-only class. Preserve signal mapping and save keys. Build/test with Gradle 8.3 and Java 17. The separately labelled `external-architectury` variant also uses real Architectury as a mandatory external dependency instead of embedding its library. |
| Trackwork | [release.1.2.4 at a9c4c8dc42b5cf9dbbda976ef52dceeaf37622c9](https://github.com/Endalion/trackwork/tree/a9c4c8dc42b5cf9dbbda976ef52dceeaf37622c9) | Compile with Forge 47.4.2 instead of the source's 47.2.0 development pin. Scope the Registrate mirror to its intended group so it cannot block unrelated VS/Forge resolution with HTTP 502. Retain required VS/Create dependencies; no runtime code patch justified by this review. |
| Eureka | [release/1.6.4 at 4228d9b742407f1fcca14f26593b5c011cb5c814](https://github.com/ValkyrienSkies/Eureka/tree/4228d9b742407f1fcca14f26593b5c011cb5c814) | Rebuild the tagged source with Java 17 / Forge 47.4.2, preserving the VS dependency. This tag still has `eureka_version=1.6.3`; the build property provides an explicit local preparation label. No runtime code patch justified by this review. |

The Trackwork build-script patch is based on a hosted failure in which the Registrate mirror returned HTTP 502 for a Valkyrien Skies POM. It changes repository routing only, not mod behavior or checksums.

All outputs use a `blauncher-prep.1` version suffix to distinguish them from official releases. Each upstream dependency graph is retained except the explicitly recorded Trackwork Forge development pin. This does **not** mean all build-time VS Core revisions have been unified or that binary/gameplay compatibility is established. See `source-builds.json` for all exact tasks/properties/pins.

## Clockwork change and limitations

The gyro source imports and constructs AWT `Point`, then only uses its `x` and `y` fields. `patches/clockwork-no-awt.patch` removes that desktop UI dependency without replacing physics or changing the signal/angle mapping. The standalone test compiles and runs with only the `java.base` module and checks all 65,536 combinations of the four 0–15 redstone inputs plus integer bounds. Full Clockwork tests and Forge remapping are also requested by the workflow.

The Kotlin `redstonePower` property now has a different JVM type. Third-party add-ons reflecting/calling that property's old `java.awt.Point` getter/setter require review; no external ABI compatibility claim is made. The source's unrelated `PowerXZ` read-key inconsistency is intentionally not changed by this focused patch.

This is one desktop API cleanup, **not proof that Clockwork or its dependencies run on Android**. Rendering, native loading, other libraries and gameplay still need a real Android test after VS physics is available. Native-platform restrictions in Clockwork and the launcher's VS gate are not bypassed.

## Reproducible verification

`.github/workflows/mod-source-rebuild.yml` builds all three in isolated jobs on changes to this directory/tooling, with fail-fast disabled so every mod gets an independent result. It can also be dispatched when available in GitHub Actions. It:

1. Loads a full upstream commit pin and checks out that source without persisting credentials or fetching submodules.
2. Uses Java 17 and a declared Gradle version; never supplies project/provider credentials to upstream build scripts or invokes publishing tasks.
3. Applies the reviewed Clockwork patch after a clean/pinned-checkout check; runs its Java-base-only test before the full mod build.
4. Runs the explicit source/test/remap or reobfuscation tasks from the manifest. Failure is reported as failure, not Android-ready.
5. Inspects the resulting root Forge JAR: expected mod ID/class namespace, distinctive build label, required VS dependency, class major versions no newer than Java 17 and no direct AWT/Swing/JavaFX references in the mod's namespace.
6. Uploads reports/logs with hashes and exact source/build identity. After separate packaging checks, retains **Clockwork/Eureka experimental JARs** with licence/attribution, source patches, warnings and SHA-256 checksums for 14 days. Trackwork remains reports-only because its bundled assets are ARR. It does not install mods, activate wow! or publish an Android-compatible release. Nested/external dependencies are not certified for Android by this verifier.

`python3 -m unittest discover -s .github/scripts -p test_mod_source_builds.py -v` tests the inspector/policy offline with explicitly synthetic fixtures. The launcher retains its separate Android API/bitness and native compatibility tests.

Historical hosted outcomes are recorded in `docs/MOD-SOURCE-REBUILDS.md`; the newer download attempt is recorded separately in `docs/MOD-FORGE-DOWNLOADS.md` after execution. A successful source build is not a phone test. No new APK is needed merely to attempt these source builds, and the existing 2.11.5 preview is not replaced by them.

## Attribution and redistribution boundary

Clockwork and Eureka's reviewed root licences are Apache-2.0. The Clockwork source diff is a BLauncher compatibility modification; original code remains credited to the upstream authors. The Apache licence is retained in `licenses/Apache-2.0.txt`; upstream notices/assets must also be reviewed and retained as applicable before distributing binaries.

Trackwork's root `LICENSE.txt` grants MIT terms for code but explicitly excludes its `src/main/resources/assets/trackwork` directory, whose licence declares All Rights Reserved. Rebuilding code does not remove those restrictions. No assets are copied into this repository, and the workflow publishes no rebuilt binaries. Do not use the CurseForge project API credential as evidence of rights to modify/repackage these assets.

Trackwork's original code licence, including its explicit asset exclusion, is retained in `licenses/Trackwork-code-MIT.txt`.

The source checkout stays in the hosted runner. Approved Clockwork/Eureka download artifacts expire after 14 days; Trackwork binaries are not uploaded. Built JARs are not stored in Git. This repository stores only the pin manifest, a small source patch, tests, notices and build/report tooling.

Current download outcome: **Clockwork external-Architectury variant and Eureka JARs available; Trackwork compiled but full JAR distribution withheld for ARR assets.** See [MOD-FORGE-DOWNLOADS.md](../../docs/MOD-FORGE-DOWNLOADS.md) for actual results and the Eureka download. The new Clockwork-only run succeeded. Earlier overall failed runs remain documented as failures. Verified official originals for Create, Trackwork, VS and support libraries are linked separately; they are not rebuilds or Android ports.

## Latest-release selection (2026-12-03)

GitHub upstream tags/release metadata and source properties were checked for Minecraft 1.20.1 + Forge. The newest non-playtest release tags found were Clockwork `release/0.5.7.2`, Trackwork `release.1.2.4` (note the dot, not hyphen), and Eureka `release/1.6.4`. Numerically higher Clockwork `release/1.1.0-beta4` points to old Minecraft 1.18.2 Eureka-era source, not a newer Clockwork 1.20.1 release; it must not be selected by lexical version sorting. `playtest/1.20.1/0.5.8*` tags are excluded from the stable-release selection. This is the newest matching **upstream release-tag** selection observed, not a guarantee about every distribution site's listings.

Trackwork 1.2.4 retains its original VS/Core dependency graph and Create 6.0.8-289 build dependency. This does not certify it against the other rebuilt mods, VS 2.4.11 or Android. Forge remains the explicitly requested audited baseline 47.4.2; latest mod versions do not mean silently changing the game/Forge target.
