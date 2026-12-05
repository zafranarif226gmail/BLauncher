"""Offline fixtures: never execute a mod or native library."""
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import build_requested_forge as requested
from test_retained_mods import jar_blob
from test_vs_binary_inspection import class_fixture


class RequestedForgeTest(unittest.TestCase):
    def fixture(self, root, *, native=b'fixture-native-not-executable', version=None, major=61):
        expected = b'fixture-native-not-executable'
        docs = root / 'docs'
        docs.mkdir(exist_ok=True)
        (docs / 'VS-ANDROID-AUDIT.json').write_text(json.dumps({'audit': {'published_artifact': {'native_files': [
            {'path': 'baseline.jar!/fixture.so', 'sha256': hashlib.sha256(expected).hexdigest()}]}}}))
        path = root / 'fixture.jar'
        version = version or '2.4.11-blauncher-prep.1-forge-rebuild'
        path.write_bytes(jar_blob({'META-INF/mods.toml': f'[[mods]]\nmodId="valkyrienskies"\nversion="{version}"\n',
                                   'org/valkyrienskies/mod/Fixture.class': class_fixture(major), 'fixture.so': native}))
        return path, {'class_prefix': 'org/valkyrienskies/mod/'}

    def test_verified_output_is_never_android_certified(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            jar, spec = self.fixture(root)
            original = jar.read_bytes()
            with patch.object(requested, 'ROOT', root):
                result = requested.inspect_vs_jar(jar, spec)
            self.assertFalse(result['android_compatible'])
            self.assertFalse(result['android_native_engine_built'])
            self.assertEqual(result['java_max_class_major'], 61)
            self.assertEqual(jar.read_bytes(), original)

    def test_substituted_native_and_official_identity_rejected(self):
        for kwargs, message in [({'native': b'changed'}, 'differs'), ({'version': '2.4.11'}, 'identity'),
                                 ({'major': 65}, 'Newer-than-Java-17')]:
            with self.subTest(kwargs=kwargs), tempfile.TemporaryDirectory() as temp:
                root = Path(temp)
                jar, spec = self.fixture(root, **kwargs)
                with patch.object(requested, 'ROOT', root), self.assertRaisesRegex(ValueError, message):
                    requested.inspect_vs_jar(jar, spec)

    def test_requested_versions_not_substituted_with_other_recipes(self):
        with patch.object(requested.builder, 'MANIFEST', requested.RECIPE):
            _, vs = requested.builder.load_spec('valkyrienskies')
            _, trackwork = requested.builder.load_spec('trackwork')
        self.assertEqual(vs['commit'], '9a09dd2609d482948f261a02c8103c1ba44ba5c1')
        self.assertEqual(trackwork['commit'], '3bae6dab3578d727fe77912189f4e4f11d7bf1a0')
        self.assertTrue(trackwork['properties']['mod_version'].startswith('1.2.3-'))
        self.assertIn('runner only', trackwork['distribution'])
        for spec in [vs, trackwork]:
            self.assertFalse(any('publish' in task.lower() for task in spec['tasks']))


if __name__ == '__main__':
    unittest.main()
