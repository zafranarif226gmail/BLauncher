# Verification record — website update for BLauncher 2.11.0 Rust stage 1

## Pinned release

- Version: 2.11.0-rust-stage1-preview; Android 8+, universal debug-signed preview.
- Source commit: 1499656da834ee5ff9774fa2b06db3170293a5d4.
- Successful Android build: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47346731374.
- APK size: 459,627,103 bytes.
- APK SHA-256 (GitHub published asset digest): 9f8cabd67efdbe4db48da5b21dd2eb229f087a3095af9e8b14f38616fec5e6e8.
- Includes bundled intros, encrypted ZIP backups, automatic offline mode and no Google login.
- Backup is under Settings → Other directly below the creator credit.
- Native CurseForge search still requires an authorized API key; one is not bundled.
- The APK offers an explicit official-website browser fallback, not native API results.

- Measured FPS counts successful submissions over real capture intervals. It is not
  the configured target, physical screen scanout or a guaranteed speed increase.
- Failed swaps are excluded; full stalled windows are zero; unverifiable renderer
  data (including direct Vulkan and VirGL) displays FPS: —.
- Native sampling and Kotlin history tests passed in the hosted APK build.

- Rust migration stage 1: FPS options planning and measured history run in the
  real Rust core. UI, filesystem adapter, rendering hooks and other domains have
  not yet been rewritten in Rust. No FPS boost is claimed.
- Rust unit tests, Clippy and host JNI/legacy-backup/history regressions passed;
  the APK includes libblauncher_core.so for all four ABIs.

## Website checks

Local Chromium: **52 checks passed**, including four responsive widths (360, 390,
768 and 1440 px) and no serious/critical axe findings. Desktop and mobile
screenshots were generated for review.

The included browser suite checks release metadata, version-derived download filename,
APK request routing, source links, top/bottom exact creator text and red linked name,
feature text, nine FAQ disclosures,
clipboard, invalid metadata, reduced motion, four responsive widths and serious/critical
axe WCAG A/AA findings. The APK click is intercepted in browser tests; it is not proof
of real binary transfer. The separate hosted delivery workflow checks the complete
APK size/hash/ZIP CRC/video assets, public ZIP, and eight live runtime files.

See docs/WEBSITE-DELIVERY.md in the repository for deployment and live verification
results after this update is published. A READY deployment alone is not a browser test.
Physical-phone navigation, game performance and backup restore remain unverified.
