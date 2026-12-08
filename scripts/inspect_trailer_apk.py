#!/usr/bin/env python3
"""Inspect the exact published APK without installing it or pretending to run Android.
Hosted runner only: complete anonymous transfer, pinned SHA/size/CRC, binary manifest,
packaged fork artwork, intro video and four native ABIs. Writes public, nonsecret evidence.
"""
from pathlib import Path
import hashlib
import json
import struct
import tempfile
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'promotional-media'


def manifest_elements(data):
    strings = []
    offset = 8
    while offset < len(data):
        kind, header, size = struct.unpack_from('<HHI', data, offset)
        assert size >= header and size > 0 and offset + size <= len(data)
        if kind == 1:  # Android ResStringPool
            count, _, flags, start, _ = struct.unpack_from('<5I', data, offset + 8)
            utf8 = flags & 0x100
            def length(at, short=False):
                value = struct.unpack_from('<H' if short else '<B', data, at)[0]
                at += 2 if short else 1
                flag = 0x8000 if short else 0x80
                if value & flag:
                    extra = struct.unpack_from('<H' if short else '<B', data, at)[0]
                    value = ((value & (flag - 1)) << (16 if short else 8)) | extra
                    at += 2 if short else 1
                return value, at
            for index in range(count):
                entry = struct.unpack_from('<I', data, offset + header + index * 4)[0]
                at = offset + start + entry
                _, at = length(at, not utf8)
                if utf8:
                    count_bytes, at = length(at)
                    strings.append(data[at:at+count_bytes].decode('utf-8'))
                else:
                    # UTF-16 length above counts code units.
                    count_units, at = length(offset + start + entry, True)
                    strings.append(data[at:at+count_units*2].decode('utf-16le'))
        elif kind == 0x102:  # Android ResXMLTree_startElementExt
            _, name, attr_start, attr_size, count = struct.unpack_from('<IIHHH', data, offset + 16)
            values = {}
            for index in range(count):
                at = offset + 16 + attr_start + index * attr_size
                _, key, raw = struct.unpack_from('<III', data, at)
                dtype = data[at + 15]
                value = struct.unpack_from('<I', data, at + 16)[0]
                values[strings[key]] = strings[raw] if raw != 0xffffffff else (strings[value] if dtype == 3 else value)
            yield strings[name], values
        offset += size


def main():
    OUT.mkdir(exist_ok=True)
    release = json.loads((ROOT / 'download-site/release.json').read_text())
    assert release['apkUrl'].startswith('https://github.com/zafranarif226gmail/BLauncher/releases/download/') and release['apkUrl'].endswith('/BlauncherBeta_1.0.apk')
    with tempfile.NamedTemporaryFile(suffix='.apk') as temp:
        digest, size = hashlib.sha256(), 0
        request = urllib.request.Request(release['apkUrl'], headers={'User-Agent': 'BLauncher-trailer-inspection/1.0'})
        with urllib.request.urlopen(request, timeout=180) as response:
            assert response.status == 200
            while chunk := response.read(4 * 1024 * 1024):
                size += len(chunk)
                assert size <= release['size'], 'APK exceeds pinned size'
                digest.update(chunk)
                temp.write(chunk)
        temp.flush()
        assert size == release['size'] and digest.hexdigest() == release['sha256']
        with zipfile.ZipFile(temp.name) as apk:
            assert apk.testzip() is None
            elements = list(manifest_elements(apk.read('AndroidManifest.xml')))
            manifest = next(attrs for tag, attrs in elements if tag == 'manifest')
            sdk = next(attrs for tag, attrs in elements if tag == 'uses-sdk')
            main_activity = next(attrs for tag, attrs in elements if tag == 'activity' and attrs.get('name', '').endswith('.MainActivity'))
            assert manifest['package'] == 'com.movtery.zalithlauncher.v2.debug'
            assert int(manifest['versionCode']) == release.get('versionCode',200077), manifest
            assert manifest['versionName'] == release['version'] + '-debug', manifest
            assert int(sdk['minSdkVersion']) == 26, sdk
            assert main_activity['screenOrientation'] in (6, 'sensorLandscape')
            artwork = ROOT / 'ZalithLauncher/src/main/res/drawable/ic_launcher_foreground.png'
            icon_hash = hashlib.sha256(artwork.read_bytes()).hexdigest()
            candidates = [name for name in apk.namelist() if name.startswith('res/') and name.endswith('/ic_launcher_foreground.png')]
            assert candidates, 'Packaged BLauncher artwork missing'
            from PIL import Image
            from io import BytesIO
            expected_pixels = Image.open(artwork).convert('RGBA').tobytes()
            matched_art = next((name for name in candidates if Image.open(BytesIO(apk.read(name))).convert('RGBA').tobytes() == expected_pixels), None)
            assert matched_art, 'Packaged artwork pixels differ from the source'
            packaged_icon_hash = hashlib.sha256(apk.read(matched_art)).hexdigest()
            intros = {}
            for video in ('blauncher.mp4', 'curseforge.mp4', 'modrinth.mp4'):
                payload = apk.read('assets/intro/' + video)
                expected = ROOT / 'ZalithLauncher/src/main/assets/intro' / video
                assert hashlib.sha256(payload).digest() == hashlib.sha256(expected.read_bytes()).digest()
                intros[video] = hashlib.sha256(payload).hexdigest()
            abis = ['arm64-v8a', 'armeabi-v7a', 'x86', 'x86_64']
            for abi in abis:
                for library in ('libblauncher_core.so', 'libpetlib.so'):
                    assert apk.read(f'lib/{abi}/{library}').startswith(b'\x7fELF')
    report = {'result': 'passed', 'inspection': 'static inspection of full published APK; no emulator/device execution',
              'url': release['apkUrl'], 'bytes': size, 'sha256': digest.hexdigest(),
              'package': manifest['package'], 'versionCode': manifest['versionCode'], 'versionName': manifest['versionName'],
              'minSdk': sdk['minSdkVersion'], 'mainOrientation': 'sensorLandscape',
              'sourceArtworkSha256': icon_hash, 'packagedArtworkSha256': packaged_icon_hash,
              'artworkDecodedPixelsMatch': True, 'introVideos': intros, 'nativeAbis': abis,
              'trailerRepresentation': 'illustrated landscape UI informed by source and verified packaged artwork, not screen recording',
              'sourceFlow': ['recovery guard before normal MMKV initialization', 'optional startup/provider intros',
                             'home version cards and account/launch action menu', 'manual mod/provider search',
                             'Other settings: device protection, creator credit, Backup, FPS controls and themes'],
              'noClaims': ['phone testing', 'measured gameplay FPS', 'guaranteed speed boost', 'completed Rust rewrite']}
    (OUT / 'apk-trailer-inspection.json').write_text(json.dumps(report, indent=2) + '\n')
    print('::notice title=Published APK inspected::Exact APK size/SHA/CRC, binary manifest, landscape activity, BLauncher artwork, three intros and four native ABIs passed. No app/device execution claimed.')
    print(json.dumps(report, indent=2))


if __name__ == '__main__':
    try:
        main()
    except Exception:
        import traceback
        detail = traceback.format_exc()[-3500:]
        print('::error title=Published APK inspection::' + detail.replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A'), flush=True)
        raise
