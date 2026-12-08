# BLauncher extended animated trailer — nine minutes

## Scope

A separate **540-second / 09:00 / 1280×720 / 24fps** H.264/AAC film, not a slowed or repeated copy of the 75-second trailer. **Nine one-minute chapters, 45 distinct twelve-second explanatory beats**, fresh English AI narration using the previously selected voice, an original synthesized instrumental and burned-in English captions with editable SRT. Previously published short cuts remain available.

The user asked to put a website QR in the new video. This does **not** reverse their previous instruction to remove trailer/QR promotions from the website: **no website HTML, deployment, APK or download filename is changed**.

## Chapters

- 00:00 Welcome / custom loading / launchpad overview
- 01:00 Home, optional intros, version cards, account and launch tools
- 02:00 Installed versions, profiles, compatibility and required files
- 03:00 Modrinth/CurseForge discovery and provider restrictions
- 04:00 Configured FPS limit versus measured renderer submissions
- 05:00 Device information, storage, heat and partial Rust migration
- 06:00 Appearance, controls, profiles and Zalith 2.9.2 foundation
- 07:00 Offline preparation and encrypted ZIP backups
- 08:00 Website QR / beta download / verification / ending

## Custom motion and sound

New kinetic tile-B loading screens with independent orbiting ring layers and travelling dots, animated segmented loading indicators, chapter/step transitions, a perspective moving star-grid, particles, orbit sweeps, animated progress ladder, lateral phone dolly, floating/scaling/tilting phone camera, illustrated UI ripples, target slider changes, palette changes and caption overlays. Each chapter begins with a short custom loading motif (except the final QR chapter). Loading bars are decorative, with an explicit illustration/not-startup-timing label; they are not fabricated measurements of app speed.

Narration has nine new source clips and a committed exact transcript under `trailer-assets/extended-narration/`. The original 108-BPM instrumental is synthesized in code using notes/percussion, with changing chapter arrangements, smooth music ducking, opening/closing fades and a verified nonclipping mix. No borrowed music, game footage, celebrity voice, external samples or new voice identity was used. Subtitles estimate phrase timing within the actual narration audio durations; they are not forced word-level alignment.

The QR opens exactly **https://blauncher-beta-download.vercel.app/**. It remains stationary and unobstructed throughout the entire final minute. The rendered source QR is tested offline, and the finished encoded movie must decode at 08:05, 08:30 and 08:57 before publication.

## Honesty and provenance

Reuses the existing APK-source BLauncher artwork and source-informed illustrative UI from `scripts/make_trailer.py`, with a new film renderer/storyboard/audio arrangement in `scripts/make_extended_trailer.py`. It does not install/run Android. Every phone feature shot is labelled **ILLUSTRATED UI · NOT A DEVICE RECORDING**. No invented measured FPS, battery, thermal, download or loading-time reading. The slider shows configured targets; measured FPS remains unknown. Device protection is advisory; Rust stage 1 is partial and not a proven FPS gain. Ownership/account/provider/offline requirements remain in the explanation. Both creator and unofficial-project credits are present.

## Verification / reproduction

Five offline tests cover 540-second/12,960-frame structure, nine voice source inputs, all 45 beats, actual artwork motion, QR destination at three times and caption geometry. Representative loading/FPS/end-card artwork inspected before the export.

```
python -m pip install numpy==2.3.3 pillow==11.3.0 qrcode==8.2 imageio-ffmpeg==0.6.0 zxing-cpp==2.3.0
python -m unittest discover -s .github/scripts -p test_extended_trailer.py -v
python scripts/make_extended_trailer.py --workers 2
```

The explicit `publish_extended` workflow input renders nine independent minute segments then concatenates/remuxes with one continuous music/narration track. It verifies exact container duration, full audio/video decode and QR in compressed frames, and publishes movie/SRT/script/QR/evidence to the existing release. Intermediate media remains ignored. No claim of exact byte reproducibility across font/OS/encoder environments is made.

Publication receipts are appended after success; a source commit or completed local preview alone is not a published download.

## Completed publication receipt

- Source `90c686439` committed/pushed on the session branch.
- Workflow https://github.com/zafranarif226gmail/BLauncher/actions/runs/48024189856 **SUCCESS**, extended job `147332569588`.
- Published movie **34,830,361 bytes** (about 34.8 MB), GitHub asset `849621809`, SHA-256 **28b47aa7eb73b2306d13265ae4a0c68014faac062e3f2f3149026ab0fe13e909**.
- Direct movie: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-extended-trailer-9min.mp4
- Script, English SRT, QR PNG and verification JSON were also confirmed as real release assets. The QR was decoded from compressed film frames at 485, 510 and 537 seconds; movie duration verified exactly 540 seconds, H.264 video and AAC audio, all streams decoded fully. Local independent render also passed; environment-dependent output bytes differ, so the digest above is specifically for the published hosted movie.
- New narration clips run about 37–44 seconds per chapter without needing acceleration; the remaining chapter time includes loading/transition and instrumental space. This is a nine-minute narrated feature tour, not nine minutes of continuous speech. Soundtrack sample peak before encoding was about 0.6365, below clipping.
- Representative final captioned loading/home/FPS/QR artwork inspected. Five offline structure/rendering/QR/caption tests passed in both local and hosted execution.
- No website, APK, prior media, QR-removal website policy or creator credit changed. This does not claim actual phone gameplay testing, benchmark measurements, speech forced alignment or complete app feature coverage.

## Requested correction: full-screen loading, not Step 1

Loading now occupies its own full-frame six-second interstitial, centered at 640×298 with three large orbital rings and a large kinetic B, heading and animated loading track. There is **no step number or step ladder during loading**. Subtitles/creator credit remain clear. Content steps start only after that interstitial, each numbered from one.

The first chapter's former `A NEW BEGINNING` loading pseudo-step is removed: former Step 2 **SCREEN ON → Step 1**, former Step 3 **YOUR LAUNCHPAD → Step 2**, former Step 4 **KNOW WHAT YOU SEE → Step 3**, former Step 5 **READY TO EXPLORE → Step 4**. Other chapters' actual content steps remain intact and begin after their own full-screen loading interstitial. The last chapter keeps its uninterrupted sixty-second QR hold. Total duration stays exactly 540 seconds; all nine original narration clips, music and subtitles are retained without new speech generation. There are now 44 actual content beats, plus separate unnumbered loading interstitials.

A sixth regression test explicitly checks the absence of a step during loading and the corrected first-four-step mapping. Representative full-screen loader and first-content-step frames visually inspected. New target filename `BLauncher-extended-trailer-9min-loading-fix.mp4` avoids the old video's cached URL; old published edition is not deleted. Final render/publication receipts follow after verification.

### Corrected edition published

Workflow https://github.com/zafranarif226gmail/BLauncher/actions/runs/48026639512 **SUCCESS**. Corrected movie asset `849678660`, **34,534,324 bytes**, SHA-256 **2b5a7510cc6bad013408b5f48f83501438cc24a243a3fb196ea53cc146cc19c9**:
https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-extended-trailer-9min-loading-fix.mp4

Both local and hosted exports passed all six offline tests, exact 540-second duration, full stream decode and encoded QR checks at 485/510/537 seconds. The report explicitly records `loadingIsANumberedStep: false`, 44 content beats and separate full-screen loading. Unchanged narration/music source inputs were reused. Website/APK untouched.

## Requested correction: speech/subtitle synchronization

The previous edition used word-count-based phrase timing. That can run ahead of a spoken sentence even when the clip as a whole has the right start/end. This revision replaces those estimates with **offline acoustic forced alignment of every actual narration clip**, using PocketSphinx 5.1.0's bundled English acoustic model. No speech is uploaded to another service; the exact generated transcript stays unchanged. Explicit pronunciation entries cover BLauncher, Arif, Modrinth, CurseForge, FPS, APK, QR, VSync and other out-of-vocabulary terms.

`scripts/align_extended_narration.py` applies the same tempo/high-pass policy as the final soundtrack, aligns the known words to that audio at 10ms frame resolution, validates complete word coverage/order and writes `trailer-assets/extended-narration/alignment.json`. The film uses these measured word boundaries for **197 short caption cues / 957 words**, no more than six words per cue, starting at the acoustic first-word time and ending around the last-word boundary. Local acoustic boundaries can still be imperfect; this is not a claim of manual phoneme-perfect editing.

The first spoken `Small screen.` cue is 04.28–05.47, `Big worlds.` is 05.66–06.69, and `Welcome to BLauncher, an open source` begins 06.99. The main first-chapter heading also switches to **Welcome to / BLauncher** at that welcome point rather than leaving **Big worlds** on screen during the welcome. Static main text is explicitly labelled **CHAPTER OVERVIEW** so it cannot be mistaken for the black-band verbatim subtitles. Representative loading and welcome frames inspected.

The giant unnumbered loading interstitial, corrected Step 1 onward, nine-minute duration, original voice/music, English captions and final-minute QR are retained. Seven regression tests now cover complete acoustic transcript coverage, short cue limits, monotonic timestamps and the exact opening order in addition to prior loading/step/QR checks. The new output `BLauncher-extended-trailer-9min-synced.mp4` and `BLauncher-9min-English-synced.srt` use fresh URLs to avoid stale player/file caches. No website or APK changes.

### Speech-synchronized edition published

Workflow https://github.com/zafranarif226gmail/BLauncher/actions/runs/48030806199 **SUCCESS** (renderer source `981c4ac59`). Published movie asset `849765047`, **34,474,905 bytes**, SHA-256 **7286247db1ae342d47308b1ab584dfa6d8f262070b626e6bd3603d0892ed8b69**:
https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-extended-trailer-9min-synced.mp4

New synchronized SRT `BLauncher-9min-English-synced.srt`, 12,765 bytes, and complete acoustic-caption alignment evidence were confirmed as published release assets. Seven hosted tests, full stream decode, exact 540-second duration and all three final-minute compressed QR checks passed. An additional local audio-export regression test brings the local suite to **eight passing tests** and checks 540-second stereo samples, nonclipping mix and exact use of measured cue timings. The first attempted render caught a missing duration variable before any publication; that was fixed, smoke-tested and the successful run above used the corrected renderer.

Local old/new narrated movies decode to the **same original audio samples**, SHA-256 `0d636efdd2dc4644d6383eaea29b2d889a0657edb7fa32514b717521f240fc41`; the WAV soundtrack also matched its pre-change hash. This fix retimes the captions to the voice, not arbitrarily shifting or speeding up the narrator. Opening loading/welcome frames were re-inspected with the aligned captions. Speech boundaries are acoustic estimates, not a claim of flawless manual synchronization throughout every phoneme.

## Requested remix: new, louder music / remove top-corner message

A separate remixed edition keeps the synchronized nine-minute picture/caption timeline and original nine speech clips, but replaces the entire instrumental with a new **114-BPM D-minor / B-flat / F / C** electronic arrangement. New melody, stereo echoes, bass and percussion are synthesized in code without samples or borrowed music. Music is mixed at a higher level than the earlier score; speech-window ducking maintains at least **14 dB voice-over-music RMS separation**, with smooth attack/release. Sample peaks are checked both before and after AAC encoding. Those numerical checks help preserve intelligibility but are not a guarantee of every listener's subjective balance.

Only the former **EXTENDED TOUR / AI VOICE + ORIGINAL SCORE** top-right on-screen message is removed. It is not replaced with a false claim of human-recorded narration; source documentation/container metadata continue to describe the synthetic voice accurately. Main captions, unnumbered full-screen loading, corrected steps, credits and final QR stay unchanged. No speech delay/speed change or fresh synthesis occurs.

`scripts/remix_extended_trailer.py` mixes the new audio, clears only the top-right rectangle, verifies full decode/exact 540-second duration, confirms that corner is free of letters in sampled compressed frames, checks decoded audio peaks, and decodes the final website QR. The `publish_remix` workflow downloads and SHA-pins the actual published synchronized source before remixing, then publishes a new filename rather than deleting prior editions. No website/APK change.

### New-music edition published

Workflow https://github.com/zafranarif226gmail/BLauncher/actions/runs/48033716607 **SUCCESS** (source `ca37c14ca`). Published asset `849809849`, **40,190,695 bytes**, SHA-256 **57279c5d12c8261b81813cfc33621a5d66c32f5cbe9d1f6a6cebd0f09ee88445**:
https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-extended-trailer-9min-new-music.mp4

Both local/hosted runs verified complete decode, exact nine-minute duration, no clipping, blank former top-corner message region in sampled compressed frames and website QR decode. Local mix measured **14 dB voice-over-music RMS separation in every narration clip**, sample peak ~0.6564 before AAC and ~0.6578 after AAC, safely below full scale. Opening compressed preview visually inspected: top-right text removed, welcome heading/subtitles and credits intact. Existing synchronized English SRT applies unchanged because no voice/video timing was changed. Website, APK and earlier trailer editions untouched.

## Editorial redesign

User direction: make the trailer feel deliberately edited rather than an automated slideshow. `scripts/redesign_extended_trailer.py` replaces the prior orbital template with ink/paper/vermilion art direction, oversized typographic openings, alternating left/right product compositions, wide detail cards and quiet text-only cuts. Landscape UI illustrations are fitted inside their composition bounds. Restrained camera drift and short solid wipes replace the constant tilted phone and decorative starfield. Full-frame loading remains unnumbered; actual content starts at step 1. No AI narration corner badge.

Preserves exactly 540 seconds, existing acoustic subtitle timestamps, exact creator credit, final-minute website QR, and the approved louder/ducked soundtrack. Audio is stream-copied (AAC packet hash checked) rather than recomposed or re-encoded. It remains programmatic animation and AI narration, not human-shot footage. No website/APK modifications or gameplay/performance claims. Prior movies retained under their original names. A new `publish_editorial` workflow input publishes the fresh filename after full decode, duration, AAC integrity and compressed-frame QR checks.

### Editorial publication receipt

Final workflow https://github.com/zafranarif226gmail/BLauncher/actions/runs/48036583785 **SUCCESS**, source `eb9d8e4e6`. First draft run `48036027505` was cancelled to correct low-contrast body copy before final publication. Five redesign tests and eight existing trailer tests passed locally. Final export verified by full decode, exact 540-second duration, final QR at 485/510/537 seconds and byte-identical AAC packets to the approved louder soundtrack (packet SHA-256 `14d26eec4fd8701727f215c081a269af3c4d1a72ac12e1a1373b078d27d906ef`). Representative loading, light/dark feature, reversed device and QR frames visually inspected; landscape illustrations stay inside their composition bounds.

Published asset **849871656**, **20,010,917 bytes**, SHA-256 **abad3ef5ea5674d9d93133ac5bfa7e5ad0e40d49b4d97889f55ef82313abc282**:
https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-9min-editorial-redesign.mp4

Local export is separately encoded: 20,005,501 bytes / SHA-256 `f0e27dc606a0bc4a21e1fd8017add43739fc252538b15d4d002faea1f3db6981`. The published asset/report are the hosted verification authority; do not substitute the local movie hash for the release hash. No website or APK changes.

## Aurora redesign — more animation

User rejected the plain editorial style ("tak cantik") and requested another redesign with more animation. `scripts/animate_extended_trailer.py` is a separate edition; previous movies/scripts remain unchanged.

New dark cyan/violet chapter palettes, luminous layered stages, assembling isometric-voxel B loading ident, staggered/eased title entrances, moving perspective lattice, particles, travelling spline highlights, independent floating device/platform/cube motion and animated feature badges. Each content beat now changes its hero/diagram shot every four seconds rather than holding a slide. Chapter-specific sequences animate version/provider cards, configured-limit slider (separate from unknown measured FPS), advisory device rings, colour swatches and backup flow. They are illustrations, not device recordings or benchmarks. Full-screen loading remains separate from numbering; 44 numbered content beats remain.

Speech, approved louder ducked music and acoustic subtitle timestamps stay unchanged. AAC is stream-copied and packet-hash checked at export; exactly 540 seconds. QR pixels stay stationary with their quiet zone while the surrounding scene animates. Exact creator credit retained in a protected footer; no top-corner AI message. Website/APK untouched.

Six new regression tests check motion across all 44 beats, animation in all eight feature diagrams, stationary/decodable final QR, unnumbered loading, text-panel fit/contrast, and caption/credit separation. Initial raw-frame measurement: minimum 2.9% changed pixels over half a second in the sampled hero regions across all content beats. Publication additionally requires complete video/audio decode, exact duration, compressed-frame QR at 485/510/537 seconds and exact approved AAC packet identity.

### Aurora publication receipt

Workflow https://github.com/zafranarif226gmail/BLauncher/actions/runs/48047788465 **SUCCESS**, source `ac01b4497`. Published movie asset **850109652**, **37,069,877 bytes**, SHA-256 **0c8b89975f2bbd0532f30b564afe3cb0ebabb9a377e77c378bda785eb426d4ab**:
https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-9min-animated-redesign.mp4

Six new animation tests plus eight existing extended-trailer and five editorial tests passed locally (19 total). Local full export: 540 seconds, complete decode, compressed QR at 485/510/537 seconds, unchanged AAC packet hash `14d26eec4fd8701727f215c081a269af3c4d1a72ac12e1a1373b078d27d906ef`; all 44 hero-region motion samples pass. Representative assembling ident, feature cards, cube composition, phone stage, FPS and final QR frames visually inspected. Local movie is separately encoded: **37,153,318 bytes**, SHA-256 `2d4d3d803462d4da79650621c35fbfb64de435c7a66dbc39016d1ea02d0a0955` (not the release digest). Hosted job runs the same full-export verification before publication. Direct sandbox download of hosted verification JSON hit the release-assets network EOF; movie asset/digest and workflow success were confirmed via GitHub API. Earlier movies, website and APK unchanged.

## Selected premium identity + cinematic wilderness redesign

User rejected the Aurora look and logo, then explicitly chose **premium & clean & cinematic Minecraft**, and a new logo for **APK + website + trailer**. They selected concept 2. The canonical doorway-B mark in `brand/` is a faithful vector-clean adaptation of that selection; rejected floating-cube logo is not reused.

New film `scripts/make_premium_trailer.py`: generated original warm valley/cool mountain landscapes, slow continuous digital dolly, clean ivory typography, restrained emerald accents, alternating establishing/product/close-up/brand shots every 3.5 seconds. These are concept environments and source-informed UI illustrations, not actual Minecraft gameplay. The selected B appears unchanged in a dedicated six-second full-screen unnumbered loading sequence, the masthead and brand reprises. Same 540 seconds, clear approved AAC soundtrack packet-copied, existing acoustic captions and exact credit. Last-minute QR is stationary with its quiet zone. Website trailer/QR UI stays removed.

Android resources updated in every legacy density, round/adaptive and monochrome icons; background green, foreground padded into guaranteed safe circle. Version code increases 200077 → **200078** for an in-place update with the existing application ID/signing configuration. APK rebuild requires full CI and packaged-image verification. No game files/settings/worlds removed, and no hosting/wow features restored. Historical published APK is retained; new build publishes to its own source-specific release with the same requested filename `BlauncherBeta_1.0.apk`.

### Premium edition delivered

See [PREMIUM-BRAND-DELIVERY.md](PREMIUM-BRAND-DELIVERY.md) for the complete selected-logo/trailer/APK/website receipts. Movie publication **48050651206 SUCCESS**, new-icon APK validation job **48050429578 / Build / apk SUCCESS**, artifact publication **48052381030 SUCCESS**, final live website verification **48053329001 SUCCESS**. Production **dpl_B4T6G69Z4xyDT53b3rRRHXL6KsCA READY**. Same selected doorway B across canonical SVG/PNG, trailer and Android icons. Final movie is nine minutes, 54,177,621 bytes, SHA-256 `acf8a2a587537ef923642b1916592606c67a3e1fa77a33a64df3bc7601d33e2a`; new source-specific APK is code 200078, 452,849,240 bytes, SHA-256 `c7323fb87ae90ccedd745f81e2c5bba8e4c8f6a19964feb6161fc07450b79658`. Older movies/APK retained; no physical-device testing claimed.

## Editing-screen cold open — user chose 9:08

User requested a CapCut editing screen **before** the loading screen, then zoom into the preview and start the trailer. Explicitly offered keeping nine minutes by restructuring versus adding eight seconds without cutting the original; user chose **9 minutes 8 seconds**. This supersedes the exact-nine-minute constraint for this new edition only.

`scripts/add_editor_intro.py` creates an original illustrative desktop editor (labelled CapCut-style, not an actual CapCut session): media assets, animated clip drag/drop, trim, keyframe highlights, cursor, waveforms and moving playhead. At five seconds the camera smoothly zooms into the actual premium movie's opening frame, resolving to its full-resolution pixels before the original starts at **00:08**. Original full-screen loading then runs, followed by all original content, voice, synchronized subtitles, creator credit and final-minute QR. No real CapCut recording or human-editing provenance claimed.

New output `BLauncher-premium-editor-intro-9m08s.mp4`: **548 seconds**, original 540-second film not cut. Quiet original eight-second instrumental/click bed contains no speech. Original audio/video shift together exactly eight seconds; encoding introduces normal compression differences but no retiming, changes to the narrator or new speech. Separate SRT adds eight seconds to all 197 original cue times. Video verification checks full decode, exact duration, source/final matching frames at +8 seconds, sampled narration waveform similarity at +8, nonclipping decoded audio and final QR at 518/545 seconds. Five tests cover duration/clip count, actual-frame preview, zoom landing, editing/camera motion and every shifted cue. Website, APK, chosen logo and previous films unchanged. Hosted job fetches SHA-pinned published premium source, not an assumed local encoding.

### Editing intro publication receipt

Workflow https://github.com/zafranarif226gmail/BLauncher/actions/runs/48060256124 **SUCCESS**, source `3f65e8acb`. Published movie asset **850374864**, **58,854,093 bytes**, SHA-256 **9f5bd5a0b3ba1848aaec05e59c6cac6155018ac4e8655a5ec20965f57c081b6d**:
https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-premium-editor-intro-9m08s.mp4

Shifted English SRT asset **850374863**, 12,765 bytes, SHA-256 **3d529f4e1cfe6828e9ab124e491f25f61552299a287ea50270e366c26a8dc568**:
https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-premium-editor-intro-English.srt

Both export paths verified all **548 seconds** decode, source-content samples at +8 seconds and QR at 518/545 seconds. Local five tests pass; three sampled narration comparisons have cosine similarity >=0.99996 after normal AAC re-encoding, decoded peak **0.65774**, six sampled frame mean pixel differences <1.06/255. Compressed editing and subsequent loading frames visually inspected; final pre-film intro frame resolves to the exact full-resolution source opening in the renderer. Local separately encoded file is 58,810,411 bytes / SHA-256 `7dfb7a3f131087c4ef0c21506a71b47a0445c67c2b0821f05d8ace78030eea01`. Prior premium movie, selected brand, APK and live site remain unchanged.

## Natural editor-only refinement — no tick effects

User clarified: make **only** the CapCut-style editing intro more human/natural and expressed dislike of the tick-tick sound. `scripts/refine_editor_intro.py` changes only the illustrative editor's interaction choreography and intro sound. Same eight-second cold open, same original camera zoom/easing/resolution resolve, same complete 540-second premium source and +8s captions. No website/APK/logo/loading/main-film redesign.

Pointer now pauses to select and inspect, follows a curved path while the clip thumbnail stays grabbed beneath it, drops the clip into V1, pauses at the trim edge, makes a small trim correction and ripple-shifts downstream clips. Playhead remains stationary during edits, moves only for a deliberate brief scrub (actual source preview/timecode follows), then Home returns to the opening before fullscreen. Removed automatic inspector keyframe toggles and decorative periodic click rings. Still an original animation, not real CapCut footage or evidence of human editing.

Intro audio is a smooth very quiet pad with **no clicks/ticks/taps or per-action sound effects**. Five new tests cover intentional cursor holds, trim correction, stationary playhead, low transient/high-frequency audio energy, unchanged duration and exact zoom landing; original five editing-intro tests also pass. Existing full export verification again checks 548-second decode, six body frames at original offset, narration waveform similarity, safe audio peak, cue offset and final QR. New filename preserves the preceding film and unchanged English SRT.

### Natural editor-only edition published

Workflow https://github.com/zafranarif226gmail/BLauncher/actions/runs/48061715413 **SUCCESS**, source `ed2761e68`. New movie asset **850406397**, **58,882,201 bytes**, SHA-256 **353d6d9cbeb85bbd674fc20788eb1b72193c909eee53f51ad6c49b48b6a319fc**:
https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-premium-natural-editor-9m08s.mp4

Ten unit tests passed locally and hosted, plus full export verification. Local complete 548s decode and six original-film frame comparisons pass; sampled narration cosine similarity >=0.99996, peak 0.65774, QR at 518/545s passes. Quiet intro pad passes transient and >800Hz energy checks; no action-click generators used. Selected drag, trim and source-preview scrub frames inspected. Local encoding: 58,839,788 bytes / SHA-256 `bd6e6fe378e617cf067e9fe2d0bd555a174daf9f15dbc97c6211932fad5ecd2d`. Prior +8s English SRT applies unchanged. Previous movies and website/APK/logo retained unchanged.
