"""Offline synthetic input fixtures: no real AAR/JRE execution or network requests."""
import copy
import hashlib
import io
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import prepare_zalith_assets as assets


class UpstreamAssetsTest(unittest.TestCase):
    def row(self):
        return {'path': 'ZalithLauncher/libs/SDL-release.aar', 'bytes': 11,
                'sha256': hashlib.sha256(b'new fixture').hexdigest(),
                'previous_sha256': hashlib.sha256(b'old fixture').hexdigest()}

    def test_pins_are_fixed_and_paths_digests_duplicates_rejected(self):
        data = {'repository': 'ZalithLauncher/ZalithLauncher2', 'commit': assets.COMMIT, 'assets': [self.row()]}
        assets.validate(data)
        for edit in ('path', 'digest', 'duplicate', 'commit'):
            bad = copy.deepcopy(data)
            if edit == 'path': bad['assets'][0]['path'] = '../../outside'
            if edit == 'digest': bad['assets'][0]['sha256'] = None
            if edit == 'duplicate': bad['assets'].append(self.row())
            if edit == 'commit': bad['commit'] = 'main'
            with self.subTest(edit=edit), self.assertRaises(ValueError):
                assets.validate(bad)
        assets.validate(json.loads(assets.MANIFEST.read_text()))

    def test_download_matches_exact_hash_before_atomic_replacement(self):
        with tempfile.TemporaryDirectory() as root:
            root = Path(root)
            row = self.row()
            path = root / row['path']
            path.parent.mkdir(parents=True)
            path.write_bytes(b'old fixture')
            requests = []
            def opener(request, timeout):
                requests.append(request.full_url)
                return io.BytesIO(b'new fixture')
            assets.materialize(row, root=root, download=True, opener=opener)
            self.assertEqual(path.read_bytes(), b'new fixture')
            self.assertIn('api.github.com/repos/ZalithLauncher/ZalithLauncher2/contents/', requests[0])
            self.assertTrue(requests[0].endswith('ref=' + assets.COMMIT))
            assets.materialize(row, root=root, opener=lambda *a, **k: self.fail('Unnecessary network'))

    def test_bad_download_or_unknown_local_modification_never_overwrites_original(self):
        with tempfile.TemporaryDirectory() as root, patch.object(assets.time, 'sleep'):
            root = Path(root)
            row = self.row()
            path = root / row['path']
            path.parent.mkdir(parents=True)
            path.write_bytes(b'old fixture')
            with self.assertRaisesRegex(ValueError, 'hash/size mismatch'):
                assets.materialize(row, root=root, download=True, opener=lambda *a, **k: io.BytesIO(b'bad fixture'))
            self.assertEqual(path.read_bytes(), b'old fixture')
            self.assertFalse(list(path.parent.glob('.upstream-*')))
            path.write_bytes(b'user edited asset')
            with self.assertRaisesRegex(ValueError, 'unknown locally modified'):
                assets.materialize(row, root=root, download=True, opener=lambda *a, **k: self.fail('Unexpected network'))
            self.assertEqual(path.read_bytes(), b'user edited asset')

    def test_check_mode_and_symlinks_never_write(self):
        with tempfile.TemporaryDirectory() as root, tempfile.TemporaryDirectory() as outside:
            root = Path(root)
            row = self.row()
            with self.assertRaisesRegex(ValueError, 'Stage pinned'):
                assets.materialize(row, root=root)
            self.assertFalse((root / row['path']).exists())
            (root / 'ZalithLauncher').symlink_to(outside, target_is_directory=True)
            with self.assertRaisesRegex(ValueError, 'Symlink/unsafe'):
                assets.materialize(row, root=root, download=True)
            self.assertFalse(list(Path(outside).iterdir()))


if __name__ == '__main__':
    unittest.main()
