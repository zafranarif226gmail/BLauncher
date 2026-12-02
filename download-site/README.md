# BLauncher Android download site

A dependency-free static Vercel page for the BLauncher Android beta. `index.html` is self-contained: the current BLauncher launcher mark is embedded from `ZalithLauncher/src/main/res/mipmap-xxxhdpi/ic_launcher.webp`, so it stays visible when the page is deployed as a single file.

## Current release: BLauncher 2.9 Beta 1

- [Download the all-ABI APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/v2.9-beta1/BlauncherBeta.apk)
- [Download the APK ZIP](https://github.com/zafranarif226gmail/BLauncher/releases/download/v2.9-beta1/BlauncherBeta.zip) — contains the APK and its SHA-256 file.
- [APK SHA-256](https://github.com/zafranarif226gmail/BLauncher/releases/download/v2.9-beta1/BlauncherBeta.apk.sha256)
- [ZIP SHA-256](https://github.com/zafranarif226gmail/BLauncher/releases/download/v2.9-beta1/BlauncherBeta.zip.sha256)
- [Release notes](https://github.com/zafranarif226gmail/BLauncher/releases/tag/v2.9-beta1)

The currently published APKs were built from commit `5feaa06cb05252edbf3ddf6d70d2d962b0d7c529` in [Build CI run 46798314852](https://github.com/zafranarif226gmail/BLauncher/actions/runs/46798314852). All five ABI builds passed, along with the Android 5 API compatibility check, the selected FPS-limit, PC-mod preflight, and CurseForge-routing regression tests, and the Navigation3/Lifecycle DEX checks. The APK signatures, package metadata, lifecycle classes, and ZIP integrity were verified; SHA-256 files were generated before publishing in [Publish-Beta run 46799823575](https://github.com/zafranarif226gmail/BLauncher/actions/runs/46799823575), which refreshed the direct APK, ZIP, and checksum assets on the stable `v2.9-beta1` release. The Android 15 startup retest has not been performed, so this build is not yet confirmed to resolve the reported crash. This is a debug beta; real-device FPS, renderer, and in-game compatibility testing also remains pending.

The current PR branch adds an offline backup export that saves a ZIP through Android's file picker without requiring Dropbox or internet. It is in commit `9482f1e3` and passed [Build CI run 46804539742](https://github.com/zafranarif226gmail/BLauncher/actions/runs/46804539742), including all five ABI builds and the offline archive integrity tests. This candidate has not been published to the stable release, so the download buttons above still serve the earlier APK.

## Refreshing the page

Update the release links and version text in `index.html` only after a verified all-ABI APK is published. The current site offers a direct APK and a ZIP/checksum bundle, plus the source build and release-note links.

`BlauncherWebsite.zip` at the repository root is the source archive for this page. Recreate it with `index.html` and this README at the archive root after editing either file.

## Vercel

The static download project is `blauncher-beta-download`; it serves `index.html` from the deployment root with no install step. After deployment, verify the production page and the `blauncher.com` alias in Vercel. The download buttons point to GitHub release assets, not expiring Actions artifacts.
