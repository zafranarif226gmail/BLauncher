# BLauncher Beta download site

Static Vercel site for the Android beta download. No build step, dependencies, analytics, or secrets are required. The landing page uses YouTube's standard embed domain for the BLauncher walkthrough, requests autoplay without forcing mute, and provides a direct YouTube link if the iframe is unavailable. Browsers may still require visitors to press play to start with sound.

## Downloads

The page offers both release assets from `v2.8.2-beta3`:

- `BlauncherBeta.apk` — direct all-ABI Android installer.
- `BlauncherBeta.zip` — ZIP containing the same APK and its SHA-256 checksum.
- Matching `.sha256` files are linked on the page for verification.

These release assets are refreshed from verified Build CI run `46332655469` on commit `ff74babae422e6bc1d9181747c4469e20d15a74f`. CI passed all five architecture builds, the FPS-limit and PC-mod preflight regression tests, and the all-ABI Navigation3/Lifecycle DEX check. Native pacing had a host smoke test; actual in-game FPS and renderer compatibility still require testing on an Android device. The mod preflight is a static warning, not a compatibility guarantee.

To publish another build, use the successful `Build CI` run ID with the `publish_beta` input in `.github/workflows/push_ci.yml`. The publisher verifies and packages the all-architecture APK, then refreshes the APK, ZIP, and checksums on the Beta 3 prerelease.

## Current deployment

- Confirmed Vercel custom domain: <https://blauncher.com>. The alternate spelling `Blaunchers.com` is not attached.
- Vercel fallback: <https://blauncher-beta-download.vercel.app>. Vercel protection may require sign-in on this fallback; the custom domain is exempt once DNS points to Vercel.
- Vercel currently reports the apex DNS as misconfigured. Its recommended `@` A records are `216.198.79.1` and `64.29.17.1`. Replace the existing apex parking A records at the domain's DNS provider, then recheck Vercel.
- The project is not linked to automatic Git deployments; deploy the updated static files through Vercel after site edits, or connect GitHub to enable automatic redeploys.
