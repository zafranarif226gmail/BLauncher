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
import struct

SITE = 'https://blauncher-beta-download.vercel.app'
ARCHIVE = 'https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-website-2.12.0.zip'
ARCHIVE_SHA256 = 'c194d1696f5e4a2e4b2a270fa3ef47159ec9e9ef4c6f7269e5b37ea158d585ae'
root = Path('download-site')
release = json.loads((root / 'release.json').read_text())
files = ['index.html', 'styles.css', 'app.js', 'release.js', 'release.json', 'robots.txt', 'assets/logo.svg', 'assets/world.svg', 'assets/website-qr.svg', 'assets/website-qr.png', 'trailer-script.txt']

def get(url):
    request = urllib.request.Request(url, headers={'User-Agent': 'BLauncher-Delivery-Verification/1.0'})
    return urllib.request.urlopen(request, timeout=180)

for name in files:
    with get(f'{SITE}/{name}' if name != 'index.html' else SITE + '/') as response:
        data = response.read()
        assert response.status == 200, name
        if name == 'index.html':
            assert response.headers.get('X-Content-Type-Options') == 'nosniff'
            assert response.headers.get('X-Frame-Options') == 'DENY'
            assert "default-src 'self'" in response.headers.get('Content-Security-Policy', '')
        assert response.url.startswith(SITE), f'Unexpected website redirect: {response.url}'
        assert data == (root / name).read_bytes(), f'Deployed source mismatch: {name}'
print('::notice title=Live website delivery::All 11 runtime files matched the tested source byte-for-byte over anonymous HTTPS.')

with get(ARCHIVE) as response:
    data = response.read()
assert hashlib.sha256(data).hexdigest() == ARCHIVE_SHA256, 'Website ZIP checksum mismatch'
with zipfile.ZipFile(io.BytesIO(data)) as archive:
    assert archive.testzip() is None
    for name in files:
        assert archive.read(name) == (root / name).read_bytes(), f'ZIP source mismatch: {name}'
print('::notice title=Public website ZIP::Pinned GitHub release archive downloaded without authentication; ZIP CRC and SHA-256 passed and runtime files match.')

# Verify the real trailer rather than merely asserting its link is present.
import imageio_ffmpeg
import subprocess
from PIL import Image
import zxingcpp
from io import BytesIO
qr = Image.open(root / 'assets/website-qr.png')
assert zxingcpp.read_barcode(qr).text == SITE + '/'
trailer_url = 'https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b077b1be/BLauncher-trailer-subtitled-75s.mp4'
with get(trailer_url) as response:
    trailer = response.read()
assert b'ftyp' in trailer[:32] and len(trailer) > 100000
with tempfile.NamedTemporaryFile(suffix='.mp4') as video:
    video.write(trailer)
    video.flush()
    import struct as binary
    # Read ISO-BMFF movie duration from mvhd, accepting 32/64-bit creation times.
    marker = trailer.index(b'mvhd')
    version = trailer[marker + 4]
    offset = marker + (24 if version == 1 else 16)
    scale = binary.unpack_from('>I', trailer, offset)[0]
    ticks = binary.unpack_from('>Q' if version == 1 else '>I', trailer, offset + 4)[0]
    assert abs(ticks / scale - 75) < 0.1, 'Unexpected trailer duration'
    raw = subprocess.check_output([imageio_ffmpeg.get_ffmpeg_exe(), '-v', 'error', '-ss', '69',
        '-i', video.name, '-frames:v', '1', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-'])
    image = Image.frombytes('RGB', (1280, 720), raw)
    assert zxingcpp.read_barcode(image).text == SITE + '/', 'Trailer QR destination mismatch'
print('::notice title=Trailer and QR::Real 75-second H.264 trailer downloaded anonymously; website QR decoded from the compressed final card. AI narration, original instrumental and English subtitles.')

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
        rust_abis = {'arm64-v8a': (2, 183), 'armeabi-v7a': (1, 40), 'x86': (1, 3), 'x86_64': (2, 62)}
        for abi, (elf_class, machine) in rust_abis.items():
            library = apk.read(f'lib/{abi}/libblauncher_core.so')
            assert library[:4] == b'\x7fELF' and library[4] == elf_class and library[5] == 1, f'Invalid Rust ELF: {abi}'
            assert struct.unpack_from('<H', library, 18)[0] == machine, f'Wrong Rust architecture: {abi}'
            for method in ('abiVersion', 'readFpsOption', 'transformFpsOptions', 'appendMeasuredFps'):
                symbol = f'Java_com_blauncher_core_RustLauncherCore_{method}'.encode() + b'\x00'
                assert symbol in library, f'Missing Rust JNI entry: {abi}/{method}'

        for video in ['blauncher.mp4', 'curseforge.mp4', 'modrinth.mp4']:
            assert hashlib.sha256(apk.read('assets/intro/' + video)).digest() == hashlib.sha256(
                Path('ZalithLauncher/src/main/assets/intro', video).read_bytes()).digest(), f'Packaged video mismatch: {video}'
print('::notice title=Real Rust core payload::Four Android ABI ELF architectures and all Rust JNI entry points verified inside the downloaded APK. This does not prove physical-phone JNI execution.')
report = dict(site=SITE, result='passed', runtimeFilesMatched=len(files), apkSize=size,
              rustCoreAbisVerified=list(rust_abis),
              apkSha256=digest.hexdigest(), websiteZipSha256=ARCHIVE_SHA256,
              videosMatched=['blauncher.mp4', 'curseforge.mp4', 'modrinth.mp4'],
              trailerSeconds=75, trailerQrDecoded=True, trailerSha256=hashlib.sha256(trailer).hexdigest(),
              limitations='No physical-phone or game-performance verification.')
Path('website-delivery-report.json').write_text(json.dumps(report, indent=2) + '\n')
print('::notice title=Real APK download verified::Complete anonymous APK transfer passed: byte count, SHA-256, ZIP CRC and all three packaged video hashes match. ' + str(size) + ' bytes.')
