# Selected premium brand + cinematic trailer delivery

## User decision

After rejecting the Aurora trailer/logo, the user requested **premium & clean & cinematic Minecraft**, and selected **new logo for APK + website + trailer**, not just a replacement loading symbol. They compared two generated concepts and chose option 2: an ivory B with a stepped doorway/emerald accent on forest green. `brand/blauncher-logo-concept.png` records that selection; SVG/PNG are its vector-clean production adaptation. No additional logo concepts substituted after selection.

Canonical palette: forest `#001e15`, ivory `#fff8e4`, emerald `#12b87b`. No floating-cube monogram, neon stage or fake benchmarks.

## Logo and Android

- `scripts/export_premium_brand.py` exports one mark to website SVG, trailer PNG, Android legacy/round density-specific WebP, adaptive foreground/background and themed monochrome vector.
- Adaptive foreground scale **0.72**, tested opaque pixels within Android's guaranteed 66/108-diameter safe circle. Both foreground resource variants match the chosen source.
- Preview code **200078** (previously 200077), same version-name base 2.12.0-rust-stage1-zalith-2.9.2-preview, unchanged debug app ID/signing configuration. Existing app startup videos remain unchanged; this update changes launcher-icon/artwork resources, not stored user data.
- Build **48050429578**, source `dc4e979127b87cdfe20fb9999fe0ac4ebbb3e5f0`: **Build / apk SUCCESS**, including JVM/native/Rust/policy checks, APK signature, four ABIs, adaptive safety and decoded packaged-logo equality. Original release-creation job failed in two attempts; precise failure cause could not be recovered through sandbox log transport. It did not invalidate the successful build. No unnecessary APK rebuild.
- Manually created source-specific release, then workflow **48052381030 SUCCESS** downloaded the tested artifact only after asserting successful validation job and pinned source commit, and published it.
- APK: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-dc4e9791/BlauncherBeta_1.0.apk
- Asset **850202426**, **452,849,240 bytes**, SHA-256 **c7323fb87ae90ccedd745f81e2c5bba8e4c8f6a19964feb6161fc07450b79658**.
- Previous APK remains on `fix-preview-b077b1be`; worlds, mods and settings were not deleted. In-place update/gameplay/device behaviour not physically tested.

## Cinematic film

- New renderer `scripts/make_premium_trailer.py`, **540 seconds / 720p / 24 fps**. Generated original voxel-wilderness sunrise valley and blue-hour ridge, slow dolly, restrained type entrances/fades, alternating establishing/product/close-up/brand shots every 3.5 seconds.
- Clean selected logo in six-second full-screen unnumbered loader, masthead and brand reprises. First actual content remains step 1.
- Existing clear approved narrator/music AAC stream-copied, packet SHA-256 **14d26eec4fd8701727f215c081a269af3c4d1a72ac12e1a1373b078d27d906ef** verified unchanged. Existing acoustic captions and exact credits retained. No AI narration corner message restored. Final-minute QR is stationary while scenery moves.
- Generated concept environments and illustrated UI are **not actual Minecraft gameplay/device recordings**. This remains disclosed in footer/source/container metadata. The film does not fabricate FPS or claim human narration.
- Workflow **48050651206 SUCCESS**, source `f32a81565`; full decode, exact duration, AAC identity, compressed-frame QR at 485/510/537 seconds.
- Movie: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-9min-premium-cinematic.mp4
- **54,177,621 bytes**, SHA-256 **acf8a2a587537ef923642b1916592606c67a3e1fa77a33a64df3bc7601d33e2a**.
- Local separately encoded movie: 54,191,826 bytes / SHA-256 **7c47324bdab40418dc92ee211e5259bcb5288a8fc075ffbd20602c0d86192304**. Do not substitute for public release digest.
- Logo PNG: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-premium-logo.png
- Logo SVG: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-premium-logo.svg
- Logo pack: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-premium-logos.zip
- Previous movie editions retained.

## Website

https://blauncher-beta-download.vercel.app/

Only logo and validated APK metadata changed; Orbit site layout, exact red linked creator credits, motion/reduced-motion controls and removed trailer/watch/QR/before-install UI preserved. No hosting/wow features restored. `release.json` and `release.js` mirror exact new public APK URL, size, SHA and successful APK-validation job link.

Workflows **48052650523** and final package **48053144415 SUCCESS** inspected the full published APK (anonymous download, size/SHA/ZIP CRC, binary manifest, selected artwork pixels, unchanged intro videos and native ABIs), then published deterministic site ZIP. Website ZIP **0184d7214b3f451653d53b8800e1914ed2ad0b48b0998bb3e477377c120ae712**, **47,020 bytes**.

Vercel production **dpl_B4T6G69Z4xyDT53b3rRRHXL6KsCA**, **READY/PROMOTED**, deployed to existing project/team only. Bootstrap downloaded SHA-pinned published ZIP and emitted Build Output API v3 static files with original security/cache headers. No DNS, domain, project settings or secret changes requested/performed (deployment-specific build override only).

Local website browser suite: **66 checks PASS**, including responsive widths, routing, accessibility serious/critical checks, credit text/link/colour, reduced-motion and fail-closed metadata. Four new brand tests and five new premium film tests pass. Initial live verification **48052866949** passed full transport/source/APK checks but caught the build-link validator rejecting a precise `/job/ID` URL. Validator now accepts only the same repository's anchored numeric run/job paths; local 66 browser checks passed again with new APK metadata. Updated package deployed; final live verification **48053329001 SUCCESS**: all 11 runtime files match over public HTTPS, pinned ZIP CRC/SHA, complete APK transfer/CRC/SHA, preserved videos, four native ABIs, and the public-site browser suite pass. Final checksum-placement publication **48053425149 SUCCESS** leaves each APK checksum beside its own release and restores the old release checksum. Website ZIP content/hash unchanged by that workflow-only fix.
