import hashlib
import io
import json
from pathlib import Path
import tempfile
import unittest
import zipfile

from test_vs_binary_inspection import class_fixture
from verify_retained_mods import ROOT, accepts, inspect_archive, verify_bundle


def jar_blob(entries):
    out = io.BytesIO()
    with zipfile.ZipFile(out, 'w') as jar:
        for name, content in entries.items():
            jar.writestr(name, content)
    return out.getvalue()


class RetainedModTest(unittest.TestCase):
    def test_known_numeric_ranges_and_unknown_ranges_fail_closed(self):
        for version, requirement in [('47.4.2', '[47,)'), ('47.4.2', '[47.0.18,)'), ('1.20.1', '1.20.1'),
                                     ('1.20.1', '[1.20.1,)'), ('6.0.8', '[6.0.0,6.1.0)')]:
            self.assertTrue(accepts(version, requirement))
        self.assertFalse(accepts('47.4.2', '[48,)'))
        self.assertFalse(accepts('6.1.0', '[6.0.0,6.1.0)'))
        with self.assertRaises(ValueError):
            accepts('47.4.2', '${forge_version}')

    def test_recursive_class_screen_checks_nested_payloads(self):
        bad = jar_blob({'Bad.class': class_fixture(65)})
        with self.assertRaisesRegex(ValueError, 'Newer-than-Java-17'):
            inspect_archive(jar_blob({'Root.class': class_fixture(), 'META-INF/jars/bad.jar': bad}))
        good = inspect_archive(jar_blob({'Root.class': class_fixture(), 'META-INF/versions/21/Optional.class': class_fixture(65)}))
        self.assertEqual(good['java_class_major_counts'], {'61': 1})
        self.assertEqual(len(good['ignored_java18plus_multi_release_entries']), 1)

    def test_archive_limits_paths_and_malformed_classes_fail(self):
        for entries in [{'../escape.class': class_fixture()}, {'Broken.class': b'not a class'}]:
            with self.subTest(entries=list(entries)), self.assertRaises(ValueError):
                inspect_archive(jar_blob(entries))

    def bundle_fixture(self, directory):
        # Synthetic metadata/parser fixture only, not a real mod or executable physics implementation.
        meta = '''modLoader="javafml"
loaderVersion="[47,)"
[[mods]]
modId="fixture"
version="1-blauncher-prep.1"
[[dependencies.fixture]]
modId="minecraft"
mandatory=true
versionRange="1.20.1"
[[dependencies.fixture]]
modId="forge"
mandatory=true
versionRange="[47,)"
[[dependencies.fixture]]
modId="valkyrienskies"
mandatory=true
versionRange="[2.4,)"
'''
        blob = jar_blob({'META-INF/mods.toml': meta, 'Fixture.class': class_fixture()})
        path = directory / 'fixture.jar'
        path.write_bytes(blob)
        expected = {'file': path.name, 'sha256': hashlib.sha256(blob).hexdigest(), 'bytes': len(blob), 'version': '1-blauncher-prep.1'}
        (directory / 'source-build.json').write_text(json.dumps({'status': 'source_build_passed_not_android_verified', 'output': expected}))
        (directory / 'LICENSE.upstream').write_bytes((ROOT / 'third_party/mods/licenses/Apache-2.0.txt').read_bytes())
        providers = {'minecraft': '1.20.1', 'forge': '47.4.2', 'valkyrienskies': '2.4.11'}
        return path, {'expected': expected, 'mod_id': 'fixture'}, providers

    def test_original_preserved_and_no_runtime_or_activation_claim(self):
        with tempfile.TemporaryDirectory() as temp:
            path, spec, providers = self.bundle_fixture(Path(temp))
            original = path.read_bytes()
            report = verify_bundle(Path(temp), spec, providers)
            self.assertEqual(original, path.read_bytes())
            self.assertTrue(report['original_bytes_unchanged'])
            self.assertTrue(report['forge_47_4_2_declared_range_accepted'])
            self.assertFalse(report['android_verified'])
            self.assertFalse(report['runtime_linkage_verified'])
            self.assertFalse(report['activation_allowed'])

    def test_wrong_hash_or_receipt_never_treated_as_original(self):
        with tempfile.TemporaryDirectory() as temp:
            path, spec, providers = self.bundle_fixture(Path(temp))
            path.write_bytes(path.read_bytes() + b'changed')
            with self.assertRaisesRegex(ValueError, 'hash/size mismatch'):
                verify_bundle(Path(temp), spec, providers)

    def test_quarantine_manifest_never_substitutes_trackwork_or_activates(self):
        data = json.loads((ROOT / 'experimental/android-physics-testing/manifest.json').read_text())
        self.assertFalse(data['activation_allowed'])
        trackwork = data['mods']['trackwork']
        self.assertFalse(trackwork['retained_jar'])
        self.assertIsNone(trackwork['download_url'])
        self.assertEqual(trackwork['expected']['file'], 'trackwork-1.20.1-1.2.3-blauncher-prep.1.jar')
        self.assertFalse((ROOT / 'experimental/android-physics-testing/mods').exists())


if __name__ == '__main__':
    unittest.main()
