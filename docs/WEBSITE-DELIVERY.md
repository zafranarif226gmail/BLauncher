# BLauncher website and intro-video delivery

## Public website

https://blauncher-beta-download.vercel.app/

Deployed to the existing `blauncher-beta-download` project on Vercel.
Deployment: dpl_65geWQvo6BYo19A5zUTg7pnsJxRx (production, READY).
The site's View source links go to https://github.com/zafranarif226gmail/BLauncher.

The pre-existing `blauncher.com` project alias is NOT a verified working hostname
for this delivery: an anonymous fetch showed a domain-parking page. No DNS or
domain-purchase changes were made. Use the verified vercel.app address above.

The GitHub-source deployment path was rate-limited and direct-files deployment
was rejected by the connector. The successful production deployment uses an
archive-fetch build command to deploy the tested ZIP from Dropbox. For future
changes, prefer deploying the `download-site` directory directly, or updating
that archive deliberately. Existing project aliases and unrelated projects were
not removed or modified.

## Website ZIP

Direct public link (no password or expiry configured):
https://www.dropbox.com/scl/fi/28swq40l90m83l5iiq8he/BLauncher-website-2.9.2.zip?rlkey=1he7l8u6oxcuji8jh8vqorprr&dl=1

- 34,394 bytes.
- SHA-256: e33ec208e03301ff3c3a7a086eb627592733e1f6964e7f49bd7c7baf42fc0868.
- Dropbox content hash: e7c3e865d36fd123ed87a43015044927a865a77bacfe974b025824c4024093e1.
- Contains website runtime files, source artwork, pinned release metadata,
  deployment configuration, license, documentation and reproducible browser tests.
- Does not bundle the APK or the video source files; downloads use the pinned
  public APK asset directly. No GitHub HTML release page is opened by the button.

## APK

Version 2.9.2-intro-preview, version code 200052, Android 8+.
Source commit bd065abea94e89065cfc2ffeb92302a231c8d902.
Build: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47222370136

- 458,692,470 bytes, universal debug-signed test preview.
- SHA-256: 1e3ac2a079336ece63df613d1a4192b3925a8114e1ac0b84754083f7a27703ba.
- Includes the 25.4-second BLauncher startup video supplied in
  zafranarif226gmail/blauncher-video, commit 138cd5b1250d806c8d9cb4e7f6a89cdba233b302.
- BLauncher intro asset SHA-256:
  b877336a9b8330b13c7535d962d7daefa46026c3d8b95bff7e28ea091ed5fae1.
- Startup switch now controls the actual clip, not the earlier loading animation.

## Successful live verification

https://github.com/zafranarif226gmail/BLauncher/actions/runs/47224552945

The anonymous hosted check completed successfully:

1. All eight production website runtime files matched this checkout byte-for-byte.
2. Downloaded the public Dropbox ZIP with no credentials; verified SHA-256, ZIP CRC
   and each runtime file against the source.
3. Downloaded the complete real APK, not a Range probe or mock. Verified its exact
   byte count, SHA-256 and ZIP CRC; all three video hashes matched the source assets.
4. Ran 34 Chromium checks against the live production address: navigation, source
   links, APK request routing, FAQ, clipboard, reduced-motion handling, metadata
   failure handling, four responsive widths, and serious/critical axe WCAG A/AA checks.

The browser interaction test intercepts its APK click; the separate full-transfer
check above establishes real binary delivery. No physical Android phone was
available. There is no claim that these checks prove every button, codec or game
works on the user's particular phone, nor that hardware safety or 900 FPS is guaranteed.
