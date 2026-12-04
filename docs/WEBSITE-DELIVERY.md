# Current update — 2.11.0 experimental Rust migration stage 1

https://blauncher-beta-download.vercel.app/

Existing Vercel production deployment: `dpl_CibSDh5KrDDksoMqXwqPFFtCoczm`.
Pinned APK: **2.11.0-rust-stage1-preview**, code 200065; universal debug-signed
Android 8+ test preview, not a production-signed update.

- Source: `1499656da834ee5ff9774fa2b06db3170293a5d4`.
- Rust/JNI/Android build: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47346731374 **SUCCESS**.
- Size: 459,627,103 bytes.
- SHA-256: `9f8cabd67efdbe4db48da5b21dd2eb229f087a3095af9e8b14f38616fec5e6e8`.

The website explicitly says this is **not a completed Rust rewrite or a proven
FPS boost**. Its ninth FAQ explains that Rust owns FPS-option planning/history
only; Android UI, filesystem transactions, C presentation hooks and other domains
remain to migrate. Minecraft Java still runs on the JVM. See RUST-MIGRATION.md.
Both exact red linked creator credits and all prior download warnings remain.
CurseForge authorization is still missing; no repaired-native-search claim.

## Website ZIP

https://www.dropbox.com/scl/fi/vwh2ib1t4g9owpigx4dpj/BLauncher-website-2.11.0.zip?rlkey=igh5gbpe00decgxk8ngav24q4&dl=1

- Size: 36,285 bytes; public, no password or expiry configured.
- SHA-256: `d5c983efd7b52865cb7a9f9244b723f33371da3dd8f36afc3e2a0c7a8ac98acb`.
- Dropbox content hash: `0e9dcffdb7b383711624aa09b71754ece223033dac8fd2375dc54cfc1dbd7228`.
- Static source/config/docs/tests/artwork/license only, no APK or dependencies.

Local Chromium: **52 checks passed** at 360/390/768/1440 px, including stage-1
honesty, nine FAQs, measured-FPS explanation, both creator links/red text, metadata,
download routing, clipboard, reduced motion and no serious/critical axe findings.
Live verification **passed**:
https://github.com/zafranarif226gmail/BLauncher/actions/runs/47348546092

The hosted browser suite passed. All eight live runtime files matched source;
the public ZIP passed SHA/CRC/runtime checks. The complete 459,627,103-byte APK
passed SHA/CRC/video hashes. All four Rust ELF architectures and all four JNI
entry-point names were verified inside that downloaded binary. These payload
checks do not establish phone execution or an FPS increase.
No physical-device or performance claim is made.

---

# Historical 2.10.8 delivery (superseded)

# Current update — 2.10.8 measured FPS

https://blauncher-beta-download.vercel.app/

Existing Vercel production deployment: `dpl_4ar4FLVhh4SpB1cA8KCyWeQY4tPX`.
Pinned APK: **2.10.8-measured-fps-preview**, version code 200064, Android 8+,
universal debug-signed preview (not a production-signed update).

- Source: `9fb0d6806826881b9aea0b9276211db9ca56291d`.
- APK build/regression tests: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47343489205 **SUCCESS**.
- APK size: 458,860,226 bytes.
- APK SHA-256: `9d4c2af3a786d12fd1dea0a1268d78e82cd6515ad710749878eb18b303adae45`.

The site distinguishes measured successful submissions per actual elapsed sample
from the requested limit, physical screen scanout and promised performance.
Unverifiable renderer values show FPS: —; a stalled full sampling window reads
zero. Native Vulkan/VirGL measurement limitations are explicit. See MEASURED-FPS.md.
Top and bottom exact linked creator credits, intro/offline/backup guidance,
no-Google-login explanation and CurseForge authorization warning are retained.

## Website ZIP

https://www.dropbox.com/scl/fi/zbxobhfogfvm7jzt6l0wg/BLauncher-website-2.10.8.zip?rlkey=cb35ii688gwurxrieysxfur0w&dl=1

- Size: 35,869 bytes; public, no password or expiry configured.
- SHA-256: `9c3128f068cb9b8abd11c034328a00660f8bb4f6787b0755b9dfbf17a1a0d945`.
- Dropbox content hash: `619b9bd7260cd1eb096182eb2f3402fbbb51405bb26f88671cb18f04c1589c68`.
- Static runtime source, artwork, configuration, license, docs and browser tests;
  no APK or node_modules. Previous archives are not overwritten.

Local Chromium: **50 checks passed**, including four responsive widths, both
exact creator credits/red links, measured-FPS explanation, metadata/download
routing, clipboard, FAQ, reduced motion and serious/critical axe checks.
Live verification **passed**:
https://github.com/zafranarif226gmail/BLauncher/actions/runs/47344806587

The hosted live browser suite passed; all eight runtime files matched byte-for-byte.
The public ZIP passed SHA/CRC/runtime matches, and the full 458,860,226-byte APK
passed SHA/CRC and all three bundled video hashes. Reports/screenshots are attached
to that run. Browser download
clicks are intercepted; only the separate full-transfer check establishes actual
APK/ZIP delivery. No physical-phone benchmark or validation is claimed.

---

# Historical 2.10.7 delivery (superseded)

# Current update — 2.10.7 and top/bottom credits

## Website and APK

https://blauncher-beta-download.vercel.app/

Existing Vercel project retained; deployment `dpl_3o7XA2eHGj6tvKZA4inSVJ2HRfaC`.
Both the top credit strip and footer now say exactly:
**Made by Arif the gamer and other developer**.
Both names are red, underlined and linked to
https://youtube.com/@arif90narif?si=nHzeFV8OpzM5A22G .

Download is pinned to **2.10.7-curseforge-browser-preview**, code 200063.
Source: `b8b5f3e876f79672fe1d0d2a25916492b23c8a59`.
Android build: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47340432145 **SUCCESS**.
APK size: 458,855,894 bytes.
APK SHA-256: `3236ccca9c59d3cc37bc8c83601e654201e7120a706e87171832c7e1fc5900c0`.

Native CurseForge API search is **not fixed**: the build has no authorized key.
The APK adds an explicit manual official-website browser fallback. The site states
this limitation rather than claiming repaired in-app search. See CURSEFORGE-ACCESS.md.

## Website ZIP

https://www.dropbox.com/scl/fi/5kvb9rvzfxthszt1y6gpu/BLauncher-website-2.10.7.zip?rlkey=d7nq8qshj72i2ypplowrpcacf&dl=1

- 35,418 bytes; public, no password or expiry configured.
- SHA-256: `b62747c3be02efb245740911f86fb539d5ceb8f0a805e788756edce1c0a5d02c`.
- Dropbox content hash: `7c6cfd21ee89b9c92da3cd1067b482e7045a33e554aba602ec7473cbc4809048`.
- Contains static source/artwork/configuration/license/docs/tests, no dependencies
  or APK binary. Previous archives were not overwritten.

## Verification

Local Chromium: **48 checks passed** across 360/390/768/1440 px, including exact
credit text, both YouTube link targets and red computed styles, no horizontal
overflow or serious/critical axe findings. Mobile/desktop screenshots inspected.
Live verification **passed**:
https://github.com/zafranarif226gmail/BLauncher/actions/runs/47341976891

The hosted workflow passed the live browser suite and confirmed anonymous matching
of all eight runtime files, ZIP SHA/CRC/runtime files, and the complete 458,855,894-byte
APK SHA/CRC and all three video hashes. Reports/screenshots are attached to that run.
APK click routing is intercepted in browser tests; the separate hosted delivery
workflow downloads/verifies the full real APK and public ZIP and compares all eight
live runtime files against this checkout. No physical-phone validation is claimed.

---

# Historical 2.10.6 delivery (superseded)

# BLauncher website delivery — current 2.10.6 update

## Website

https://blauncher-beta-download.vercel.app/

The existing Vercel project is retained. Update deployment:
`dpl_AXKZfFeSXXKYnBBwHBXnXhix4XRQ` (production, READY/PROMOTED).
The new archive is deliberately pinned; the previous 2.9.2 ZIP is not overwritten.
No domain or DNS changes were requested or made. Use the vercel.app hostname.

## Updated website ZIP

https://www.dropbox.com/scl/fi/v4m2fpzpn5td1tfhk0x92/BLauncher-website-2.10.6.zip?rlkey=8bzx5h4eh7edhlp3fijtwdk1x&dl=1

- 35,105 bytes; public, no password or expiry configured.
- SHA-256: `38cdd9e30518a0e51f7cced2bb3fbbd132763c478f3558b07c82bf51f93cecb4`.
- Dropbox content hash: `63e3caa0cf6642f21c6d90b120f4e8c89628dcde5d33a97a14f443d114ee0672`.
- Includes static runtime files, artwork, deployment configuration, license,
  documentation and browser tests; no node_modules or APK binaries.

## Current APK

- Version 2.10.6-no-google-preview, version code 200062, Android 8+.
- Source: `08c786f0cbd098bf4d8f11dea9eccb15a3c34131`.
- Build: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47329832356
- Direct asset: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-08c786f0/BLauncher-fix-preview-universal-debug.apk
- Size: 458,851,610 bytes.
- SHA-256: `6fff8f6a67cc596ecdb55f363f507b9efd48f04964eb09e6b0cda9705e4c62be`.
- Universal debug-signed test preview, not a production-signed update.

## What changed

- Pinned download, release date/size/hash/build metadata and filename now use 2.10.6.
- Explains Google login removal, optional startup video → launcher, automatic
  offline mode and its network/file requirements.
- Explains encrypted ZIP export/restore, own Dropbox sharing and Backup's location
  under Other below the creator credit; no claim of newly available cloud sign-in.
- Clarifies missing CurseForge authorization instead of advertising working search.
- Red creator link retained on the website; View source still goes to GitHub.

## Verification

Local Chromium: 42 browser checks passed across 360/390/768/1440 px, including
release-derived filename/version, backup/offline text, creator/source links,
eight FAQ disclosures, download routing, clipboard, reduced motion, metadata
failure handling, no horizontal overflow and no serious/critical axe findings.
Mobile/desktop full-page screenshots were inspected.

Hosted verification **passed**:
https://github.com/zafranarif226gmail/BLauncher/actions/runs/47338347567

The hosted job completed successfully, including the live browser suite. Its
annotations confirm all eight runtime byte matches, anonymous public ZIP
SHA/CRC/runtime matches, and complete 458,851,610-byte APK transfer with matching
SHA-256, ZIP CRC and all three video hashes. Reports/screenshots are attached as
the `verified-website-reports` workflow artifact. The delivery workflow checks anonymous HTTPS byte matches for eight runtime files, the public ZIP
SHA/CRC/runtime files, complete APK byte count/SHA/CRC and bundled intro hashes,
and repeats browser tests on the live site. Browser tests intercept the APK click;
only the separate transfer check proves actual APK transport.
Physical-device playback/navigation/restore and game performance are not proven.

---

# Historical 2.9.2 delivery (superseded; not the current download)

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
