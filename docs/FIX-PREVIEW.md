# BLauncher fix preview

## What changed

- Remove two unreachable, incomplete data-pack screen files from the original checkout.
  They referenced missing navigation keys, missing category enums and a nonexistent
  installer callback signature, preventing the application from compiling. No working
  navigation entry pointed to those screens; data-pack installation is not claimed.

- Correct cargo-ndk command argument ordering; compile PetLib for all four APK ABIs.
- Remove the optional Compose debug inspector from distributed APKs and avoid
  importing a second Material3/Foundation/UI implementation through MaterialKolor.
  These are compatibility hardening changes, **not confirmation of a particular
  user's crash root cause** without their stack trace.
- Bundle the two supplied provider videos offline. Download → Mods plays the
  remembered provider's intro, and changing to CurseForge/Modrinth plays its clip.
  Clips are non-looping, skippable, paused in the background, released on dismissal,
  and dismissed on playback error or after a 30-second timeout.
- Show the owner-supplied 25.4-second BLauncher startup video, bundled offline.
  The source video repository now includes BLauncher_Intro.mp4. Skip/Back,
  lifecycle pause/resume, playback errors and a 30-second timeout are handled.
- Settings → Other settings: independent startup/provider switches, phone protection,
  storage reserve, game FPS target (1–900), existing wallpaper picker, and hex theme colour.
- FPS controls write Minecraft's `maxFps` option at the next launch when enabled.
  Disabling stops future overrides; it does not restore an earlier game option.
- Protect download writes, archive expansion and installation copies with a free-space
  reserve (default 512 MiB; adjustable 256–4096 MiB). Unknown archive sizes are checked
  periodically while streaming. Check new game launches as well.
- Block guarded workloads at battery temperature ≥45°C, Android thermal status ≥3,
  or unplugged battery ≤10%. Missing sensor values are shown as unavailable, not invented.
  Safety failures stop the file fetcher rather than retrying mirrors.
- Reject path traversal and existing destination symlink escapes in Modrinth manifest
  paths and shared archive output handling. Copy failures propagate instead of being
  treated as success and deleting the staged installation.
- Honor the extraction cancellation callback's return value.

## Important limits

Protection cannot control other apps, reserve filesystem capacity atomically against
all concurrent writers, repair a battery, measure its real remaining capacity, or
cool a phone. Android's reported battery health is not a diagnostic guarantee.
Battery temperature is not SoC/CPU temperature. Sensors may be absent. Checks don't
terminate a game already running. The OS remains responsible for emergency shutdown.
900 is an upper configurable FPS target, not a guaranteed frame rate or booster.

This branch retains Android 8.0+ (API 26). A public preview is **debug signed**, with
application ID `com.movtery.zalithlauncher.v2.debug`; it does not replace a production
release with a different package/signature. Do not uninstall an existing launcher
without backing up its data first.

## Reproduce the build

Use JDK 21, the Android SDK selected by Gradle (37.2 for the app), NDK 25.2.9519653
for the existing launcher JNI build, Rust Android targets for ARM64, ARMv7, x86 and
x86_64, and cargo-ndk 4.1.2. Set ANDROID_NDK_HOME for cargo-ndk to an installed NDK.

```sh
./gradlew :ZalithLauncher:testDebugUnitTest \
  --tests '*ProtectionPolicyTest' --tests '*SafeDestinationTest'
./gradlew :ZalithLauncher:assembleDebug
```

The Build CI workflow uses this same validation path. Manual dispatch with
`publish=true` publishes a **prerelease** only after tests, APK assembly, ZIP integrity,
provider asset checks, and all-ABI PetLib checks succeed. The release includes a
SHA-256 checksum. No production signing password is embedded or changed.

## Physical-phone acceptance checklist (not yet verified)

- Cold start, Skip and Back dismiss the startup intro; disabling it survives restart.
- Navigate Home, Accounts, Versions, Download, Mods, both providers, Settings and Other
  settings. Check Back navigation and repeatedly click the buttons that previously
  crashed. If there is a crash, attach its complete report and the phone/Android version.
- Provider videos work offline, can be skipped, pause when backgrounded and stop when
  dismissed. Disabling provider intros prevents both videos; startup switch is independent.
- Low-storage downloads stop with a useful error and don't claim success; failed
  installation preserves staged files. Test only with disposable test data.
- Sensor fields match Android values or say unavailable. Do not intentionally overheat
  hardware. Policy threshold boundaries are covered by unit tests instead.
- Set 1, 60 and 900 FPS; launch a test instance and inspect its options.txt. Hardware,
  Minecraft's own version-specific semantics, VSync and mods may further constrain FPS.
- Pick/reset wallpaper and apply a valid hex colour. Settings survive restart.
