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
