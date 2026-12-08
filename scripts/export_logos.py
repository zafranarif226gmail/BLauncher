#!/usr/bin/env python3
"""Export existing BLauncher branding for direct release downloads; no site changes."""
from pathlib import Path
import shutil
import zipfile
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'promotional-media/logos'


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(ROOT / 'ZalithLauncher/src/main/res/drawable/ic_launcher_foreground_png.png', OUT / 'BLauncher-APK-logo.png')
    shutil.copyfile(ROOT / 'download-site/assets/logo.svg', OUT / 'BLauncher-website-logo.svg')
    # Rasterize the current SVG's simple rounded-square and pixel-B geometry.
    scale = 32
    image = Image.new('RGBA', (64 * scale, 64 * scale))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((0, 0, 64 * scale, 64 * scale), radius=17 * scale, fill='#baff65')
    points = [(19,15),(39,15),(39,22),(46,22),(46,35),(39,35),(39,40),(46,40),(46,50),(19,50)]
    draw.polygon([(x * scale, y * scale) for x, y in points], fill='#111810')
    for box in [(29,23,37,32),(29,40,37,43)]:
        draw.rectangle(tuple(v * scale for v in box), fill='#baff65')
    image.resize((1024,1024), Image.Resampling.LANCZOS).save(OUT / 'BLauncher-website-logo.png')
    names = ['BLauncher-APK-logo.png', 'BLauncher-website-logo.png', 'BLauncher-website-logo.svg']
    with zipfile.ZipFile(OUT / 'BLauncher-logos.zip', 'w', zipfile.ZIP_DEFLATED) as archive:
        for name in names:
            archive.write(OUT / name, name)
    for name in names + ['BLauncher-logos.zip']:
        print(name, (OUT / name).stat().st_size)


if __name__ == '__main__':
    main()
