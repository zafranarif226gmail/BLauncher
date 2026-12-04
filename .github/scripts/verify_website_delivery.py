"""Anonymous end-to-end transport checks, run on the hosted CI runner.
Never treats an HTML error/login page as a successful APK/ZIP download.
"""
import hashlib
import json
from pathlib import Path
import tempfile
import urllib.request
import zipfile
import io

SITE = 'https://blauncher-beta-download.vercel.app'
ARCHIVE = 'https://www.dropbox.com/scl/fi/5kvb9rvzfxthszt1y6gpu/BLauncher-website-2.10.7.zip?rlkey=d7nq8qshj72i2ypplowrpcacf&dl=1'
ARCHIVE_SHA256 = 'b62747c3be02efb245740911f86fb539d5ceb8f0a805e788756edce1c0a5d02c'
root = Path('download-site')
release = json.loads((root / 'release.json').read_text())
files = ['index.html', 'styles.css', 'app.js', 'release.js', 'release.json', 'robots.txt', 'assets/logo.svg', 'assets/world.svg']

def get(url):
    request = urllib.request.Request(url, headers={'User-Agent': 'BLauncher-Delivery-Verification/1.0'})
    return urllib.request.urlopen(request, timeout=180)

for name in files:
    with get(f'{SITE}/{name}' if name != 'index.html' else SITE + '/') as response:
        data = response.read()
        assert response.status == 200, name
        assert response.url.startswith(SITE), f'Unexpected website redirect: {response.url}'
        assert data == (root / name).read_bytes(), f'Deployed source mismatch: {name}'
print('::notice title=Live website delivery::All 8 runtime files matched the tested source byte-for-byte over anonymous HTTPS.')

with get(ARCHIVE) as response:
    data = response.read()
assert hashlib.sha256(data).hexdigest() == ARCHIVE_SHA256, 'Website ZIP checksum mismatch'
with zipfile.ZipFile(io.BytesIO(data)) as archive:
    assert archive.testzip() is None
    for name in files:
        assert archive.read(name) == (root / name).read_bytes(), f'ZIP source mismatch: {name}'
print('::notice title=Public website ZIP::Dropbox direct link downloaded without authentication; ZIP CRC and SHA-256 passed and runtime files match.')

with tempfile.NamedTemporaryFile(suffix='.apk') as temp:
    digest = hashlib.sha256()
    size = 0
    with get(release['apkUrl']) as response:
        assert response.status == 200
        first = response.read(1024 * 1024)
        assert first.startswith(b'PK'), 'Not an APK ZIP container'
        temp.write(first)
        digest.update(first)
        size += len(first)
        while chunk := response.read(4 * 1024 * 1024):
            temp.write(chunk)
            digest.update(chunk)
            size += len(chunk)
    temp.flush()
    assert size == release['size'], f'APK size mismatch: {size}'
    assert digest.hexdigest() == release['sha256'], 'APK SHA-256 mismatch'
    with zipfile.ZipFile(temp.name) as apk:
        assert apk.testzip() is None, 'APK CRC failure'
        for video in ['blauncher.mp4', 'curseforge.mp4', 'modrinth.mp4']:
            assert hashlib.sha256(apk.read('assets/intro/' + video)).digest() == hashlib.sha256(
                Path('ZalithLauncher/src/main/assets/intro', video).read_bytes()).digest(), f'Packaged video mismatch: {video}'
report = dict(site=SITE, result='passed', runtimeFilesMatched=len(files), apkSize=size,
              apkSha256=digest.hexdigest(), websiteZipSha256=ARCHIVE_SHA256,
              videosMatched=['blauncher.mp4', 'curseforge.mp4', 'modrinth.mp4'],
              limitations='No physical-phone or game-performance verification.')
Path('website-delivery-report.json').write_text(json.dumps(report, indent=2) + '\n')
print('::notice title=Real APK download verified::Complete anonymous APK transfer passed: byte count, SHA-256, ZIP CRC and all three packaged video hashes match. ' + str(size) + ' bytes.')
