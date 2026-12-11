# Independent Rust Android launcher — discovery, not a completed rewrite

## Request

Research Fold, Amethyst, Zalith, Mojo and MJ launchers; develop BLauncher's own program, loading screen, theme and logo, implemented in Rust. Do not change the trailer. Preserve the currently working launcher and user data until replacement scope and migration are agreed.

## Repository discovery

The current Android app derives from ZalithLauncher2. Renaming it or changing its theme would not make it an independently implemented launcher. `BLauncherCore/rust` already provides a small Rust JNI domain component (FPS options/history); `PetLib/rust` also exists. These do not constitute a Rust-owned launcher UI, installer or launch supervisor. See `docs/RUST-MIGRATION.md` for existing boundaries and unfinished milestones.

## Reference review

Reviewed GitHub repository metadata, top-level module listings and README through `gh api`. This is an initial architecture/documentation survey, **not** a full source audit or runtime/device test. No reference source or assets copied into this project.

| Requested reference | Repository | Observations from repository documentation |
| --- | --- | --- |
| Fold / Fold Craft | https://github.com/FCL-Team/FoldCraftLauncher | Android launcher; HMCL-derived core functionality and Amethyst/Pojav backend; separate FCL, LWJGL and supporting modules. README describes runtime imports, mod loaders, touch controls, resource management and themes. GitHub identifies GPL-3.0. |
| Amethyst | https://github.com/AngelAuraMC/Amethyst-Android | Pojav-derived Android project, `app_pojavlauncher`, JVM/LWJGL glue and installer tooling. GitHub identifies LGPL-3.0. |
| Zalith | https://github.com/ZalithLauncher/ZalithLauncher2 | Compose/Material Android UI with Pojav launch engine; separate input, controls and native modules. GPL-3.0 plus stated additional terms: retain applicable notices, distinguish modified builds, do not copy proprietary policy documents. Current BLauncher is derived from this codebase. |
| Mojo | https://github.com/MojoLauncher/MojoLauncher | README calls it “MojoLauncher (a.k.a. MJLauncher)”; Pojav-derived, modules `app_mojo`, `mojoexec`, `sdl`, `glfw`. Documentation describes instances, modpack import and renderer work. GitHub identifies LGPL-3.0. |
| MJ | Potentially the same project as Mojo; user confirmation required | Search also finds https://github.com/BOMBA-NA/MJLauncher; metadata has no detected license and root lookup did not yield inspectable contents in this survey. Do not assume it is the intended reference or copy from it. Ask for a URL if a distinct launcher is intended. |

Licenses listed above are initial metadata observations, not a substitute for checking each particular file and bundled dependency before reuse. Public availability alone is not permission to copy. Do not import third-party agent-instruction files or build secrets.

## Initial boundaries and confirmed user choice

- Own Rust domain code: instance model, version metadata validation, installation plans, safe file paths, downloads/checksums, Java/runtime selection, launch argument construction and process state.
- Own UI and identity: loading state based on actual work (no fake completion), original theme/navigation, own brand assets with requested creator credit.
- Android boundary: lifecycle, storage permissions, surfaces/input, system APIs and JNI where required. Choose a Rust UI toolkit after Android surface/IME/accessibility feasibility work, not by promising an entirely Rust dependency tree.
- Minecraft remains Java and requires an Android-compatible JVM. Graphics bridges, LWJGL and native drivers remain distinct dependencies. A Rust launcher does not rewrite Minecraft or guarantee higher FPS.
- Reusing permitted reference engine components is different from cloning an app. Agree whether the user wants independently authored launcher logic with allowed engine reuse or an entirely new launch/graphics backend before implementation.
- Keep the released app operational. New implementation can live in an isolated directory within this repository/current branch without inheriting the old application source, before any cutover. An independently installed test package would require a deliberate package-ID and data-import decision.

## Gates before claiming a usable replacement

1. Confirm independent implementation versus staged migration, permitted reference engine reuse, identity direction and which MJ repository is intended.
2. Source-level review of the relevant runtime/launch/input modules and file-level dependency/license inventory.
3. Rust core and isolated UI prototype; tests for paths, corrupt metadata, checksums, cancellation/retry and state transitions. No placeholder Play action presented as working gameplay.
4. Android build, then genuine JVM/render/input integration and Microsoft authentication without embedded credentials or authentication bypass.
5. Physical-device vanilla launch tests before mod-loader/device compatibility claims; data-safe migration/rollback and notices before replacement release.

## Confirmed choice and first implementation slice

User selected **an independently written backend too**, not staged migration or copied engine code, and explicitly requested retaining the logo. New original Rust program lives in `independent-launcher/`, outside existing Gradle modules. No reference launcher code has been imported. The initial foundation implements validated IDs/paths, installation budgeting, SHA-256 format parsing, launch-argument skeleton, runtime/memory checks and event-driven loading state with tests and an explicitly simulated host diagnostic. It is not a completed Android app, download client, authentication flow or game-launch backend. Original theme tokens/credit are preserved; actual loading UI remains unimplemented. The existing logo is reused, not regenerated.

The isolated program has no Cargo dependencies. Rust standard library, Android OS, JVM, and eventual graphics libraries are separate dependencies, not falsely described as authored entirely in Rust. There is no FPS or full-compatibility claim. Current app, user data, published APK/site and trailer remain unchanged.


## Targeted source-interface reading

After the initial README survey, fetched recursive source trees and read targeted launch/runtime excerpts via GitHub Contents API. This is still **not a whole-codebase audit**. No snippets were copied into the independent implementation.

- Fold `FCL/src/main/java/com/tungsten/fcl/game/FCLGameLauncher.java`, blob `290a99dc9a1fdc5ad4afbafd4ba3f23a436aacf7`: extends a default launch abstraction, accepts repository/version/auth/options, exposes a bridge result, and applies renderer-specific configuration adjustments before launch. Its source header identifies HMCL provenance. Independent rewrite needs separate metadata/options, runtime and renderer policy boundaries; it must not silently edit users' mod configs.
- Amethyst `app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/utils/JREUtils.java`, blob `5c7e51d737459ea345472d9c31f3b00c1bbb5e1b`: native JVM-library loading, environment and library-path setup, runtime selection, renderer loading, `VMLauncher` invocation, native surface bridge setup/release and hooks. A Rust argument vector alone cannot replace this Android runtime integration.
- Zalith `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/game/launch/JvmLauncher.kt`, blob `8cf686e75172a39b05765160fa26ed0647342098`: lifecycle/context-dependent launch abstraction, runtime/component initialization, argument preparation and JVM invocation. Original Rust code must separate lifecycle cancellation from process completion; old Kotlin is not imported into the new crate.
- Mojo `app_mojo/src/main/java/git/artdeell/mojo/utils/JREUtils.java`, blob `1dee69654537aa576e5d6367ee08659ae99ab13c`: environment mapping, native library-path/override boundary and explicit native runtime/AWT libraries. Do not mistake JNI declarations for an implementation of JVM execution, graphics or AWT.

Primary next integration risk is Android JVM + native-library namespace + window/input lifecycle, not merely drawing a home screen. The first domain milestone intentionally does not claim these interfaces exist.

## Verification receipt — foundation only

- First hosted run https://github.com/zafranarif226gmail/BLauncher/actions/runs/48781112669 **SUCCESS** for initial domain tests, clippy and ARM64 library check. Local artifact download failed at the redirected storage endpoint; no local Rust execution or artifact inspection is claimed.
- Final hosted run https://github.com/zafranarif226gmail/BLauncher/actions/runs/48781359772 **SUCCESS**, job **149970361101**, tested source **204608f39**. **15 integration tests** (12 domain and 3 CLI), host unit/doc harnesses, offline `clippy --all-targets -D warnings`, `cargo check --lib` for `aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`, `i686-linux-android`, formatter parse without changing tested sources, and CLI help/demo all passed. No third-party Cargo dependencies or inherited launcher modules used.
- Android target checks compile the Rust **library only**. They do not link/package an APK, exercise Android lifecycle, render a UI, authenticate or launch Minecraft. No device testing or performance claims.
- Evidence artifact `independent-rust-foundation-evidence` retained by Actions for 14 days. All original app/source/assets/releases/site/trailer and unrelated workspace files remain untouched by this foundation (except additive documentation/CI registration).

## Next implementation slice — original Rust Android shell

User authorized proceeding. Added an isolated `NativeActivity` implementation using
only Rust std and explicit NDK ABI declarations, plus the existing approved B logo.
Includes a real initialization/result screen, Continue, Home/Status/About navigation,
rotation-aware letterboxed rendering and matching input mapping, native back behavior,
window/input lifecycle handling and a separate private storage directory. New package
`com.blauncher.rust.preview` does not overwrite the working app. C is used solely for a
compile-time ABI-layout audit, not as application code; Android's platform activity is
not presented as authored Rust. No custom Java/Kotlin classes, inherited launcher code,
network permission, fake Play button or staged fake loading percentage.

The software UI is a minimal original shell spike, not a Minecraft renderer. Accessible
text/IME, localization, controller support and process-death state restoration remain
unfinished. Main-game backend, metadata/download/auth and JVM/native graphics integration
also remain unfinished. Publication is gated on host tests, four-ABI native linking,
APK static/signature checks and real API 29 x86_64 emulator smoke tests. Build and emulator
results are recorded separately below; creating CI definitions alone is not a pass.

### Rust Android shell delivery receipt

Workflow https://github.com/zafranarif226gmail/BLauncher/actions/runs/48784828835
**SUCCESS**, job **149982371689**, source **f9701f350**. All **20 host integration
tests** (12 foundation, 3 CLI, 5 shell), clippy, four-ABI native linking, official NDK
layout assertions, APK inspection/alignment/debug-signature verification and actual
API 29 x86_64 emulator install/render/navigation/rotation/resume/restart checks passed.
The emulator smoke gate requires native page-change logs and nonblank cream/green
pixels, not just an installed package or a screenshot file existing.

Published prerelease:
https://github.com/zafranarif226gmail/BLauncher/releases/tag/rust-shell-preview-f9701f35

APK **BLauncher-Rust-shell-preview.apk**, asset **865362872**, **1,475,286 bytes**,
SHA-256 **f4dac834678eda3ac82d72ef5f7987f6d0d49598b8fa3bbcfc029c4960e8cf70**:
https://github.com/zafranarif226gmail/BLauncher/releases/download/rust-shell-preview-f9701f35/BLauncher-Rust-shell-preview.apk

Published `verification.json`, `emulator-verification.json`, SHA-256 sidecar and eight
`emulator-*.png` screenshots document the shell. Screenshots are actual emulator
captures; separately archived host previews are labelled host renders. Release asset
metadata and job/step conclusions confirmed via GitHub API. Local release/log downloads
were blocked at redirected storage endpoints; no local APK transfer/inspection,
personal screenshot visual inspection, local Rust execution or physical-phone testing
is claimed. APK static checks and emulator execution occurred in the successful hosted
job. The legacy APK/site/trailer are unchanged; this is a separate test package, not a
replacement production launcher, and **Minecraft launch is still not implemented**.
