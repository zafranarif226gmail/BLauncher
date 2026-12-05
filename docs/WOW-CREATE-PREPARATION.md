# Create-only compatibility setup and four-mod preparation

Version: **2.11.5-rust-stage1-create-preview / 200070**.

Scope selected by the user: work on Create independently; prepare source/dependency compatibility for Clockwork, Trackwork and Eureka while leaving Valkyrien Skies' physics engine unchanged.

## Real launcher changes

The home **wow!** dialog remains below the creator credit and now has two explicit choices:

- **Create only — experimental Android setup** (initial choice): installs Minecraft 1.20.1 / Forge 47.4.2 with the bundled Android Java 17 and Create 6.0.8 plus required dependencies. It uses its own owned instance, separate from the original physics-pack instance. It does not install Clockwork, Trackwork, Eureka or Valkyrien Skies.
- **Original physics pack — Android physics blocked**: retains the original catalog and full native-physics gate. This is not an Android port. Trackwork and Eureka are still not activated by this choice.

There is no silent fallback from one choice to the other. Profile-specific owner/ready markers prevent cross-reuse. Old completed physics instances retain their original ownership token and can still be recognized. Unowned and incomplete instances are not overwritten.

For Create-only, the installer writes this supported Flywheel 1.x Forge setting in that new instance's `config/flywheel-client.toml`:

```toml
backend = "flywheel:off"
```

This disables Flywheel's advanced instancing/indirect backend. It is **not** a new OpenGL driver or an Android port of Create, and does not guarantee faster rendering, correct visuals or working gameplay. It may reduce performance. The launcher's selected renderer and other instances are unchanged. No settings are applied automatically to existing user-created instances.

Existing Flywheel configs are never rewritten. A config with the expected root setting is accepted unchanged; a different, malformed or oversized config stops this setup with instructions rather than losing user settings. Config symlink files/directories are refused. Reopening/retrying checks the config again even when the JARs are already installed.

Native inspection remains enabled for both choices. Only Create-only does not require the presence of a ship-physics native library; any native libraries actually present still undergo the same CPU/Android/glibc checks. The full physics preset still requires matching Android physics support.

## Basis for the Flywheel change

Reviewed upstream source snapshot: [Engine-Room/Flywheel f3029f6373a25c7f4e8565c5f6931b167fc63ee9](https://github.com/Engine-Room/Flywheel/tree/f3029f6373a25c7f4e8565c5f6931b167fc63ee9).

- `forge/src/main/java/dev/engine_room/flywheel/impl/ForgeFlwConfig.java`: declares the root `backend` config key and registers a Forge CLIENT config.
- `common/src/main/java/dev/engine_room/flywheel/impl/BackendManagerImpl.java`: registers the `flywheel:off` backend.

The hosted test also inspects these corresponding classes in the **actual Flywheel JAR bundled inside the resolved Create artifact**, rather than relying on development source alone. Constant/class inspection still does not execute the renderer.

## Clockwork, Trackwork and Eureka preparation

`WowPolicy.preparationRoots` adds Trackwork (`trackwork`) and Eureka (`EO8aSHxh`, mod ID `vs_eureka`) to the existing Create/Clockwork/VS dependency set. It is used only by opt-in hosted preparation tests; neither production install choice uses it.

`WowPreparationLiveTest` resolves Forge 1.20.1 releases from official Modrinth metadata, downloads unmodified official artifacts into a temporary preparation directory, verifies SHA-512 and size, and validates actual Forge/JarJar dependency declarations for all four requested mods and their dependencies. It records exact versions/hashes and ranges. It never commits this preparation set into a `mods` directory, bypasses a native gate, or claims to rebuild third-party source.

The exact source snapshots, external Core/Krunch dependency issue, development-vs-published version differences and asset licence restrictions are recorded in [WOW-ANDROID-PORT.md](WOW-ANDROID-PORT.md). No modified third-party assets or binaries are redistributed by this work. No native physics replacement is implemented.

## Verification

Local source checks and credential-probe regressions pass. Hosted run [47458284496](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47458284496), attempt 2, **passed** Android compilation, offline Kotlin regressions, live artifact checks, packaging, ABI/linkage checks and APK signature verification, and published the preview. The first attempt stopped on a Forge installer checksum mismatch; the unchanged strict check passed on a fresh rerun. The inconsistent first response's cause is not established. See [WOW-CREATE-VERIFICATION.txt](WOW-CREATE-VERIFICATION.txt).

[Download the 2.11.5 preview APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-efa25854/BLauncher-fix-preview-universal-debug.apk) (460,090,295 bytes; SHA-256 `c115bc768b598d078b043df611607e1305fa497ec0832c318dd54a8cadbc48ca`). A successful APK build is **not** an Android gameplay test.

Verified public candidates: Create **6.0.8**, Clockwork **0.5.7.2**, Trackwork **1.2.3**, Eureka **1.6.4**, with VS **2.4.11**, Kotlin for Forge **4.11.0**, Architectury **9.2.14** and Kelvin **0.5.2**. Their Forge ranges passed as a set. Only Create-only is made available as a new experimental install choice; the preparation set is not activated.

New checks cover profile isolation, legacy ownership, config creation/preservation, malformed/oversized configs, symlink rejection, the unchanged physics-required choice, and separation of preparation from activation. The live Create-only check exercises verified JAR installation and idempotent retry using the native gate and Flywheel config. The live ship preparation check must preserve the current Android-physics block.

## Phone test still required

1. Install the new preview, open **wow!**, and explicitly leave **Create only** selected.
2. Let Java/Minecraft/Forge/mod setup finish. Select its `BLauncher-wow-create-…` instance if necessary.
3. Launch a **new disposable world** and test basic Create blocks/contraptions. Do not start with an important save.
4. If it fails, retain the launch crash log and `wow-android-compatibility.txt`. Record the selected renderer; the native preflight report does not diagnose OpenGL problems.

Clockwork/Trackwork/Eureka gameplay remains blocked on the separate Valkyrien Skies Android physics work and subsequent on-device tests. Do not describe those three as fixed or the five-mod pack as working.
