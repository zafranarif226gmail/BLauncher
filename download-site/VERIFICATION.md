# Website refresh verification

## Locally checked

- 53 Chromium assertions at 360/390/768/1440 widths, including no horizontal overflow and no serious/critical axe WCAG A/AA findings.
- Exact creator-credit wording, links and red colour in both locations.
- Removed obsolete Google-login FAQ/marketing text; eight remaining disclosures.
- Correct internal app version 2.12.0, renamed APK, SHA-256, build URL and download route; malformed metadata disables downloading.
- QR bitmap decodes to https://blauncher-beta-download.vercel.app/.
- The revised trailer has 12 brisk chapters and a lit landscape phone, original packaged artwork and clearly labelled illustrated UI; its denser 232-word script supports faster future narration.
- Trailer generator exports 75 seconds / 1800 frames / 24 fps / 1280×720 H.264. The QR is decoded again from a frame extracted from the encoded movie. The export is intentionally silent, ready for the creator's own voice recording.
- Screenshots inspected at desktop/mobile; procedural trailer title/FPS/end cards inspected.

## Hosted checks

The explicitly dispatched `.github/workflows/website-verify.yml` publishes the small media/checksum/source-ZIP assets without rebuilding or changing the APK, and separately verifies the live website and full APK transfer. The exact run/deployment receipt is recorded in `docs/WEBSITE-REFRESH-2.12.0.md` after completion. Publishing and verification are separate options so an old live site is never used as evidence for a new source tree.

## Not claimed

No physical Android device tests, gameplay FPS results, guaranteed performance/heat protection, exhaustive manual accessibility audit, complete Rust rewrite or user-voice recording. Browser download routing uses an intercepted request; complete binary transport is checked separately. The QR destination is not the custom domain previously observed serving a parking page.
