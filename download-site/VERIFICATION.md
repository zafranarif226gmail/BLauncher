# Verification record — website update for BLauncher 2.10.8

## Pinned release

- Version: 2.10.8-measured-fps-preview; Android 8+, universal debug-signed preview.
- Source commit: 9fb0d6806826881b9aea0b9276211db9ca56291d.
- Successful Android build: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47343489205.
- APK size: 458,860,226 bytes.
- APK SHA-256 (GitHub published asset digest): 9d4c2af3a786d12fd1dea0a1268d78e82cd6515ad710749878eb18b303adae45.
- Includes bundled intros, encrypted ZIP backups, automatic offline mode and no Google login.
- Backup is under Settings → Other directly below the creator credit.
- Native CurseForge search still requires an authorized API key; one is not bundled.
- The APK offers an explicit official-website browser fallback, not native API results.

- Measured FPS counts successful submissions over real capture intervals. It is not
  the configured target, physical screen scanout or a guaranteed speed increase.
- Failed swaps are excluded; full stalled windows are zero; unverifiable renderer
  data (including direct Vulkan and VirGL) displays FPS: —.
- Native sampling and Kotlin history tests passed in the hosted APK build.

## Website checks

Local Chromium: **50 checks passed**, including four responsive widths (360, 390,
768 and 1440 px) and no serious/critical axe findings. Desktop and mobile
screenshots were generated for review.

The included browser suite checks release metadata, version-derived download filename,
APK request routing, source links, top/bottom exact creator text and red linked name,
feature text, eight FAQ disclosures,
clipboard, invalid metadata, reduced motion, four responsive widths and serious/critical
axe WCAG A/AA findings. The APK click is intercepted in browser tests; it is not proof
of real binary transfer. The separate hosted delivery workflow checks the complete
APK size/hash/ZIP CRC/video assets, public ZIP, and eight live runtime files.

See docs/WEBSITE-DELIVERY.md in the repository for deployment and live verification
results after this update is published. A READY deployment alone is not a browser test.
Physical-phone navigation, game performance and backup restore remain unverified.
