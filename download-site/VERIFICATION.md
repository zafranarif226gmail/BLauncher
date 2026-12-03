# Verification record

## Release pinned by this website

- Version: 2.9.2-intro-preview (debug-signed test preview, Android 8+).
- Source commit: bd065abea94e89065cfc2ffeb92302a231c8d902.
- Successful build: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47222370136
- APK size: 458,692,470 bytes.
- APK SHA-256: 1e3ac2a079336ece63df613d1a4192b3925a8114e1ac0b84754083f7a27703ba.
- Packaged intro clips: blauncher.mp4, curseforge.mp4, modrinth.mp4.
- Hosted build passed policy/path tests, packaging/video/all-ABI checks, signature
  verification and targeted navigation linkage verification.

## Website verification

- 34 automated Chromium browser checks passed against the included files.
- Viewports: 360, 390, 768 and 1440 px, with no horizontal overflow.
- Features/install/FAQ navigation, all FAQ disclosures, checksum clipboard copy,
  release/version/size/checksum rendering and View source targets tested.
- Download anchor points to the exact pinned release asset, not a GitHub HTML page.
  The browser test intercepts that request with a test attachment, so it does NOT
  establish successful transfer of the real 458 MB binary.
- Invalid release metadata disables download and copying rather than inventing data.
- Reduced-motion preference disables the decorative float animation.
- Axe found no serious/critical WCAG A/AA violations at the four tested widths.
  No claim of full manual accessibility certification is made.
- Desktop and mobile full-page screenshots were generated and inspected.
- The HTML, CSS, JS and SVGs work without external fonts, image CDNs or API calls.

## What remains a physical-device check

The APK was not exercised on the affected user's physical phone. Every-button
navigation, video decoding/audio, background/resume and actual game performance
still require physical-device testing. A successful build or linkage check does
not prove those behaviours, and this website does not claim otherwise.

The live deployment/download transport check is recorded separately after
publication. A Vercel READY result alone is not an anonymous browser-access test.
