"""Offline regression tests. All credential strings here are fake fixtures."""
import contextlib
import importlib.util
import io
import json
import os
import tempfile
import unittest
import urllib.error
from pathlib import Path
from unittest.mock import Mock, patch

spec = importlib.util.spec_from_file_location('cf_probe', Path(__file__).with_name('check_curseforge_access.py'))
probe = importlib.util.module_from_spec(spec)
spec.loader.exec_module(probe)


class Response(io.BytesIO):
    def getcode(self):
        return 200


class AccessProbeTest(unittest.TestCase):
    def test_authorized_and_bounded_response_validation(self):
        opener = Mock()
        opener.open.return_value = Response(b'{"data": []}')
        self.assertEqual('authorized', probe.check_access('fake-unit-test-key', opener)[0])
        request = opener.open.call_args.args[0]
        self.assertEqual(probe.ENDPOINT, request.full_url)
        opener.open.return_value = Response(b'{"other": []}')
        self.assertEqual('network-or-response-error', probe.check_access('fake-unit-test-key', opener)[0])
        opener.open.return_value = Response(b'x' * (1024 * 1024 + 1))
        self.assertEqual('network-or-response-error', probe.check_access('fake-unit-test-key', opener)[0])

    def test_missing_and_invalid_keys_do_not_make_requests(self):
        opener = Mock()
        self.assertEqual('missing-key', probe.check_access('', opener)[0])
        self.assertEqual('invalid-key-format', probe.check_access('fake\nfixture', opener)[0])
        self.assertEqual('invalid-key-format', probe.check_access('x' * 4097, opener)[0])
        opener.open.assert_not_called()

    def test_rejection_rate_limit_network_and_redirect_are_sanitized(self):
        for code, expected in ((401, 'rejected'), (403, 'rejected'), (429, 'service-error'), (302, 'service-error')):
            opener = Mock()
            opener.open.side_effect = urllib.error.HTTPError(probe.ENDPOINT, code, 'fake-sensitive-error', {}, None)
            status, message = probe.check_access('fake-unit-test-key', opener)
            self.assertEqual(expected, status)
            self.assertNotIn('fake-unit-test-key', message)
            self.assertNotIn('fake-sensitive-error', message)
        opener = Mock()
        opener.open.side_effect = RuntimeError('fake-sensitive-error')
        self.assertNotIn('fake-sensitive-error', probe.check_access('fake-unit-test-key', opener)[1])
        self.assertIsNone(probe.NoRedirect().redirect_request(None, None, 302, '', {}, 'https://example.invalid'))

    def test_required_gate_blocks_release_but_optional_build_is_retained(self):
        old = os.getcwd()
        with tempfile.TemporaryDirectory() as temp:
            try:
                os.chdir(temp)
                for status, required, expected in (('rejected', 'true', 1), ('missing-key', 'true', 1), ('authorized', 'true', 0), ('missing-key', 'false', 0)):
                    output = io.StringIO()
                    with patch.dict(os.environ, {'REQUIRE_CURSEFORGE_ACCESS': required, 'GITHUB_STEP_SUMMARY': str(Path(temp) / 'summary.md')}, clear=True), patch.object(probe, 'check_access', return_value=(status, 'Safe fixture status')), contextlib.redirect_stdout(output):
                        self.assertEqual(expected, probe.main())
                    self.assertEqual(status, json.loads(Path('curseforge-access-report.json').read_text())['status'])
                    self.assertNotIn('fake-unit-test-key', output.getvalue())
            finally:
                os.chdir(old)


if __name__ == '__main__':
    unittest.main()
