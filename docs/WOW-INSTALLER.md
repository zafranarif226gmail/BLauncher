# wow! automatic game setup — 2.11.3 experimental

The button is now **directly below the creator credit on the home screen**, not
above the version selector. The credit → Backup placement in Other is unchanged.
No version selection or manual Forge installation is needed for this flow.

## New ordered Android setup

1. Require Android 11+, 64-bit process, closed game and internet access.
2. Prepare the APK's Android-specific `Internal-17` runtime, unpacking it when
   needed. Check Java major version, matching CPU and 64-bit architecture; no
   desktop Java fallback, no changes to the global Java preference.
3. Reserve a uniquely named, isolated managed `BLauncher-wow-1.20.1-Forge-47.4.2-*`
   instance, or reuse an owned, completed one whose parsed version still matches.
   Never overwrite an unowned or partial instance. Partial instances are preserved.
4. Fetch the exact Forge 47.4.2 installer metadata. Await the production
   `GameInstaller.getTaskPhase()` pipeline: Minecraft 1.20.1 download, Forge
   processor execution through the existing Android JVM service, merged files
   and isolation configuration. Progress shows the real current task. A private
   work directory prevents clearing the ordinary installer's shared temp cache.
5. Verify the installed version and configure only its instance to Android Java
   17. Mark the managed game install ready and refresh/select it.
6. Resolve/download/check the main mod stack, then run a **device-native gate
   before activation**. This also runs on identical-pack retries.

A Minecraft/Forge failure or cancellation never advances to mods. A later mod
failure leaves the completed game installation in place. A retry can reuse it.
This is structured coroutine execution, not an asynchronous callback that starts
mods before the base installation has finished.

## Android compatibility is a gate, not a conversion claim

The new scanner reads bounded nested JARs and native payloads, ELF class/machine,
Android note/linker markers and desktop glibc indicators. Platform variants are
grouped by library name; every discovered native library needs a matching 64-bit
Android candidate for the current CPU. Unknown, desktop-only, wrong-CPU and
missing physics support stop activation. It does not assume that a Linux ARM64
binary supports Android/Bionic.

`wow-android-compatibility.txt` in the managed instance records static findings
and local device model, Android, ABI and RAM. That device data is **not uploaded**.
The app does not fake an Android port by renaming a PC library, delete mod payloads,
swap unrelated libraries, disable thermal protection or promise mod/FPS support.
Matching markers are not execution proof: even a static pass needs a phone test.

**The existing desktop physics mod pack is expected to be blocked on ARM64
Android until actual compatible upstream native physics binaries are available.**
The base Minecraft/Forge instance is kept, but unsupported mods are not activated.
No claim that every PC component has been replaced is made. The bundled Android
Java/LWJGL/renderer bridges are existing launcher adaptations, not a port of every
third-party mod dependency.

## Validation limits

Tests cover ordered setup, failure/cancellation, ownership/retry/data preservation,
ELF Android/desktop/wrong-CPU/nested cases, and platform rejection before atomic
commit. A hosted live check downloads the official Forge installer, verifies its
SHA-1 and install metadata, and analyzes the real mod pack for ARM64 Android
blockers. **That is not execution of the full Android Forge install pipeline or
Minecraft on a phone.** The full auto-setup UI, Android JVM processors, actual
renderer/native linking and gameplay still need physical-device validation.

The older 2.11.2 verification below proves mod file installation only. It does not
supersede the new native gate or certify Android gameplay. Trackwork/Eureka remain
outside this main-stack preset. The public website/ZIP are not updated here.

---

# Historical 2.11.2 file-install verification and implementation details

# wow! automatic main-stack mod installer — experimental

Button placement: immediately above the selected version selector/name on the
launcher home screen. The confirmation dialog lists the requested preset and
warnings, then **Install mods** performs real downloads. Progress, cancellation,
errors and a verified-install result are shown in the dialog.

## Target

- Android 11+ (API 30), 64-bit launcher process; the launcher's global minSdk
  remains 26, so this feature does not remove older-Android launcher support.
- Existing isolated Minecraft 1.20.1 / Forge **47.4.2** instance.
- Installed compatible **Java 17 64-bit**, selected by the instance or the normal
  global/autopick algorithm. The installer does not silently change Java settings.
- Create **6.0.8**, Valkyrien Skies **2.4.11 or newer**, Kotlin for Forge **4.11.0**,
  Architectury (>=9.1.12), and a current Forge 1.20.1 Clockwork release, plus required dependencies.
- This main-stack preset reflects the latest supplied list. It does **not**
  silently include Trackwork or Eureka; those need compatible versions selected
  separately. Flywheel is not blindly added as a separate old Create dependency.

The Clockwork development source at commit
`260c6a25ca6066f2a1ac141c628636ea3823b4bd` lists Create >=6.0.7,
Valkyrien Skies >=2.4.13, Architectury >=9.1.12 and Kelvin >=0.5.2.
Those development requirements are **not** assumed to describe every published
release. The installer checks the actual downloaded releases instead.

## Resolution and verification

`WowResolver` calls the official Modrinth API using exact Forge/1.20.1 filters,
chooses roots first, recursively includes required dependencies, follows exact
version pins, detects conflicting pins and declared incompatibilities, and
excludes optional mods. There is a 40-version/512 MiB total download limit.
Only official Modrinth HTTPS CDN JAR filenames with SHA-512 hashes are accepted.
No CurseForge credential, mirrored/borrowed key or authorization bypass is used.

This is deliberately conservative, **not a general-purpose SAT/backtracking
solver**. If the latest matching root candidates conflict, the install stops
with a useful error instead of guessing a compatible older Clockwork release.
Required dependencies absent from Modrinth stop the install; it does not scrape
or redistribute files from elsewhere.

All downloads go into a unique same-filesystem staging directory. SHA-512 and
exact file sizes are checked independently of the download engine. The TOML 1.0-capable production
JAR validator reads Forge `mods.toml`, manifest-resolved versions and bounded
`META-INF/jarjar/*.jar` metadata to check mandatory client/BOTH dependency ranges.
Minecraft, Forge, Java and Kotlin language-provider versions are included. Forge
language-loader wildcard ranges (`*`) are honored for embedded libraries.
Missing/unresolved/incompatible requirements abort before the mods directory is
changed. No mod code is loaded or executed by verification.

## Existing-data safety

- Requires an isolated game directory, no active game process and an empty mods
  directory (or a byte-for-byte identical previously installed preset).
- Never deletes/merges/replaces an existing non-empty user mod collection.
- A per-game file lock prevents concurrent wow! installs. The main launch flow
  rejects launches while an install is active and checks again before handoff.
- Storage/thermal protection is retained. Files are checked again before commit.
- The final mods directory appears via a single atomic directory rename; no
  destructive fallback when the filesystem does not support atomic rename.
- Download/check/cancellation errors clean staging and leave the old mods folder
  untouched. A hard process kill can leave a uniquely named staging directory,
  but it is not an active mods directory and contains no user world's data.
- `.blauncher-wow.txt` records chosen project/version IDs, filenames and SHA-512
  values in the installed directory. Retrying an identical preset verifies hashes
  rather than redownloading. A later catalog version change will not overwrite
  that existing preset: use another clean instance if updating.
- World saves, account data, JVM/renderer settings and the heavy profile are not
  changed. No automatic launching of the downloaded pack.

## What “support” does and does not mean

The button supports experimental **installation** on Android 11+, not certified
Minecraft/native physics execution. A successful Forge-range check does not prove
Android/Bionic native-library support or a playable physics tick rate. The launcher
cannot turn a desktop Linux native binary into an Android library by relabeling it.
No all-mods-together phone test, FPS boost or complete Rust rewrite is claimed.
Back up worlds, choose the renderer appropriate to the actual GPU/mod release,
and test a new world before using valuable saves.

## Test plan

`WowInstallerTest` covers environment/filename/URL/hash gates, root version pins,
transitive cycles, missing and conflicting dependencies, wrong loader,
incompatibilities, Maven ranges, real JAR staging, atomic install/idempotence,
existing files, integrity/range failures, cancellation and concurrent additions.
`WowLiveInstallTest`, enabled only with `BLAUNCHER_WOW_LIVE=1`, uses the same resolver,
validator and transaction against real official Modrinth metadata and downloads.
Its report is `ZalithLauncher/build/reports/wow-live-install.txt`; the APK CI runs
and archives it. A passing test certifies installation checks only, never gameplay.

## Verified published preview

Source `8e61296a259ab4daf07b70c433bdb4a371f00d39`, version
`2.11.2-rust-stage1-wow-preview` / code `200067`.
[Hosted run 47446510386](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47446510386)
**SUCCESS**: actual public metadata/six JAR downloads, SHA-512 and exact sizes,
actual Forge/bundled dependency ranges and atomic install, plus fixture tests,
Rust/JNI/native FPS/preservation checks, Android assembly/four ABIs/videos/linkage/signature.
The full hosted live report is [WOW-LIVE-VERIFICATION.txt](WOW-LIVE-VERIFICATION.txt).

| Project | Version tested | Modrinth project / version IDs |
| --- | --- | --- |
| Create | 6.0.8 | LNytGWDc / 8amzvn9x |
| Valkyrien Skies | 2.4.11 | V5ujR2yw / pOkdwuUh |
| Kotlin for Forge | 4.11.0 | ordsPcFz / hmeyC41q |
| Architectury | 9.2.14 | lhGA9TYQ / 1MKTLiiG |
| Clockwork | 0.5.7.2 | 84USeAvk / 59xsEihl |
| Kelvin | 0.5.2 | dJYaD0al / ksuir4gC |

The released Clockwork JAR actually requires VS >=2.4.8, Create >=6.0.7,
Architectury >=9.1.12 and Kelvin >=0.5.2; do not confuse its published
requirements with the development branch requirements above. Create's actual JAR
bundles Flywheel 1.0.5, Ponder 1.0.91 and MixinExtras 0.4.1. Future API candidates
can change: the app revalidates before installation and fails closed on conflict.

[Published APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-8e61296a/BLauncher-fix-preview-universal-debug.apk)
— **460,061,587 bytes**; GitHub asset SHA-256
`d79dbb40e5268a50558d7ea543966dfbd59ab94e0173fb7b8db3dc64fca9e799`.

No phone gameplay/native physics/FPS result is implied. The existing public
website and ZIP were not redeployed; they still describe the old 2.11.0 preview.


## 2.11.3 published verification

Source `3856d7c6648fc6ddc908ea0afaaa08c3db99dcc9`;
[run 47449341189](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47449341189)
**SUCCESS**, including setup/native/ownership fixtures, official Forge installer
actual transfer/hash/metadata, actual mod downloads and **correct Android native
activation rejection**, plus APK assembly, four ABIs/videos/linkage/signature and
Rust/JNI/native FPS/preserved-feature tests.

Concrete payload: VS 2.4.11 has `libKrunchJni64.so` (ELF x86_64) and
`libKrunchJniarm64.so` (ELF ARM64), both showing desktop glibc indicators, with no
identified Android marker. Windows/macOS Krunch variants are also present.
The static preflight blocks activating this physics pack on ARM64 Android. This
is not an Android port or a successful phone gameplay result. The expected
negative native test is an explicit acceptance criterion, not a suppressed error.
[Full new hosted report](WOW-ANDROID-VERIFICATION.txt).

The real official Forge installer transferred was 6,068,667 bytes with SHA-1
`6a26062acb56e513e609379867b930a1feda3760`. Android processor execution through this
new auto-setup UI still requires a phone test; hosted tests do not demonstrate it.

[2.11.3 APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-3856d7c6/BLauncher-fix-preview-universal-debug.apk)
— 460,082,407 bytes; GitHub asset SHA-256
`adc06eaed44f749ca0f66ba2d4eb148b096a23b9dd2fb780f86c7c41c0a6f2c1`.
Version code `200068`. Separate debug-signed experimental package. Website/ZIP
remain at their older published version; use this direct release for this feature.
