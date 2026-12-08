# Orbit / full-site motion redesign

## Delivered

Production: https://blauncher-beta-download.vercel.app/

- Dark violet and mint theme across header, hero, features, FPS explainer, trailer/QR, download, installation, verification, FAQ and footer.
- First-visit animated BLauncher intro with orbit rings, logo pulse, decorative progress line and fade. The note explicitly says it opens the website, not game downloads. Duration under two seconds; skipped for same-tab repeat visits, deep links, reduced-motion or paused animation preference.
- Floating perspective world console, animated headline gradient, orbital background, hover-lift cards, button sheen, nav underline, section entrances, FAQ transitions and scroll progress meter.
- Persistent Pause animations control, safe local/session storage handling, OS reduced-motion listener, no JavaScript fallback, no scroll/focus lock and no interaction interception by decorative layers.
- Content remains visible regardless of intersection-observer delivery; entrance effects are progressive decoration, never required to expose text. CSS independently dismisses the loading overlay even if later JavaScript fails.
- Both exact creator credits retain their red linked creator. APK remains `BlauncherBeta_1.0.apk`; no app source/binary or internal version changed. Obsolete Google-login questions remain absent. Narrated/music/subtitled trailer and QR remain accessible.

## Verification and publication

Source: `0f301be34` on `arena/3d10ec35-blauncher`.

- **62 local and production browser assertions passed**: four viewport widths, no horizontal overflow, no serious/critical axe A/AA findings, exact credits, APK routing and checksum, clipboard, FAQ interactions, invalid metadata, loader dismissal, pause/resume, reduced motion and readable no-JavaScript fallback.
- Desktop and mobile full-page screenshots inspected. A revealed-content screenshot issue was caught locally and corrected so offscreen content is never blank; checksum contrast was corrected before publication.
- Website archive SHA-256: `c63197a1125aad5d5116d145f00a052f1b4630afb06b3cafbd5026b6defcecb6`.
- ZIP/checksum publication run **47989238420 SUCCESS**.
- Vercel production deployment **dpl_AKxYTU4mcobw7pL4ChoPy1vEr7AG READY / PROMOTED**, canonical alias assigned. Existing project/team and SHA-pinned ZIP bootstrap with Build Output API v3 security headers retained; no DNS, secret or project changes.
- Production verification run **47989357874 SUCCESS**, verify job **147217559866**: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47989357874
- Live checks also transferred the full actual APK, verified SHA/size/CRC, packaged video hashes and four native Rust ABIs; downloaded the subtitled film and decoded its final QR; matched all 11 website runtime files byte-for-byte and checked the security headers and published ZIP.

No network fonts, animation framework, tracking, new hosting feature in the APK, fake FPS claims or gameplay/device certification were introduced. Unrelated untracked configuration/cache files remain untouched.

## Follow-up: remove website trailer promotion

Removed the feature-trailer panel, its headline/description, watch/download link and narration-script link per request. Replaced the hero trailer anchor with Explore features so no dead navigation remains. Retained the website QR as a standalone sharing section, APK, credits, theme and motion. Published trailer files remain in Releases; no release media deletion was requested.

Source `49ae0dc98`; ZIP SHA-256 `595456a2ccfe11f6ff4145dd0086f9e15ea69893b74e4dcd53a139ee923411fb`. Publication run `47991468133` succeeded; production deployment `dpl_FQkKWxQSpPj5F2xydCFSKpdWz3oi` created. Live verification run https://github.com/zafranarif226gmail/BLauncher/actions/runs/47991587021 **SUCCESS**, including **63 browser assertions** with explicit removed-panel/text/dead-anchor checks, all 11 production runtime files and full APK delivery verification.

## Follow-up: remove requested before-install box

Removed the exact `Before you install` download-card callout and its paragraph; all other content, credits, APK, animation and verification stay unchanged. Source `62668fbc2`, archive SHA-256 `c194d1696f5e4a2e4b2a270fa3ef47159ec9e9ef4c6f7269e5b37ea158d585ae`. Site publication `47992160385` succeeded; production deployment `dpl_4TxVwD2hrAoCKLK5GAwbpXsHsBNV` created. Live verification https://github.com/zafranarif226gmail/BLauncher/actions/runs/47992280855 **SUCCESS** with **65 browser assertions**, including absence of this box/copy, production source matching and complete real APK delivery checks. No APK rebuild or claim of production signing was introduced.

## Follow-up: remove website QR sharing

Removed the entire QR/share section, scan/save copy, image and download link; verified no watch-trailer button or trailer promotion remains in the page. Re-numbered the download section. Credits, verified APK URL, animations and the release media are unchanged. Static production assets retained for historical media generation are not linked or displayed.

Source `d07a61af1`; site ZIP SHA-256 `65fd3e2f1d99556bda30267851b4eb9f895fa5a755c7d09c1eaded642eec8ebc`. Publication `47992776356` succeeded; deployed through existing SHA-pinned bootstrap as `dpl_Ho8WG4KMpatxLYL6x8S7VFna8hHG`. Live verification https://github.com/zafranarif226gmail/BLauncher/actions/runs/47992900888 **SUCCESS**: **66 browser assertions**, including absent QR/share/trailer UI and all existing layout/accessibility/download tests, plus complete runtime-file/ZIP/full-APK transport checks. Loader test now waits for actual removal with a bounded timeout instead of a fixed sleep to avoid timing flakiness under runner load.
