# BLauncher upstream update: Zalith Launcher 2.9.2

## Source target and scope

- Official release: https://github.com/ZalithLauncher/ZalithLauncher2/releases/tag/2.9.2
- Pinned source commit: `ea0a8a64cc2127be605c49117eeb33fbaaf9a49b`.
- Original fork snapshot was labelled 2.8.1. Comparing upstream first-parent source trees identified `67c63a9ee87e66e03effe6fff3ab8cca2970f197` as the closest base: only four files differed across launcher Java/Kotlin, PetLib, LWJGL, CardGrid and Guide (fork addon pages and PetLib build integration). This is a source-comparison baseline, not an invented Git ancestry relationship.
- Imported the baseline→2.9.2 changes with three-way conflict resolution on this session's existing branch. Upstream GitHub workflows were not imported; BLauncher retains its own test/signing/release policy. No branch switch, user-game migration, world edit, hosting API call or device installation was performed.

The source update includes GPU-oriented PetLib player rendering/model changes, high-resolution skin handling, startup initialization ordering, RTL icon correction, the 2.9.2 GLFW/input crash reversion, revised addon search/favorites layouts, download timeout/mirror changes, split settings registries, guide/gamepad/background improvements, translations and NoteWeaver support. This is more than changing a version string. It is not an Android mod/physics port or completion of the Rust rewrite.

## Preserving BLauncher behavior

- Kept BLauncherCore Rust stage 1, actual measured FPS and heavy-profile integration, local/offline mode, creator credit/link, startup/provider videos, Other settings, encrypted backup/restore isolation, CurseForge access/error handling and device protection.
- The upstream startup fix now initializes native/MMKV/settings/logging before task keepalive. Backup recovery/process exclusivity still runs before those initializers; a pending restore is not raced by normal file consumers.
- Upstream replaced `AllSettings` with six registries. Built-in references now use those registries. The eight fork-specific settings live in `BLauncherSettings` with identical persisted keys/defaults/ranges; initialization and reload are wired explicitly. No keys were renamed or user configuration cleared.
- **wow! and the added Servers hosting feature remain removed.** No automatic mod activation path was recreated.
- BLauncher application ID/data paths, debug signing configuration, creator credit and release pipeline are preserved. A small plain **BLauncher — Unofficial Modified Version** caption identifies the fork as required by the upstream licence; it is not a warning dialog.
- Upstream's optional proprietary legal-document injection is retained in its supported no-private-token fork-build mode. No private legal repository/token was accessed, no proprietary terms were invented, and no agreement was accepted for the user. Open-source licence/copyright materials remain intact.

## Exact upstream binary inputs without a huge Git patch

The upstream runtime/AAR/JAR update comprises **23 inputs / 177,940,972 bytes**. They are pinned in [`upstream-2.9.2-assets.json`](../third_party/zalith/upstream-2.9.2-assets.json), with target SHA-256/size and the known previous digest. Instead of committing roughly 178 MB of replacement binaries, the trusted build step stages them from the exact public GitHub commit before Gradle runs:

```bash
python3 .github/scripts/prepare_zalith_assets.py --download
./gradlew :ZalithLauncher:assembleDebug
```

This command is for a **source/build checkout**, not a Minecraft installation. It only accepts fixed runtime/lib paths, rejects symlink/path escapes and unknown locally modified files, uses temporary downloads with exact size/hash verification before replacement, and leaves original files untouched on failed verification. Already-correct inputs require no request. Gradle's `verifyPinnedUpstreamAssets` preBuild dependency independently rejects old/changed bytes, so an unstaged local build cannot silently package old SDL/LWJGL/JRE inputs with new source. The runtime assets in the interactive source checkout have not been replaced; hosted builders stage the new inputs and package them. Public native binaries retain their upstream Android provenance; no desktop mod library is renamed or converted.

[`upstream-2.9.2.json`](../third_party/zalith/upstream-2.9.2.json) records source provenance and pristine hashes for eight key rendering/input/startup files. The EGL bridge keeps BLauncher-specific functionality while integrating upstream changes.

## Validation and limits

Published fork version: **2.12.0-rust-stage1-zalith-2.9.2-preview**, code **200077**. This version distinguishes BLauncher from upstream 2.9.2.

- **42 offline Python fixture tests passed**, including atomic loader/checksum/path/unknown-file negative cases. Standalone pinned mod-source tests/audits remain separate from the removed wow! installer.
- Upstream provenance/source checks, wow/hosting absence, Google-login removal, Backup placement and Rust integration checks passed locally.
- The first hosted run exposed two upstream PetLib tests requiring an ignored generated Blender rig-export fixture (99/101 tests passed; the two rig-export tests failed because that fixture was missing). CI now generates the fixture using upstream export/reference/merge/validate tools with Blender Python 5.0.1 rather than skipping the tests or substituting the built-in model.
- Hosted pipeline stages all exact binary inputs, tests both Rust cores, runs selected preserved/new upstream JVM regressions, assembles all supported native ABIs, verifies packaged videos and removed-wow markers, and checks navigation linkage and APK signature before a separate preview publication.
- APK compilation/automated tests are not physical-device evidence. GPU rendering, high-resolution skins, startup/backup recovery, controls, downloads, game launch, performance and upgrade behavior still require phone tests. No FPS, compatibility or crash-resolution guarantee is made.

## Published build receipt

- Source: `b077b1be1` (full source SHA in the linked run); provenance and source patch first committed in `8abbf806e`.
- Validation/publication: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47752577794 — **SUCCESS**.
- APK/test job: `146408583948`; publication job: `146412724422`; both successful.
- Release: https://github.com/zafranarif226gmail/BLauncher/releases/tag/fix-preview-b077b1be
- APK: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-fix-preview-universal-debug.apk
- Published size: **455,274,116 bytes** (GitHub release asset `843978459`).
- Published SHA-256: `15ef6bd72512e8c7b35949603bb39edbc1c095849362965aa187eea706e5f698` (GitHub asset digest; downloadable `SHA256SUMS.txt` accompanies the APK).
- The successful hosted run passed the Blender fixture generation/validation, both Rust test suites and BLauncherCore clippy, exact 23-input staging and Gradle verification, selected JVM regressions, universal APK build, all-four-ABI native/video inclusion, no-wow packaged scan, navigation-linkage policy and APK signature checks. Local 42 Python fixtures and source-preservation checks also passed after the callback fix.
- During integration, the Kotlin compiler found three fork callbacks accessing the new composable-only setting accessor outside composition. Fixed with non-composable `getValue()` in intro callbacks/initialization and a composition-level colour snapshot; no intro/colour feature was removed to make the build pass.
- AndroidX diagnostic policy reported no invoked missing classes or missing-owner/static/direct suspects. Some exact virtual/interface definitions were not local to their invocation owner and may be inherited; this static result is not proof that every navigation path works on-device.

### Installing this test build

Back up launcher settings and valuable worlds first. This is a debug-signed test preview, not a production-signed Zalith update. It retains the existing BLauncher preview application/signing configuration and raises its version code; it does not contain a user-data deletion/migration step. Android still enforces signing/application-ID compatibility. **Do not uninstall an existing launcher just to overcome a signing mismatch**: keep the old app/data and use its backup/export flow. Verify startup, restore, settings, intro playback, renderer/player preview, downloads and a normal game launch on your phone before relying on the build. No device was connected and no games/worlds/mods were removed or rewritten by this integration session.
