"""Materialize pinned upstream Android runtime inputs in a BUILD CHECKOUT, never game data.
Large upstream binaries stay out of this fork's patchset. Gradle rejects unstaged/changed bytes.
"""
import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import re
import tempfile
import time
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parents[2]
MANIFEST = ROOT / 'third_party/zalith/upstream-2.9.2-assets.json'
COMMIT = 'ea0a8a64cc2127be605c49117eeb33fbaaf9a49b'


def validate(data):
    if data.get('repository') != 'ZalithLauncher/ZalithLauncher2' or data.get('commit') != COMMIT:
        raise ValueError('Unexpected upstream binary provenance')
    seen = set()
    for row in data['assets']:
        path = row['path']
        safe = (path in ('ZalithLauncher/libs/SDL-release.aar', 'ZalithLauncher/libs/lwjgl-3.4.1-natives-release.aar') or
                re.fullmatch(r'ZalithLauncher/src/main/assets/app_runtime/lwjgl/3\.(?:3\.3|4\.1)/lwjgl-[\d.]+-merged-modules\.jar', path) or
                re.fullmatch(r'ZalithLauncher/src/main/assets/runtimes/jre-(?:8|17|21|25)/(?:universal|bin-(?:arm|arm64|x86|x86_64))\.tar\.xz', path))
        if not safe or path in seen or not 0 < row['bytes'] <= 64 * 1024 * 1024:
            raise ValueError('Unsafe/duplicate/oversized upstream asset')
        if not isinstance(row['sha256'], str) or not re.fullmatch('[a-f0-9]{64}', row['sha256']):
            raise ValueError('Invalid target asset digest')
        previous = row['previous_sha256']
        if previous is not None and not re.fullmatch('[a-f0-9]{64}', previous):
            raise ValueError('Invalid previous asset digest')
        seen.add(path)
    if not seen:
        raise ValueError('Empty asset manifest')
    return data


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def materialize(row, *, root=ROOT, download=False, token=None, opener=urllib.request.urlopen):
    root = root.resolve()
    path = root / row['path']
    if not path.resolve().is_relative_to(root) or any(p.is_symlink() for p in (path, *path.parents) if p != root):
        raise ValueError('Symlink/unsafe asset destination')
    actual = digest(path) if path.is_file() else None
    if actual == row['sha256'] and path.stat().st_size == row['bytes']:
        return
    if not download:
        raise ValueError('Stage pinned upstream assets first: python3 .github/scripts/prepare_zalith_assets.py --download')
    if path.exists() and actual != row['previous_sha256']:
        raise ValueError('Refusing to overwrite an unknown locally modified asset: ' + row['path'])
    path.parent.mkdir(parents=True, exist_ok=True)
    url = ('https://api.github.com/repos/ZalithLauncher/ZalithLauncher2/contents/' +
           urllib.parse.quote(row['path'], safe='/') + '?ref=' + COMMIT)
    headers = {'Accept': 'application/vnd.github.raw+json', 'User-Agent': 'BLauncher-upstream-build-inputs'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    request = urllib.request.Request(url, headers=headers)
    for attempt in range(3):
        temp = None
        try:
            with tempfile.NamedTemporaryFile(dir=path.parent, prefix='.upstream-', delete=False) as output:
                temp = Path(output.name)
                with opener(request, timeout=120) as response:
                    count = 0
                    while chunk := response.read(1024 * 1024):
                        count += len(chunk)
                        if count > row['bytes']:
                            raise ValueError('Upstream asset exceeded pinned size')
                        output.write(chunk)
            if temp.stat().st_size != row['bytes'] or digest(temp) != row['sha256']:
                raise ValueError('Upstream asset hash/size mismatch')
            os.replace(temp, path)
            print('Verified upstream asset: ' + row['path'])
            return
        except (OSError, ValueError):
            if temp is not None:
                temp.unlink(missing_ok=True)
            if attempt == 2:
                raise
            time.sleep(attempt + 1)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--download', action='store_true', help='Explicitly update build-checkout assets; never run against game instances')
    args = parser.parse_args()
    data = validate(json.loads(MANIFEST.read_text()))
    token = os.environ.get('GH_TOKEN') if args.download else None
    with ThreadPoolExecutor(max_workers=4) as pool:
        list(pool.map(lambda row: materialize(row, download=args.download, token=token), data['assets']))
    print(f"All {len(data['assets'])} upstream 2.9.2 binary inputs match pinned size/SHA256; no game installation modified.")


if __name__ == '__main__':
    main()
