# Verification record — website update for BLauncher 2.10.6

## Pinned release

- Version: 2.10.6-no-google-preview; Android 8+, universal debug-signed preview.
- Source commit: 08c786f0cbd098bf4d8f11dea9eccb15a3c34131.
- Successful Android build: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47329832356.
- APK size: 458,851,610 bytes.
- APK SHA-256 (GitHub published asset digest): 6fff8f6a67cc596ecdb55f363f507b9efd48f04964eb09e6b0cda9705e4c62be.
- Includes bundled intros, encrypted ZIP backups, automatic offline mode and no Google login.
- Backup is under Settings → Other directly below the creator credit.
- CurseForge still requires an authorized API key; one is not bundled.

## Website checks

Local Chromium: **42 checks passed**, including four responsive widths (360, 390,
768 and 1440 px) and no serious/critical axe findings. Desktop and mobile
screenshots were generated for review.

The included browser suite checks release metadata, version-derived download filename,
APK request routing, source/creator links, feature text, eight FAQ disclosures,
clipboard, invalid metadata, reduced motion, four responsive widths and serious/critical
axe WCAG A/AA findings. The APK click is intercepted in browser tests; it is not proof
of real binary transfer. The separate hosted delivery workflow checks the complete
APK size/hash/ZIP CRC/video assets, public ZIP, and eight live runtime files.

See docs/WEBSITE-DELIVERY.md in the repository for deployment and live verification
results after this update is published. A READY deployment alone is not a browser test.
Physical-phone navigation, game performance and backup restore remain unverified.
