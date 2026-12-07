# Animated phone trailer — revision 2

## Requested revision

- More animation and an illuminated phone model that shows BLauncher appearing.
- Brisker narration pacing, but **no generated speech**: the creator will add their own recording later.
- Inspect how the actual APK works rather than inventing app functions or benchmark results.

## What changed

The new **75-second / 1280×720 / 24fps** cut uses **12 chapters** instead of eight. Its voice script is **232 words**, compared with 161 in revision 1: about **186 words per minute** over the whole film. Individual scenes allow brisk delivery and short pauses; the final website QR remains readable for ten seconds. This is a script/timing change, not an audio speed-up: **the export remains completely silent, with no audio track**.

New motion includes a screen power-on symbol, BLauncher branding reveal, portrait-to-landscape phone turn, floating glossy bezel and illuminated-screen halo, moving particles/orbit accents, title easing, chapter markers, illustrated touch ripples, colour-theme cycling and a configured-FPS-slider example. The source actually declares `sensorLandscape`, so the UI presentation settles in landscape instead of pretending the launcher is a portrait app.

The phone is a procedural illustration, not a physical model endorsement or actual Android recording. Every feature shot is labelled **ILLUSTRATED UI · NOT A DEVICE RECORDING**. It uses BLauncher artwork already present in the app source. The published-APK inspector verifies the same decoded artwork pixels in the binary (PNG build-time recompression may change file bytes). Home cards/action menu, version management, providers, Other settings, FPS controls, themes, offline behavior and Backup placement are based on the actual Kotlin source. No accounts are signed in, no game/mod/world is downloaded or modified, and no restore or actual launch is performed.

## App inspection

Source review covers:

- `AndroidManifest.xml`: landscape activities; normal Android launcher entry point.
- `ZLApplication.kt`: backup recovery guard, native/MMKV/settings initialization before normal launcher startup.
- `IntroVideo.kt` / `MainActivity.kt`: optional startup clip, skip/error/timeout handling; normal navigation afterwards.
- `LauncherScreen.kt` / `HomeCards.kt`: version cards, creator credit, account and launch action menu.
- `OtherSettingsScreen.kt`: device protection, exact creator-credit/Backup order, FPS controls and appearance settings.
- `BLauncherSettings.kt`: actual keys/defaults, including opt-in FPS limit.

`scripts/inspect_trailer_apk.py` independently downloads the **entire pinned released APK** on the hosted runner and validates its known byte count, SHA-256 and ZIP CRC. It parses the binary Android manifest (package, version, minimum SDK, landscape orientation), checks packaged artwork pixels, compares all three bundled intro video hashes to source and confirms both Rust libraries for all four Android ABIs. The generated `apk-trailer-inspection.json` records the result; it explicitly does not claim app/emulator execution. Synthetic UTF-8/UTF-16 binary-manifest parser fixtures and malformed-chunk rejection are covered by three offline tests.

## Honesty in the demonstration

The slider changes **configured target** values only. The measured FPS field stays **FPS: —**; no fake measured FPS, thermal reading, battery percentage or gameplay performance is animated. Protection is advisory and cannot cool a phone. Rust stage 1 is partial and not a proven speed boost. Minecraft's ownership/account requirements remain separate. This film is a short feature explanation, not an exhaustive app manual or device test.

## Delivery

- New video target: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-trailer-animated-75s.mp4
- Existing original cut remains available as `BLauncher-trailer-75s.mp4`; it is not deleted.
- Script/captions, QR, metadata and website ZIP are updated by the explicit media publication workflow.
- No Android app code or APK binary is changed by the trailer revision.

Local checks: **45 offline Python fixture tests passed** and **53 Chromium site assertions passed** after updating the trailer link/script. Representative phone boot, home and FPS artwork inspected. Encoded-video QR/audio/size evidence and full-APK/publication receipt are added after rendering and hosted publication complete.

## Successful hosted inspection/publication receipt

- Run: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47767867148 — **SUCCESS**, media job `146457132035`.
- Published revision-2 MP4: **4,511,386 bytes**, SHA-256 `bddd8fbd6c44e51c499ff3b761971529885997472804b2173a830b00e071a5e0`, GitHub asset `844309974`.
- Public APK inspection evidence: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/apk-trailer-inspection.json (asset `844310028`, 1,692 bytes).
- The successful job annotation confirms full APK size/SHA/CRC, compiled manifest, landscape activity, matching BLauncher artwork pixels, three intro payloads and all four native ABIs. The debug build's actual versionName includes its expected `-debug` suffix; the inspector explicitly checks it rather than assuming the base Gradle version string.
- Both local and hosted movie exports completed all 1,800 frames, carry a video-only H.264 stream, and decoded the website QR from the actual compressed end card. Small output-byte differences between local and hosted font/rendering environments are not used as a byte-reproducibility claim; the digest above is for the **published** file.
- The APK binary and its renamed URL remain unchanged. The first trailer cut is retained; script/captions and the site-source link now target revision 2.
- **Website deployment is not certified by this media run** (`verify_live=false`). The earlier direct Git deployment failed with `git_info_fail`; a subsequent static-file bootstrap deployment was rejected by the connector's files/data validation. Source/browser tests and the source ZIP passed, but no successful refreshed production deployment or live end-to-end check is claimed here.

The revised movie is ready for the creator's recording/edit. No synthetic speech was generated and no speed-up was applied to non-existent audio.
