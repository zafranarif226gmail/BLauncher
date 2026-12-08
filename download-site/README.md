# BLauncher download website

Dependency-free, responsive static site. Production URL: https://blauncher-beta-download.vercel.app/

The download points to the exact tested **2.12.0-rust-stage1-zalith-2.9.2-preview** universal debug APK, internally code **200078**, published as **BlauncherBeta_1.0.apk**. This is the rebuilt selected premium-icon preview, with unchanged app ID/signing configuration and a higher version code. The earlier code-200077 binary remains on its original release. `release.json` is mirrored in `release.js`; the UI fails closed on malformed metadata and lets visitors copy the exact binary SHA-256.

## Refresh

The cream/forest/lime editorial redesign retains both exact red linked creator credits, removes the obsolete Google-login FAQ and related marketing text, explains target versus measured FPS without promises, and keeps practical installation/backup/signing information. It adds a 75-second captioned trailer link, a narration script for the creator to record and a directly scannable/downloadable website QR.

The trailer now includes a glossy phone model, animated screen power-on, a BLauncher reveal, landscape UI illustrations, touch ripples, colour changes and a target-slider example across twelve brisk chapters. It is original procedural motion graphics, not device/gameplay footage or a fabricated benchmark. The narration script is about 232 words in 75 seconds, versus 161 words in the first edition, for a faster future voiceover. It is intentionally silent pending the creator's own voice recording. It summarizes key features; it is not an exhaustive manual. No external music, footage, generated speech or voice imitation is used. The MP4, SRT and script are published alongside the APK on GitHub Releases. The QR uses the known working vercel.app URL, not the unverified custom domain.

## Local verification

```bash
cd download-site
npm ci
npm test
```

Tests cover four viewport widths, exact credit links/text/colour, pinned APK filename/version/hash/route, absence of obsolete FAQ copy, trailer and QR wiring, all eight FAQ disclosures, clipboard, reduced motion, serious/critical axe WCAG findings, and fail-closed invalid metadata. System Chromium libraries are needed. `SITE_URL=https://blauncher-beta-download.vercel.app npm test` checks the deployed site.

From the repository root, `scripts/make_trailer.py` reproducibly creates the QR, script and 75-second H.264 export with a QR decoding check from the actual compressed final frame. Dependencies/limitations are documented in the script. `scripts/package_website.py` creates a deterministic website ZIP. Generated MP4/ZIP output in `promotional-media/` is ignored by Git and published by the explicitly dispatched website workflow. The source graphics/code and small QR assets remain tracked.

## Deploy

Deploy this directory to the existing Vercel `blauncher-beta-download` project. No API, environment secret or download proxy is required. The APK and trailer come directly from pinned GitHub release assets. Keep `vercel.json` headers and the explicit runtime-file allowlist. Do not include dependencies, caches, Android inputs, user data or credentials in a website deployment.

BLauncher is an unofficial modified version of Zalith Launcher. The source and site are GPL-3.0; original credits and licensing are retained. Minecraft is a separate product with its own ownership/account requirements.

## Orbit motion redesign

Dark violet / mint glass-like surfaces across every section, animated gradient headlines,
floating world console, orbital background rings, hover lift, button sheen, FAQ entry,
section entrances and a scroll progress line. First visit per tab has a short animated
brand intro (under two seconds); it is a cosmetic website transition, not APK/game loading.
It never captures pointer input or locks scrolling, auto-hides in CSS independently of JS,
and is absent without JS or with reduced motion. A persistent Pause animations button
and OS reduced-motion support disable continuous motion. The loader is skipped on deep
links and repeat tab visits. Content is never dependent on animation completing.

62 browser assertions cover responsive layouts, both exact creator credits, the pinned
BlauncherBeta_1.0.apk route, metadata failure, loader dismissal, pause/resume,
no-JavaScript fallback, accessibility and reduced motion. No new third-party runtime,
tracking, network font, or app/APK change was added.
