#!/usr/bin/env python3
"""Render the BLauncher 2.9 Beta 1 trailer (original visuals and synth cue).

Dependencies: pillow, numpy, qrcode[pil], imageio-ffmpeg
Example:
  python build_trailer.py --output /tmp/BlauncherTrailer.mp4 \
      --poster /tmp/BlauncherTrailerPoster.jpg
"""
from __future__ import annotations

import argparse
import math
import subprocess
import tempfile
import wave
from pathlib import Path

import imageio_ffmpeg
import numpy as np
import qrcode
from PIL import Image, ImageDraw, ImageFont

WIDTH, HEIGHT, FPS, DURATION = 1280, 720, 24, 20.0
ARM64_URL = (
    "https://github.com/zafranarif226gmail/BLauncher/releases/download/"
    "v2.9-beta1/BlauncherBeta-arm64.apk"
)
UNIVERSAL_URL = (
    "https://github.com/zafranarif226gmail/BLauncher/releases/download/"
    "v2.9-beta1/BlauncherBeta.apk"
)
BG = (7, 16, 12)
WHITE = (243, 247, 241)
MUTED = (185, 199, 187)
GREEN = (193, 245, 138)
MINT = (125, 215, 161)
FONT_ROOT = Path("/usr/share/fonts/truetype/dejavu")


def font(name: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(FONT_ROOT / name), size=size)


F_REG = lambda n: font("DejaVuSans.ttf", n)
F_BOLD = lambda n: font("DejaVuSans-Bold.ttf", n)
F_MONO = lambda n: font("DejaVuSansMono.ttf", n)
F_MONO_BOLD = lambda n: font("DejaVuSansMono-Bold.ttf", n)


def make_background() -> Image.Image:
    stops = [
        (0.00, (13, 30, 49)),
        (0.30, (22, 69, 83)),
        (0.57, (48, 119, 119)),
        (0.77, (192, 126, 96)),
        (1.00, (235, 184, 123)),
    ]
    y = np.linspace(0, 1, HEIGHT, dtype=np.float32)
    sky = np.empty((HEIGHT, WIDTH, 3), dtype=np.uint8)
    for channel in range(3):
        sky[:, :, channel] = np.interp(
            y, [s[0] for s in stops], [s[1][channel] for s in stops]
        ).astype(np.uint8)[:, None]
    x_tint = np.linspace(0, 1, WIDTH, dtype=np.float32)[None, :]
    sky[:, :, 2] = np.clip(sky[:, :, 2].astype(np.float32) + 10 * (1 - x_tint), 0, 255)
    image = Image.fromarray(sky, "RGB").convert("RGBA")
    draw = ImageDraw.Draw(image, "RGBA")

    # Soft sunset disc and glow, with a stepped pixel horizon.
    draw.ellipse((765, 115, 1145, 495), fill=(255, 190, 114, 28))
    draw.ellipse((820, 170, 1090, 440), fill=(255, 205, 131, 70))
    draw.ellipse((858, 208, 1052, 402), fill=(255, 224, 164, 225))
    for y0 in (338, 358, 380, 401):
        draw.rectangle((860, y0, 1051, y0 + 8), fill=(239, 166, 111, 90))

    # Distant, deliberately block-stepped ridgelines; original voxel-inspired art.
    far = [
        (0, 408), (90, 365), (154, 377), (222, 324), (281, 358),
        (350, 300), (413, 342), (496, 279), (560, 325), (637, 303),
        (704, 348), (782, 292), (852, 330), (928, 276), (1004, 324),
        (1080, 284), (1160, 345), (1280, 302), (1280, 522), (0, 522),
    ]
    draw.polygon(far, fill=(47, 81, 83, 255))
    draw.polygon([(0, 448), (90, 402), (154, 414), (222, 361), (281, 395),
                  (350, 337), (413, 379), (496, 316), (560, 362), (637, 340),
                  (704, 385), (782, 329), (852, 367), (928, 313), (1004, 361),
                  (1080, 321), (1160, 382), (1280, 339), (1280, 505), (0, 505)],
                 fill=(68, 105, 94, 190))

    # Forest silhouettes with cubic canopy clusters.
    for x, y0, scale, color in [
        (62, 407, 1.0, (20, 50, 44, 255)), (148, 418, .8, (25, 61, 48, 255)),
        (262, 397, 1.1, (24, 58, 48, 255)), (389, 423, .78, (28, 65, 51, 255)),
        (1084, 408, .95, (25, 59, 48, 255)), (1188, 395, 1.1, (19, 49, 42, 255)),
    ]:
        trunk_w = int(13 * scale)
        trunk_h = int(55 * scale)
        draw.rectangle((x, y0, x + trunk_w, y0 + trunk_h), fill=(53, 50, 40, 255))
        for dx, dy, ww, hh in [(-23, -35, 58, 32), (-16, -56, 44, 28), (-5, -76, 24, 28),
                               (-35, -18, 30, 28), (19, -19, 30, 28)]:
            box = (x + int(dx * scale), y0 + int(dy * scale),
                   x + int((dx + ww) * scale), y0 + int((dy + hh) * scale))
            draw.rectangle(box, fill=color)
            draw.rectangle((box[0], box[1], box[2], box[1] + max(3, int(5 * scale))),
                           fill=(78, 130, 78, 115))

    # Layered block ground, with highlighted grass edges and shadowed faces.
    draw.polygon([(0, 495), (145, 484), (280, 498), (421, 478), (560, 497),
                  (710, 481), (866, 500), (1004, 480), (1155, 496), (1280, 482),
                  (1280, 720), (0, 720)], fill=(35, 71, 50, 255))
    draw.polygon([(0, 503), (145, 492), (280, 506), (421, 486), (560, 505),
                  (710, 489), (866, 508), (1004, 488), (1155, 504), (1280, 490),
                  (1280, 520), (0, 520)], fill=(105, 148, 78, 255))
    draw.rectangle((0, 521, WIDTH, 565), fill=(55, 91, 57, 255))
    draw.rectangle((0, 565, WIDTH, 720), fill=(32, 57, 42, 255))
    for x in range(-40, WIDTH + 60, 96):
        top = 520 + ((x // 96) % 3) * 8
        draw.rectangle((x, top, x + 62, 562), fill=(65, 103, 62, 180))
        draw.rectangle((x + 8, top + 17, x + 48, top + 20), fill=(104, 139, 75, 140))
        draw.rectangle((x + 39, 568, x + 83, 624), fill=(25, 47, 36, 150))

    # Small floating block silhouettes suggest a game world without using game assets.
    for x, y0, size in [(690, 432, 18), (756, 453, 11), (815, 423, 13), (516, 452, 10)]:
        draw.rectangle((x, y0, x + size, y0 + size), fill=(190, 206, 133, 165))
        draw.rectangle((x, y0, x + size, y0 + 3), fill=(226, 237, 166, 190))

    # Subtle left-side shade keeps the typography clear over the moving scene.
    shade = Image.new("RGBA", (WIDTH, HEIGHT), (0, 0, 0, 0))
    shade_px = np.zeros((HEIGHT, WIDTH, 4), dtype=np.uint8)
    x_alpha = np.linspace(162, 0, WIDTH, dtype=np.float32)
    y_factor = (0.68 + 0.32 * np.sin(np.linspace(0, math.pi, HEIGHT)))[:, None]
    shade_px[:, :, 0:3] = (4, 12, 10)
    shade_px[:, :, 3] = np.clip(y_factor * x_alpha[None, :], 0, 175).astype(np.uint8)
    shade = Image.fromarray(shade_px, "RGBA")
    return Image.alpha_composite(image, shade)


def make_qr() -> Image.Image:
    qr = qrcode.QRCode(version=None, error_correction=qrcode.constants.ERROR_CORRECT_Q,
                       box_size=8, border=4)
    qr.add_data(ARM64_URL)
    qr.make(fit=True)
    return qr.make_image(fill_color="#08110b", back_color="white").convert("RGB").resize(
        (220, 220), Image.Resampling.NEAREST
    )


def smoothstep(value: float) -> float:
    value = min(1.0, max(0.0, value))
    return value * value * (3 - 2 * value)


def wrapped(text: str, limit: int) -> list[str]:
    result: list[str] = []
    while len(text) > limit:
        cut = text.rfind("/", 0, limit + 1)
        if cut < limit // 2:
            cut = limit
            result.append(text[:cut])
            text = text[cut:]
        else:
            result.append(text[:cut + 1])
            text = text[cut + 1:]
    if text:
        result.append(text)
    return result


def draw_pill(draw: ImageDraw.ImageDraw, xy: tuple[int, int], label: str,
              fill=(193, 245, 138, 28), outline=(193, 245, 138, 100),
              text_color=GREEN) -> None:
    x, y = xy
    f = F_BOLD(14)
    box = draw.textbbox((0, 0), label, font=f)
    w = box[2] - box[0] + 26
    draw.rounded_rectangle((x, y, x + w, y + 34), radius=17, fill=fill, outline=outline, width=1)
    draw.text((x + 13, y + 8), label, font=f, fill=text_color)


def draw_opening(draw: ImageDraw.ImageDraw, t: float) -> None:
    alpha = smoothstep(min(t / .55, (4.0 - t) / .4))
    lift = int((1 - alpha) * 16)
    draw.rounded_rectangle((76, 64, 124, 112), radius=14,
                           fill=(193, 245, 138, int(235 * alpha)))
    draw.text((91, 66), "B", font=F_BOLD(36), fill=(15, 32, 18, int(255 * alpha)))
    draw.text((139, 68), "BLauncher", font=F_BOLD(25), fill=(*WHITE, int(255 * alpha)))
    draw_pill(draw, (944, 70), "ANDROID BETA 1")
    draw.text((82, 224 + lift), "YOUR NEXT WORLD", font=F_BOLD(59),
              fill=(*WHITE, int(255 * alpha)), stroke_width=1, stroke_fill=(3, 12, 10, 130))
    draw.text((82, 296 + lift), "STARTS HERE.", font=F_BOLD(78),
              fill=(*GREEN, int(255 * alpha)), stroke_width=1, stroke_fill=(3, 12, 10, 150))
    draw.text((87, 405), "BLauncher 2.9 Beta 1", font=F_BOLD(25), fill=(*WHITE, int(245 * alpha)))
    draw.text((87, 448), "A new home for your Minecraft worlds", font=F_REG(19), fill=(*MUTED, int(245 * alpha)))


def draw_feature_card(draw: ImageDraw.ImageDraw, t: float, kicker: str, title: str,
                      subtitle: str, bullets: list[str], scene_start: float,
                      scene_end: float) -> None:
    alpha = smoothstep(min((t - scene_start) / .45, (scene_end - t) / .4))
    panel_alpha = int(217 * alpha)
    draw.rounded_rectangle((72, 160, 812, 590), radius=30,
                           fill=(6, 16, 12, panel_alpha), outline=(193, 245, 138, int(50 * alpha)), width=2)
    draw.text((112, 194), kicker.upper(), font=F_BOLD(15), fill=(*GREEN, int(255 * alpha)))
    draw.text((108, 235), title, font=F_BOLD(43), fill=(*WHITE, int(255 * alpha)))
    draw.text((111, 294), subtitle, font=F_REG(19), fill=(*MUTED, int(255 * alpha)))
    y = 368
    for line in bullets:
        draw.rounded_rectangle((112, y + 1, 138, y + 27), radius=13,
                               fill=(193, 245, 138, int(245 * alpha)))
        draw.text((119, y + 2), "✓", font=F_BOLD(18), fill=(13, 30, 16, int(255 * alpha)))
        draw.text((154, y), line, font=F_BOLD(20), fill=(*WHITE, int(255 * alpha)))
        y += 53


def draw_end_card(frame: Image.Image, draw: ImageDraw.ImageDraw, qr: Image.Image, t: float) -> None:
    alpha = smoothstep((t - 14.4) / .65)
    a = int(246 * alpha)
    draw.rounded_rectangle((50, 55, 1230, 665), radius=30,
                           fill=(5, 13, 9, a), outline=(193, 245, 138, int(155 * alpha)), width=2)
    draw.text((88, 88), "BLAUNCHER  ·  BETA 1", font=F_BOLD(18), fill=(*GREEN, int(255 * alpha)))
    draw.text((84, 128), "GET THE LATEST BUILD", font=F_BOLD(43), fill=(*WHITE, int(255 * alpha)))
    draw.text((88, 188), "Android 5.0+  ·  verified in CI  ·  v2.9 Beta 1",
              font=F_REG(17), fill=(*MUTED, int(255 * alpha)))

    draw.rounded_rectangle((88, 236, 838, 282), radius=22,
                           fill=(193, 245, 138, int(240 * alpha)))
    draw.text((108, 247), "ARM64 APK  ·  RECOMMENDED FOR CPH2483", font=F_BOLD(16),
              fill=(13, 31, 17, int(255 * alpha)))
    draw.text((90, 305), "Exact direct download link:", font=F_BOLD(16), fill=(*WHITE, int(255 * alpha)))
    for i, line in enumerate(wrapped(ARM64_URL, 63)):
        draw.text((90, 335 + i * 24), line, font=F_MONO(13), fill=(*GREEN, int(255 * alpha)))

    draw.text((90, 405), "Universal APK alternative:", font=F_BOLD(14), fill=(*WHITE, int(255 * alpha)))
    for i, line in enumerate(wrapped(UNIVERSAL_URL, 70)):
        draw.text((90, 428 + i * 20), line, font=F_MONO(11), fill=(*MUTED, int(245 * alpha)))
    draw.text((90, 497), "Android 15 startup retest on CPH2483 is still pending.",
              font=F_BOLD(13), fill=(255, 203, 145, int(255 * alpha)))
    draw.text((90, 526), "Scan the code to open the exact arm64 APK link.",
              font=F_REG(13), fill=(*MUTED, int(255 * alpha)))

    qr_x, qr_y = 930, 250
    draw.rounded_rectangle((qr_x - 17, qr_y - 17, qr_x + 237, qr_y + 237),
                           radius=18, fill=(255, 255, 255, int(255 * alpha)))
    if alpha > .96:
        frame.paste(qr, (qr_x, qr_y))
    draw.text((qr_x + 14, 511), "SCAN TO DOWNLOAD", font=F_BOLD(14), fill=(*GREEN, int(255 * alpha)))
    draw.text((qr_x + 15, 540), "Arm64 APK", font=F_REG(14), fill=(*MUTED, int(255 * alpha)))


def make_frame(background: Image.Image, qr: Image.Image, t: float) -> Image.Image:
    frame = background.copy()
    draw = ImageDraw.Draw(frame, "RGBA")

    # Slow drifting pixel clouds and fireflies add motion without distracting from copy.
    for j, (start_x, y, scale) in enumerate([(90, 118, 1.0), (630, 92, .72), (1080, 165, .6)]):
        x = int((start_x + t * (11 + j * 4)) % 1500 - 130)
        w, h = int(76 * scale), int(18 * scale)
        cloud = (205, 229, 208, 32)
        draw.rectangle((x, y, x + w, y + h), fill=cloud)
        draw.rectangle((x + int(16 * scale), y - int(11 * scale), x + int(58 * scale), y + int(5 * scale)), fill=cloud)
        draw.rectangle((x + int(5 * scale), y + h - 2, x + w - 4, y + h + 3), fill=(11, 31, 29, 22))
    for i in range(17):
        px = (i * 173 + int(t * (12 + i % 4) * 7)) % WIDTH
        py = 205 + (i * 67) % 340
        twinkle = .45 + .55 * math.sin(t * 2.1 + i * 1.7) ** 2
        opacity = int(110 * twinkle)
        draw.rectangle((px, py, px + 3, py + 3), fill=(216, 255, 181, opacity))

    if t < 3.95:
        draw_opening(draw, t)
    elif t < 7.65:
        draw_feature_card(draw, t, "Built for Android", "Your worlds, ready.",
                          "A beta update for the next launch.",
                          ["Android 5.0 and newer", "Arm64 + all-ABI APKs", "Clear install options"],
                          3.95, 7.65)
    elif t < 11.45:
        draw_feature_card(draw, t, "Keep your worlds close", "Back up offline.",
                          "Save a ZIP without Dropbox or internet.",
                          ["Open Settings → Cloud backup", "Export a portable ZIP", "Restore when you need it"],
                          7.65, 11.45)
    elif t < 14.55:
        draw_feature_card(draw, t, "BLauncher 2.9 Beta 1", "A better start.",
                          "Built and checked across five Android ABIs.",
                          ["Compose / Navigation ABI check", "Android 5.0+ compatibility", "Debug beta — device test pending"],
                          11.45, 14.55)
    else:
        draw_end_card(frame, draw, qr, t)

    # Persistent small beta bug and a simple playhead create a finished trailer feel.
    if t < 14.2:
        draw.text((78, 668), "BLAUNCHER  /  ANDROID BETA 1", font=F_BOLD(11), fill=(226, 239, 224, 165))
    progress = min(t / DURATION, 1.0)
    draw.rounded_rectangle((77, 696, 1203, 700), radius=2, fill=(255, 255, 255, 45))
    draw.rounded_rectangle((77, 696, 77 + int(1126 * progress), 700), radius=2,
                           fill=(193, 245, 138, 220))
    return frame.convert("RGB")


def make_soundtrack(path: Path) -> None:
    sample_rate = 44100
    count = int(sample_rate * DURATION)
    time = np.arange(count, dtype=np.float64) / sample_rate
    left = np.zeros(count, dtype=np.float64)
    right = np.zeros(count, dtype=np.float64)
    chord_notes = [
        (164.81, 196.00, 246.94, 329.63),
        (130.81, 164.81, 196.00, 261.63),
        (146.83, 196.00, 220.00, 293.66),
        (146.83, 185.00, 220.00, 293.66),
    ]
    chord_starts = (0.0, 5.0, 10.0, 15.0)
    chord_len = 5.0
    for index, (start, notes) in enumerate(zip(chord_starts, chord_notes)):
        begin = int(start * sample_rate)
        end = min(count, int((start + chord_len) * sample_rate))
        local = time[begin:end] - start
        attack = np.clip(local / .8, 0, 1)
        release = np.clip((chord_len - local) / 1.1, 0, 1)
        env = attack * release
        pad = np.zeros_like(local)
        for n, hz in enumerate(notes):
            phase = .13 * n
            tone = np.sin(2 * np.pi * hz * local + phase)
            overtone = .26 * np.sin(2 * np.pi * hz * 2.005 * local + phase)
            pad += (tone + overtone) * (.035 / (1 + .18 * n))
        left[begin:end] += pad * env
        right[begin:end] += pad * env * .94

    # A soft, original pluck pattern and low pulse; no sampled or licensed music.
    plucks = (329.63, 392.00, 493.88, 392.00, 293.66, 349.23, 440.00, 349.23,
              246.94, 293.66, 369.99, 293.66, 293.66, 349.23, 440.00, 349.23)
    for beat in range(40):
        start = beat * .5 + .18
        if start >= DURATION:
            break
        begin = int(start * sample_rate)
        length = min(int(.42 * sample_rate), count - begin)
        local = np.arange(length, dtype=np.float64) / sample_rate
        hz = plucks[beat % len(plucks)]
        env = np.exp(-local * 8.5) * np.minimum(local / .012, 1.0)
        tone = np.sin(2 * np.pi * hz * local) + .25 * np.sin(2 * np.pi * hz * 2 * local)
        sample = .055 * tone * env
        pan = .5 + .28 * math.sin(beat * .83)
        left[begin:begin + length] += sample * math.sqrt(1 - pan)
        right[begin:begin + length] += sample * math.sqrt(pan)

    for beat in range(20):
        start = beat * 1.0
        begin = int(start * sample_rate)
        length = min(int(.28 * sample_rate), count - begin)
        local = np.arange(length, dtype=np.float64) / sample_rate
        freq = 78 - 24 * np.clip(local / .25, 0, 1)
        phase = 2 * np.pi * np.cumsum(freq) / sample_rate
        thump = .11 * np.sin(phase) * np.exp(-local * 15)
        left[begin:begin + length] += thump
        right[begin:begin + length] += thump

    fade_in = np.clip(time / .75, 0, 1)
    fade_out = np.clip((DURATION - time) / 1.5, 0, 1)
    envelope = np.minimum(fade_in, fade_out)
    left *= envelope
    right *= envelope
    peak = max(np.max(np.abs(left)), np.max(np.abs(right)), 1e-8)
    scale = min(.92 / peak, 1.0)
    stereo = np.stack((left * scale, right * scale), axis=1)
    pcm = np.round(np.clip(stereo, -1, 1) * 32767).astype("<i2")
    with wave.open(str(path), "wb") as wav:
        wav.setnchannels(2)
        wav.setsampwidth(2)
        wav.setframerate(sample_rate)
        wav.writeframes(pcm.tobytes())


def render(output: Path, poster: Path) -> None:
    output.parent.mkdir(parents=True, exist_ok=True)
    poster.parent.mkdir(parents=True, exist_ok=True)
    background = make_background()
    qr = make_qr()
    total_frames = int(FPS * DURATION)
    with tempfile.TemporaryDirectory(prefix="blauncher-trailer-") as tmp:
        audio_path = Path(tmp) / "soundtrack.wav"
        make_soundtrack(audio_path)
        writer = imageio_ffmpeg.write_frames(
            str(output), (WIDTH, HEIGHT), fps=FPS, codec="libx264",
            pix_fmt_in="rgb24", pix_fmt_out="yuv420p", quality=7.1,
            output_params=["-preset", "fast", "-movflags", "+faststart", "-b:a", "160k"],
            audio_path=str(audio_path), audio_codec="aac",
        )
        writer.send(None)
        try:
            for index in range(total_frames):
                writer.send(np.asarray(make_frame(background, qr, index / FPS), dtype=np.uint8))
                if index % (FPS * 4) == 0:
                    print(f"Rendered {index}/{total_frames} frames", flush=True)
        finally:
            writer.close()
    poster_frame = make_frame(background, qr, DURATION - .2)
    poster_frame.save(poster, "JPEG", quality=90, optimize=True, progressive=True)
    print(f"Trailer: {output} ({output.stat().st_size:,} bytes)")
    print(f"Poster:  {poster} ({poster.stat().st_size:,} bytes)")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=Path("download-site/trailer.mp4"))
    parser.add_argument("--poster", type=Path, default=Path("download-site/trailer-poster.jpg"))
    args = parser.parse_args()
    render(args.output, args.poster)


if __name__ == "__main__":
    main()
