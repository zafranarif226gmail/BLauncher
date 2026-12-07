# wow! removed from the app

At the user's request, the automatic wow! setup feature has been removed, not just hidden:

- Removed the home button, dialog, progress/status UI and all eight wow-specific strings.
- Removed the app's Create-only / physics presets, installer, catalog/resolver, instance reservation/setup, compatibility preparation, archive validators and staging transaction code under `game/download/wow`.
- Removed the two game-launch busy checks that referenced the deleted installer. No installer remains that can become busy. The normal launch flow and its existing task-executor checks stay intact.
- Removed feature-specific JVM tests, hosted live-install environment/report steps and the old positive wiring verifier.
- Added a read-only removal verifier and synthetic negative fixtures. The hosted APK pipeline also scans actual packaged DEX/resources for the removed feature's class/resource markers before signature verification/publication.

## User data and other features

No cleanup/migration was added. Previously installed versions, Forge, Java runtimes, mods, configurations, generated reports, ownership markers and worlds are left on the device. Existing versions can still be selected through the normal version manager; removal does not automatically activate previously staged/incompatible mods or change their filenames/configuration. This does not certify existing mods for Android.

Creator credit, manual Minecraft/loader/mod downloads, normal launch, settings, offline functionality, Backup, Rust stage 1, multiplayer and saved join-server cards remain. The previously removed hosting section stays absent. No installed phone app, provider account, world or external service was modified during development; the user needs to install the new APK to get the UI change.

Standalone pinned mod-source build recipes, licensing evidence, native/JNI research, audit tools and earlier reports remain separate from the removed app installer. Their preparation contract is still API 30 / Java 17 with Android gameplay unverified. The source-build fixture now tests those actual recipe guards directly instead of reading the removed app catalog. No substitute automatic activation path, compatibility bypass or fake native library was added.

## Validation

Target: **2.11.11-rust-stage1-clean-home-preview**, code **200076**.

- `python3 .github/scripts/verify_no_wow.py`: no wow feature classes/resources/references in app source; normal launch/download, versions, credit and Backup remain.
- `python3 .github/scripts/verify_no_wow.py --apk <built.apk>`: scans packaged class markers and resource names without changing the APK, paired with the existing real APK packaging/linkage/signature verification. It is marker-absence evidence, not game execution.
- `test_removed_setup.py`: synthetic ZIP fixtures reject stale setup class/resource markers and missing DEX; accepted fixture bytes stay unchanged. Fixtures are not real APK/runtime tests.
- **38 offline Python fixture tests passed** after updating the standalone source-build contract test. No-hosting, Backup placement, Google-login-removal and Rust wiring checks passed.
- The existing selected JVM/Rust/native FPS regression suite, universal build, native ABI packaging, navigation linkage and APK signature checks remain required before publishing a separate preview. Previous releases are not overwritten.

Physical-device installation/upgrade and normal gameplay remain untested by this change. Nothing here claims completion of the Rust rewrite or a native Android physics port.
