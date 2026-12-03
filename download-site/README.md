# BLauncher download website

A standalone, responsive static website for the BLauncher Android launcher. It has
no runtime dependencies, analytics, external fonts, authentication, or build step.
`View source` opens https://github.com/zafranarif226gmail/BLauncher.

## Run locally

```sh
python3 -m http.server 8080 --bind 0.0.0.0 --directory .
```

Open http://localhost:8080. The site also opens directly from index.html because
its pinned release manifest is a local script, not a cross-origin API request.
Clipboard copy needs HTTPS or localhost; manual selection is the fallback.

## Publish

Upload the contents of this directory to any static host. On Vercel choose
Framework **Other**, no install command, no build command, output directory `.`.
The included `vercel.json` adds security and release-cache headers. On other
hosts configure equivalent headers if desired. Do not deploy node_modules/tests.

APK binaries are too large for this website ZIP and are intentionally not bundled.
The button links directly to an immutable binary on the project's release CDN;
it does not open a GitHub release page. Binary storage still uses GitHub. No
claim is made that the APK is stored on this static site's origin.

## Release metadata

`release.json` and `release.js` must describe the **same** successfully built APK.
Both are generated from a published release's asset and successful CI run, never
from a guessed filename, size or checksum. The app script disables download if
required metadata is absent/invalid or checksPassed is not true. This is input
validation, not cryptographic certification of the website's own claims.

After verifying a new build, replace both files with its exact URL, SHA-256,
size, version, commit, publication timestamp and build link. Retain an explicit
test-preview label until production signing and physical-device testing are done.

## Verification

```sh
npm ci
npm test
```

Tests run in Chromium through Playwright. They exercise navigation, APK anchor
routing (intercepted test payload, not a real APK transfer), View source, FAQ,
clipboard, reduced motion, invalid release metadata and four viewport widths:
360, 390, 768 and 1440 pixels. An axe check rejects serious/critical WCAG A/AA
findings. This isn't a complete manual accessibility audit.

A Chromium-compatible Linux environment with NSS/NSPR libraries is needed.
The GitHub-hosted Ubuntu runner includes them. For a different Linux setup,
install those OS libraries or use Playwright's documented browser dependencies.

`SITE_URL=https://your-site.example npm test` runs the same checks against a
hosted copy. `SCREENSHOT_DIR=/tmp/shots npm test` saves full-page desktop/mobile
screenshots. Live binary transport and its SHA-256 must be verified separately.

See VERIFICATION.md for the actual verification record for this archive.

## Licensing

Website code and original SVG artwork are distributed under the repository's
GPL-3.0 license (LICENSE included). Minecraft is a separate product. BLauncher
is not affiliated with Mojang, Microsoft, Modrinth or CurseForge.
