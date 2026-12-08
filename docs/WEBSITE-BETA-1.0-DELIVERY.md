# Live website: BlauncherBeta_1.0.apk and obsolete FAQ removal

## Completed

- Production URL: https://blauncher-beta-download.vercel.app/
- Download filename: **BlauncherBeta_1.0.apk**.
- Direct APK URL: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BlauncherBeta_1.0.apk
- Existing GitHub release asset `843978459` renamed, not rebuilt. Still **455,274,116 bytes**, SHA-256 **15ef6bd72512e8c7b35949603bb39edbc1c095849362965aa187eea706e5f698**. Internal base version **2.12.0-rust-stage1-zalith-2.9.2-preview**, debug suffix, code **200077** unchanged.
- Removed the obsolete Google-login FAQ and related old marketing text from the actual production website. Both exact red linked creator credits preserved. Other practical installation/backup/performance disclosures remain.
- Site metadata, download attribute, displayed filename and fail-closed validation all use the new case-sensitive APK filename. The previous filename URL is superseded.
- Site now links the existing narrated, music-backed, English-subtitled trailer, rather than describing that edition as silent.

## Deployment and evidence

Site-source package SHA-256: `eb9f5b908aa8b7c0b89109250c55134324533b8bb23f15950d9198b84eb2a3c4`.

Website ZIP/checksum publication run: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47987802312 — **SUCCESS**.

Vercel production deployment **dpl_5KzoE4W3WYvAT9CT42X8WWD2DZE5**, **READY / PROMOTED**, alias assigned to `blauncher-beta-download.vercel.app`. Git-source deployment previously failed; this deployment uses tiny Python bootstrap files to fetch the exact SHA-pinned public website ZIP, verify its hash and ZIP CRC, and extract only the explicit runtime-file allowlist. Vercel Build Output API v3 preserves the security/cache headers from the source `vercel.json`. No project recreation, DNS change, credentials, account requirement, APK proxy or Android rebuild was introduced.

Live verification run: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47987932188 — **SUCCESS**, verify job `147212836017`.

The hosted runner verified:

- All **11 production runtime files** match this source byte-for-byte via anonymous HTTPS.
- `nosniff`, frame-denial and self-origin content-security headers are present.
- Website ZIP downloaded anonymously and passed pinned SHA-256/CRC/member comparisons.
- Actual subtitled 75-second trailer downloaded; website QR decoded from its compressed final card.
- Entire renamed **455,274,116-byte APK** downloaded anonymously and passed SHA-256, ZIP CRC, bundled intro hashes and four-ABI Rust ELF/JNI payload checks.
- Production Chromium browser suite passed: **53 assertions** including filename/route/version/hash, absent Google-login copy, both exact creator credits, FAQ interactions, clipboard, metadata failure, reduced motion, four responsive widths and no serious/critical axe WCAG findings.

These are deployment/transport/browser checks, not physical Android gameplay/restore/performance certification. Unrelated untracked workspace configuration and caches were left untouched.
