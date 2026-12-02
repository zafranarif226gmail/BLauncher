# BLauncher Android download site

A dependency-free static Vercel page for the BLauncher Android beta. `index.html` is self-contained and can be served from the deployment root. The existing Vercel project is configured with `download-site` as its root directory.

## Current release: BLauncher 2.9 Beta 1 (updated APK)

- [Download the all-ABI APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/v2.9-beta1/BlauncherBeta.apk)
- [Download the arm64 APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/v2.9-beta1/BlauncherBeta-arm64.apk) — for 64-bit ARM devices such as CPH2483.
- [Download the all-ABI APK ZIP](https://github.com/zafranarif226gmail/BLauncher/releases/download/v2.9-beta1/BlauncherBeta.zip) — contains the APK and its SHA-256 file.
- [All-ABI APK SHA-256](https://github.com/zafranarif226gmail/BLauncher/releases/download/v2.9-beta1/BlauncherBeta.apk.sha256)
- [Arm64 APK SHA-256](https://github.com/zafranarif226gmail/BLauncher/releases/download/v2.9-beta1/BlauncherBeta-arm64.apk.sha256)
- [ZIP SHA-256](https://github.com/zafranarif226gmail/BLauncher/releases/download/v2.9-beta1/BlauncherBeta.zip.sha256)
- [Release notes](https://github.com/zafranarif226gmail/BLauncher/releases/tag/v2.9-beta1)

The assets were refreshed from commit `875a31ff73119615fe682eb6d674656702dcc6c4` using [Build CI run 46814493179](https://github.com/zafranarif226gmail/BLauncher/actions/runs/46814493179) and [Publish-Beta run 46887904622](https://github.com/zafranarif226gmail/BLauncher/actions/runs/46887904622). All five ABI builds, the Android 5.0+ compatibility check, launcher/offline-backup regression tests, and the Compose/Navigation3 DEX ABI check passed. The APKs were verified and checksums published.

This update aligns Compose Runtime with Navigation3's `rememberSaveable(stateSaver = …)` ABI implicated in the Android 15 startup report. **Real-device retesting on CPH2483 / Android 15 is still pending**, so the fix is not claimed as confirmed on that phone. This remains a debug beta; renderer, FPS, and in-game compatibility also require device testing.

Offline ZIP backup is included under Settings → Cloud backup. It works without a Dropbox connection or internet access.

## Refreshing the page

The APK links target stable GitHub release assets, not expiring Actions artifacts. Update the release links and version text in `index.html` only after a verified APK is published. Recreate the root `BlauncherWebsite.zip` with `index.html` and this README at the archive root after editing either file.

## Vercel

The static download project is `blauncher-beta-download`; its production URL is https://blauncher-beta-download.vercel.app. The Vercel project also lists `blauncher.com`, but that domain currently resolves to a for-sale page rather than this site, so use the Vercel URL unless its DNS/routing is fixed. The download buttons point to GitHub release assets.
