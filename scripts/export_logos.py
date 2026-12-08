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
    # Canonical selected mark; never regenerate the rejected lime pixel-B.
    shutil.copyfile(ROOT / 'brand/blauncher-logo.png', OUT / 'BLauncher-website-logo.png')
    names = ['BLauncher-APK-logo.png', 'BLauncher-website-logo.png', 'BLauncher-website-logo.svg']
    with zipfile.ZipFile(OUT / 'BLauncher-logos.zip', 'w', zipfile.ZIP_DEFLATED) as archive:
        for name in names:
            archive.write(OUT / name, name)
    for name in names + ['BLauncher-logos.zip']:
        print(name, (OUT / name).stat().st_size)


if __name__ == '__main__':
    main()
