#!/usr/bin/env python3
"""Package only the intentional website source/delivery files, with reproducible ZIP metadata."""
from pathlib import Path
import hashlib
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SITE = ROOT / 'download-site'
OUTPUT = ROOT / 'promotional-media/BLauncher-website-2.12.0.zip'
RUNTIME = ['index.html', 'styles.css', 'app.js', 'release.js', 'release.json', 'robots.txt',
           'assets/logo.svg', 'assets/world.svg', 'assets/website-qr.svg', 'assets/website-qr.png',
           'trailer-script.txt']
SOURCES = ['LICENSE', 'README.md', 'VERIFICATION.md', 'vercel.json', 'package.json',
           'package-lock.json', 'tests/site.test.cjs', '.vercelignore']


def main():
    OUTPUT.parent.mkdir(exist_ok=True)
    with zipfile.ZipFile(OUTPUT, 'w', compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for name in sorted(RUNTIME + SOURCES):
            item = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
            item.compress_type = zipfile.ZIP_DEFLATED
            item.external_attr = 0o100644 << 16
            archive.writestr(item, (SITE / name).read_bytes(), compresslevel=9)
    print(f'{hashlib.sha256(OUTPUT.read_bytes()).hexdigest()}  {OUTPUT.name}')


if __name__ == '__main__':
    main()
