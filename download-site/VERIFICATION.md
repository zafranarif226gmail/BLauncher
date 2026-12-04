# Verification record — website update for BLauncher 2.10.7

## Pinned release

- Version: 2.10.7-curseforge-browser-preview; Android 8+, universal debug-signed preview.
- Source commit: b8b5f3e876f79672fe1d0d2a25916492b23c8a59.
- Successful Android build: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47340432145.
- APK size: 458,855,894 bytes.
- APK SHA-256 (GitHub published asset digest): 3236ccca9c59d3cc37bc8c83601e654201e7120a706e87171832c7e1fc5900c0.
- Includes bundled intros, encrypted ZIP backups, automatic offline mode and no Google login.
- Backup is under Settings → Other directly below the creator credit.
- Native CurseForge search still requires an authorized API key; one is not bundled.
- The APK offers an explicit official-website browser fallback, not native API results.

## Website checks

Local Chromium: **48 checks passed**, including four responsive widths (360, 390,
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
