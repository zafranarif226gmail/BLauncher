# BLauncher Beta download site

Static Vercel site for the Android beta download. No build step, dependencies, analytics, or secrets are required. The landing page uses YouTube's standard embed domain for the user-provided BLauncher walkthrough, requests autoplay without forcing mute, and provides a direct YouTube link if the iframe is unavailable. Browsers may still require visitors to press play to start with sound.

## Download and deployment

The page links directly to the public GitHub Release asset `BlauncherBeta.apk` (no Actions-artifact ZIP). A matching `.sha256` checksum is published alongside it. Beta 3 was published after Build CI run `46211413533` passed all five architecture jobs, the FPS Boost unit test, and the APK DEX verifier. The Download Mod flow still needs on-device retesting on the originally reported device. To publish a future beta from this branch, manually dispatch `Build CI` with `publish_beta` enabled and the run ID of a successful `Build CI` run; it calls the reusable `Publish Beta APK` workflow, which validates the source run and artifact, downloads and re-verifies the APK, then creates the prerelease and checksum asset.

## Current deployment

- Requested custom domain: <https://blauncher.com> (attached to the Vercel project; DNS still needs to point to Vercel).
- Current Vercel fallback: <https://blauncher-beta-download.vercel.app>.
- Vercel reports the apex DNS as misconfigured. At the domain's DNS provider, replace the parking A records with Vercel's recommended `@` A records: `216.198.79.1` and `64.29.17.1`.
- The project is not linked to automatic Git deployments; redeploy the files through Vercel after future site edits, or connect GitHub to enable automatic redeploys.
