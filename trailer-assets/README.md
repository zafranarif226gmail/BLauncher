# Narrated trailer production assets

The six MP3 clips in `narration/` are AI-generated spoken narration using the voice selected in this conversation. They are not recordings of the creator or an imitation of a named person. They are retained as production inputs so the final mix can be rebuilt without another speech-service call.

`scripts/score_trailer.py` creates an original electronic instrumental from synthesized notes and percussion (no commercial samples, borrowed melody, or external soundtrack). It places the six voice clips in 0–11, 11–23, 23–36, 36–48, 48–61 and 61–75 second windows with pitch-preserving tempo fitting, lowers music under narration, prevents clipping and exports H.264/AAC. The original silent cuts remain available.

The film is an illustrated launcher walkthrough, not actual device/gameplay footage. FPS and hardware-safety caveats are retained in the narration and film. This task adds no app code or APK changes.

Generate with Python 3.11, numpy 2.3.3, Pillow 11.3.0 and imageio-ffmpeg 0.6.0:

```
python scripts/score_trailer.py
```

Place the existing `BLauncher-trailer-animated-75s.mp4` in ignored `promotional-media/` first. The explicit `publish_narrated` option of the website workflow downloads it from the existing GitHub release and publishes a separate `BLauncher-trailer-voice-and-music-75s.mp4`. It does not deploy the website or overwrite the APK.

## English subtitles

`transcript.json` preserves the actual generated narration wording. `scripts/subtitle_trailer.py` splits it into readable English phrases, estimates their timing inside the six known voice windows, exports an editable `BLauncher-narration-English.srt`, and burns high-contrast subtitles into a separate `BLauncher-trailer-subtitled-75s.mp4`. Timing is estimated, not word-level speech alignment. The caption band sits below the QR bitmap and above the creator credit. Narration/music audio is stream-copied and decoded sample hashes are checked for equality; no new speech is synthesized. Previous editions remain available. Publish using the registered website workflow's explicit `publish_subtitled=true`, with other publication/live-verification inputs false.
