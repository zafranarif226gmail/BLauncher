"""Synthetic ZIP marker fixtures only, not APK, DEX or Android runtime execution."""
from pathlib import Path
import tempfile
import unittest
import zipfile

from verify_no_wow import verify_apk


class RemovedSetupTest(unittest.TestCase):
    def fixture(self, root, dex=b'synthetic clean marker fixture', resources=b'synthetic resources fixture'):
        path = Path(root) / 'fixture.apk'
        with zipfile.ZipFile(path, 'w') as archive:
            if dex is not None:
                archive.writestr('classes.dex', dex)
            archive.writestr('resources.arsc', resources)
        return path

    def test_clean_fixture_is_unchanged(self):
        with tempfile.TemporaryDirectory() as root:
            path = self.fixture(root)
            before = path.read_bytes()
            verify_apk(path)
            self.assertEqual(before, path.read_bytes())

    def test_stale_compiled_setup_classes_are_rejected(self):
        for marker in (b'Lcom/movtery/zalithlauncher/game/download/wow/WowInstaller;', b'WowInstallButtonKt'):
            with self.subTest(marker=marker), tempfile.TemporaryDirectory() as root:
                with self.assertRaisesRegex(AssertionError, 'bytecode remains'):
                    verify_apk(self.fixture(root, dex=marker))

    def test_missing_dex_or_stale_resource_names_are_rejected(self):
        with tempfile.TemporaryDirectory() as root:
            with self.assertRaisesRegex(AssertionError, 'no classes DEX'):
                verify_apk(self.fixture(root, dex=None))
            for resource in (b'wow_title', 'wow_warning'.encode('utf-16-le')):
                with self.subTest(resource=resource), self.assertRaisesRegex(AssertionError, 'resource remains'):
                    verify_apk(self.fixture(root, resources=resource))


if __name__ == '__main__':
    unittest.main()
