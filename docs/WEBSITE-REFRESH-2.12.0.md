# BLauncher website / renamed APK / trailer delivery

## Requested changes

1. Renamed existing validated GitHub release asset `843978459` to **Blauncher_latest.1.0.apk**. Same **455,274,116 bytes**, same SHA-256 **15ef6bd72512e8c7b35949603bb39edbc1c095849362965aa187eea706e5f698**; no APK rebuild, internal app-version change, signing change or version-code downgrade. Internal version remains **2.12.0-rust-stage1-zalith-2.9.2-preview / 200077**. The old filename URL is superseded by the new URL.
2. Refreshed the website with a responsive cream/forest/lime layout, new hero and grouped feature sections, a plain FPS explanation and simpler direct download. Both exact red linked creator credits remain. Removed the obsolete Google-login FAQ and related marketing copy; did not reintroduce any login, wow or hosting feature in the app.
3. Pinned site metadata and the download attribute to the actual renamed APK. Updated its checksum file for the new filename; publishing is performed on the hosted runner because direct upload to GitHub's separate uploads host is blocked in this sandbox.
4. Prepared a **75-second / 1280×720 / 24 fps H.264** captioned motion-graphics trailer, original procedural artwork, eight feature segments, narration script and SRT. The user specified their own voice; **the MP4 intentionally has no audio track pending their recording**. Duration wording was ambiguous, so 75 seconds is the initial short-trailer interpretation, not an assertion that the user approved a 90-minute video. No generated voice, copied footage/music, gameplay simulation or fabricated FPS result is used.
5. Created downloadable PNG/SVG QR codes linking to **https://blauncher-beta-download.vercel.app/**. The QR is held for the final 12 seconds of the trailer and independently decoded from the actual encoded video. No use of the unverified custom domain.

## Published destinations

- Website: https://blauncher-beta-download.vercel.app/
- Existing release: https://github.com/zafranarif226gmail/BLauncher/releases/tag/fix-preview-b077b1be
- Renamed APK: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/Blauncher_latest.1.0.apk
- Trailer: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-trailer-75s.mp4
- Script: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-trailer-script.txt
- QR: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-website-QR.png
- Website source ZIP: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-website-2.12.0.zip

Destinations above are the delivery targets; actual deployment/publication/anonymous-verification receipt is appended after the operations complete.

## Verification and reproducibility

- **53 local Chromium assertions passed**, at 360/390/768/1440 widths: pinning and filename, both exact credit links/text/colour, eight FAQ interactions, obsolete-copy absence, trailer/QR wiring, clipboard, reduced motion, no horizontal overflow and no serious/critical axe WCAG findings. Mobile/desktop screenshots inspected.
- The local trailer export encoded **1800 frames**, and the final compressed frame decoded to the exact website URL. Source QR PNG also decoded successfully. First/FPS/final artwork inspected.
- `scripts/make_trailer.py` creates the original art, trailer, script, captions, QR and export evidence. `scripts/package_website.py` packages a deterministic source ZIP. Large generated media remains outside Git in ignored `promotional-media/`, then is uploaded to Releases; small QR assets and all generator sources are tracked.
- The registered website workflow supports separate explicit media publication and live-verification phases. Verification matches 11 live runtime files and ZIP members byte-for-byte, decodes the delivered movie QR, checks movie duration, downloads the entire real APK and validates its size/SHA/CRC, bundled intro hashes and four-ABI Rust ELF/JNI payload, then repeats browser tests against production. A mocked browser download click is not treated as binary-transport evidence.
- Existing APK build evidence: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47752577794 (**success**). No changes to Android app source were needed for this website/media work.

## Remaining limitation

A creator-voiced final cut needs the user's voice recording and confirmation of intended duration. This delivery does not claim to explain every internal setting in 75 seconds. Physical-device gameplay, measured FPS results, installation/restore and performance are not established by website/transport/static-media tests. No 900-FPS, completed-Rust-rewrite or hardware-safety guarantee is made.
