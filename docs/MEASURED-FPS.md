# Measured FPS — 2.10.8

## What the number means

Successful renderer buffer submissions divided by actual elapsed CLOCK_MONOTONIC
time, rounded to the nearest whole FPS. The capture coroutine requests roughly
one-second windows. A late poll uses its true longer denominator: 90 frames over
1.5 seconds is 60 FPS, not 90. No target, refresh-rate lookup, random number, game
tick count or animation speed is used as the measured FPS.

This measures successful submissions at the renderer/Android boundary, **not**
physical screen scanout, unique images seen by the user or GPU frame completion
latency. A 60 Hz screen cannot display 900 distinct full frames per second even
if software submits that many. The existing 1–900 target remains a requested
Minecraft options.txt limit and cannot guarantee performance or battery safety.

## Sources and exclusions

- Managed EGL (GL4ES/mobile GLES): count only EGL_TRUE swaps of the main native
  game-window surface. Ignore failed swaps, missing contexts and pbuffer swaps.
- Zink/OSMesa: count only successful ANativeWindow_unlockAndPost on the main
  game window, not failed locks/posts or a dummy framebuffer.
- SDL EGL proxy: count after EGL_TRUE, not before calling eglSwapBuffers.
  This is successful EGL-swap throughput on the SDL path. Driver-side buffering
  and physical display delivery cannot be inferred from this return code.
- Same-thread nested GLFW → SDL EGL hooks are deduplicated: only the outer
  presentation completion records the result. No per-frame JNI callbacks added.
- Direct Vulkan's legacy updateFps callback supplies no VkResult/swapchain;
  VirGL's external void swap callback supplies no success result. Those callbacks
  still notify graphics readiness, but do not increment the measured counter.
  The overlay honestly shows **FPS: —** when there is no verified source.

## Sampling and display

- Reads close measurement windows even when frames stop. The next full window
  with no successful submissions is zero, rather than retaining a high old FPS.
- Warm-up, no verified source and clock failures/regressions are unavailable
  (-1 internally), not a fabricated zero or the configured target.
- Capture/display reset on pause/resume, surface changes and renderer lifecycle
  changes; UI updates run on Main. No background gap is passed off as current FPS.
- The chart keeps the last 15 measured windows. Its min/max are recomputed from
  those exact visible samples immediately; old extrema do not linger ten samples.
- Unknown data clears the chart. Real zero samples are retained. Measurements
  are not clamped to the target's 900 maximum.

## Verification

Native deterministic tests cover 1/30/60/90/120/144/900/1234 FPS, failed swaps,
real delayed intervals, stalls, warm-up, missing sources, clock failure/regression,
capture resets and nested-hook deduplication. Local C11 -Wall/-Wextra/-Werror,
AddressSanitizer and UndefinedBehaviorSanitizer checks pass.

MeasuredFpsHistoryTest covers bounds, unknown versus zero, unclamped samples and
immediate removal of extrema outside the visible window. Hosted APK CI runs these
alongside existing options-file and preservation regressions and compiles all ABIs.

Physical-device rendering, pause/resume and comparison against an independent
trace/Minecraft F3 remain required. Synthetic counter tests are not a phone
benchmark or proof that every driver presents correctly.

## Published preview

- Version: 2.10.8-measured-fps-preview, code 200064; universal debug-signed, Android 8+.
- Source: `9fb0d6806826881b9aea0b9276211db9ca56291d`.
- Hosted build/regression checks: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47343489205 **SUCCESS**.
- APK: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-9fb0d680/BLauncher-fix-preview-universal-debug.apk
- Size: 458,860,226 bytes.
- SHA-256: `9d4c2af3a786d12fd1dea0a1268d78e82cd6515ad710749878eb18b303adae45`.
- All ABI compilation, packaged videos, signature and targeted DEX linkage passed.
- Not a production-signed update; keep a backup before changing installations.
- Live site + full APK/ZIP transfer verification: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47344806587 **SUCCESS**.
