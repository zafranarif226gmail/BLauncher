# BLauncher 2.9.4 settings preview

## Published and checked

- Version: 2.9.4-settings-preview (200054), universal debug-signed APK.
- Source: 316b085376636757c3f75b0170db8bde56c3e694.
- CI: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47276623107 — successful build and publication.
- APK: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-316b0853/BLauncher-fix-preview-universal-debug.apk
- Size: 458,732,918 bytes.
- GitHub release asset SHA-256: 9c63f44beb635e5e96ef0e2258945853b2b13013b7144847a8d7d00aa323d67e.

## Colour selection and requested credit

Other settings now offers eight named, visible colour choices, an RGB mixer and
colour preview. Clicking a preset applies it immediately; releasing an RGB slider
or pressing Apply colour saves the custom seed and selects the CUSTOM theme.
The seed is persisted with the existing settings system and consumed by the
existing light/dark palette generator. No hexadecimal code or colour index needs
to be remembered or typed.

The long static protection disclaimer on this screen has been replaced with:

Made by **Arif the gamer** and other developer

Only **Arif the gamer** is the red, bold clickable link, targeting exactly:
https://youtube.com/@arif90narif?si=nHzeFV8OpzM5A22G

Actual high-temperature/low-battery alerts remain functional, as do the storage
reserve and workload guards. Removing a static paragraph does not turn them off
or change their limitations. Existing GPL and upstream notices are retained.

## Actual FPS controls and measurement

- FPS override changes the actual selected game instance's options.txt, not just
  a displayed number. Writes are atomic and the maxFps value is read back.
- Optional VSync disabling writes enableVsync:false while the override is enabled.
- Original maxFps/enableVsync values (including absent keys) are backed up once per
  instance. Turning the override off restores them at the next game launch.
- The previous preview did not back up old values, so settings overwritten by
  that older preview cannot be retrospectively recovered.
- A new Other settings switch controls the existing in-game measured-FPS overlay
  and enables its floating menu when needed. The overlay reads the native game
  frame counter, never the requested target value.
- Native measurement now uses CLOCK_MONOTONIC elapsed nanoseconds, not calendar
  second boundaries. Access is mutex-protected and samples expire after two
  seconds without frame events. OpenGL events are counted after the swap call;
  Vulkan retains its existing frame-event hook.
- Native tests cover 1, 30, 60, 120 and 900 FPS, late frames, stale samples and resets.
- JVM tests cover actual options-file changes, untouched unrelated options,
  per-instance backups, clamping and restoration including absent original keys.

A requested limit is not a guaranteed rendered rate. Minecraft versions and mods
can clamp or reinterpret maxFps, while VSync, hardware and workload can impose a
lower rate. Frame events are renderer throughput, not a promise that the physical
screen refreshes at that rate. No 900-FPS performance claim is made.

## CurseForge authorization

The hosted check again confirmed **no publisher API key**. That cannot be repaired
by hiding the error or inventing credentials. Other settings now accepts an
**authorized CurseForge API key**, checks an actual official search request and
saves it only after a valid successful response. It works without rebuilding.
After saving, return to CurseForge search and tap Check access again.

Candidate keys are sent only to HTTPS api.curseforge.com using a dedicated client
that does not follow redirects. Invalid, rejected, rate-limited and unavailable
responses do not overwrite a saved key. The input uses password presentation and
is not saved in Compose's saved state. Saved keys use Android Keystore AES-GCM
authenticated encryption in noBackupFilesDir with AtomicFile writes. There is no
plaintext fallback. Remove saved key deletes the local credential and returns to
the publisher key, if any. Normal API requests re-read the credential provider;
keys are stripped from CDN, mirror, HTTP and cross-host requests.

JVM tests cover authenticated encryption, randomized ciphertext, tamper detection,
wrong-key rejection and malformed payloads. These are not an on-device Android
Keystore integration test. No valid project key was available to establish a
successful live authorized search. A legitimate key is still required.

## Remaining verification limits

Hosted assembly, native FPS tests, JVM regressions, packaged three-video/four-ABI
checks, APK signature and targeted DEX linkage checks passed. No physical Android
phone was available to test theme gestures, hyperlink opening, Keystore storage,
renderer timing or a full game session. The existing website and website ZIP
remain pinned to 2.9.2; use the direct 2.9.4 APK link above for these changes.
