# BLauncher Beta download site

Static Vercel site for the Android beta download. No build step, dependencies, analytics, or secrets are required. The landing page uses YouTube's standard embed domain for the user-provided BLauncher walkthrough, requests autoplay without forcing mute, and provides a direct YouTube link if the iframe is unavailable. Browsers may still require visitors to press play to start with sound.

## Download and deployment

The page links directly to the public GitHub Release asset `BlauncherBeta.apk` (no Actions-artifact ZIP), with a matching `.sha256` checksum. The renamed all-architecture APK was built in Build CI run `46217804862` and added to the existing Beta 3 prerelease; the legacy `BLauncher_Beta3.apk` asset remains available for older links. The five-architecture build, FPS Boost unit test, and APK DEX verifier passed. The Download Mod flow still needs on-device retesting on the originally reported device. To publish a future beta, update the release tag/title in `publish-beta.yml`, then manually dispatch `Build CI` with `publish_beta` enabled and a successful build run ID.

## Current deployment

- Current Vercel custom-domain attachment: <https://blauncher.com>. The original request also mentioned `Blaunchers.com`; confirm the intended spelling before treating the singular domain as final.
- Vercel fallback: <https://blauncher-beta-download.vercel.app>. Vercel protection currently requires sign-in for this fallback; custom domains are exempt once DNS points to Vercel.
- Vercel reports the apex DNS as misconfigured. Its current recommended `@` A records are `216.198.79.1` and `64.29.17.1`. Replace the existing apex parking A records at the domain's DNS provider, then recheck Vercel.
- The project is not linked to automatic Git deployments; redeploy the files through Vercel after future site edits, or connect GitHub to enable automatic redeploys.
