"""Synthetic binary Android manifest parser fixtures; never executes an APK."""
import importlib.util
from pathlib import Path
import struct
import unittest

source = Path(__file__).resolve().parents[2] / 'scripts/inspect_trailer_apk.py'
spec = importlib.util.spec_from_file_location('inspect_trailer_apk', source)
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


def fixture(utf8):
    strings = ['manifest', 'package', 'com.example.test', 'versionCode', 'activity', 'name', '.MainActivity', 'screenOrientation']
    entries, offsets = bytearray(), []
    for text in strings:
        offsets.append(len(entries))
        encoded = text.encode('utf-8' if utf8 else 'utf-16le')
        entries += (bytes([len(text), len(encoded)]) + encoded + b'\0') if utf8 else struct.pack('<H', len(text)) + encoded + b'\0\0'
    start = 28 + 4 * len(strings)
    pool = struct.pack('<HHI5I', 1, 28, start+len(entries), len(strings), 0, 0x100 if utf8 else 0, start, 0)
    pool += struct.pack('<' + 'I'*len(offsets), *offsets) + entries
    def element(name, attrs):
        body = struct.pack('<IIHHHHHH', 0xffffffff, name, 20, 20, len(attrs), 0, 0, 0)
        for key, kind, value in attrs:
            body += struct.pack('<IIIHBBI', 0xffffffff, key, value if kind==3 else 0xffffffff, 8, 0, kind, value)
        return struct.pack('<HHIII', 0x102, 16, 16+len(body), 1, 0xffffffff) + body
    body = pool + element(0, [(1,3,2),(3,0x10,200077)]) + element(4,[(5,3,6),(7,0x10,6)])
    return struct.pack('<HHI', 3, 8, 8+len(body)) + body


class ManifestTest(unittest.TestCase):
    def test_utf8_strings_and_integer_attributes(self):
        self.check_fixture(True)

    def test_utf16_strings_and_integer_attributes(self):
        self.check_fixture(False)

    def check_fixture(self, utf8):
        manifest, activity = list(module.manifest_elements(fixture(utf8)))
        self.assertEqual(manifest, ('manifest', {'package':'com.example.test','versionCode':200077}))
        self.assertEqual(activity, ('activity', {'name':'.MainActivity','screenOrientation':6}))

    def test_zero_sized_chunk_is_rejected_not_looped(self):
        with self.assertRaises(AssertionError):
            list(module.manifest_elements(struct.pack('<HHIHHI',3,8,16,1,8,0)))


if __name__ == '__main__':
    unittest.main()
