# BLauncher Beta download site

Static Vercel site for the Android beta download. No build step, dependencies, analytics, or secrets are required. The landing page requests autoplay for the user-provided BLauncher walkthrough without forcing mute; if a browser blocks autoplay with sound, visitors can start it with the player controls. A direct YouTube link is also provided.

## Download and deployment

The page links directly to the public GitHub Release asset `BLauncher_Beta2.apk` (no Actions-artifact ZIP). A matching `.sha256` checksum is published alongside it. Beta 2 was published after Build CI run `46204539784` passed all five architecture jobs, the FPS Boost unit test, and the APK DEX verifier. The Download Mod flow still needs on-device retesting on the originally reported device. To publish a future beta from this branch, manually dispatch `Build CI` with `publish_beta` enabled and the run ID of a successful `Build CI` run; it calls the reusable `Publish Beta APK` workflow, which validates the source run and artifact, downloads and re-verifies the APK, then creates the prerelease and checksum asset.

## Current deployment

- Live: <https://blauncher-beta-download.vercel.app>
- Beta 2 is live as a static-file production deployment. The project is not linked to automatic Git deployments; redeploy the files through Vercel after future site edits, or connect GitHub to enable automatic redeploys.
- No custom domain was configured.
