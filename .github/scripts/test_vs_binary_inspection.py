import importlib.util
from pathlib import Path
import struct
import sys
import unittest

sys.path.insert(0, str(Path(__file__).parent))
from vs_binary_inspection import inspect_class, inspect_readelf, jni_mangle
from emit_vs_audit_evidence import chunks
from collect_vs_audit import decode_evidence


def u2(number):
    return struct.pack(">H", number)


def class_fixture(major=61):
    # Minimal synthetic parser fixture, not an actual rebuilt class or executable native code.
    values = ["org/test/Krunch", "step", "(J[D)V", "(I)V"]
    pool = b"".join(b"\x01" + u2(len(value)) + value.encode() for value in values)
    pool += b"\x07" + u2(1)
    header = b"\xca\xfe\xba\xbe" + u2(0) + u2(major) + u2(6) + pool
    body = u2(0x21) + u2(5) + u2(0) + u2(0) + u2(0)
    methods = u2(2)
    for descriptor in (3, 4):
        methods += u2(0x109) + u2(2) + u2(descriptor) + u2(0)
    return header + body + methods + u2(0)


class VsInspectionTest(unittest.TestCase):
    def test_native_methods_keep_exact_descriptors_and_jni_names(self):
        result = inspect_class(class_fixture())
        self.assertEqual(result["class"], "org/test/Krunch")
        self.assertEqual(result["major"], 61)
        self.assertEqual([m["descriptor"] for m in result["native_methods"]], ["(J[D)V", "(I)V"])
        self.assertTrue(all(m["overloaded"] and m["static"] for m in result["native_methods"]))
        self.assertEqual(result["native_methods"][0]["jni_long_name"], "Java_org_test_Krunch_step__J_3D")

    def test_jni_mangling_handles_array_class_underscore_and_unicode(self):
        self.assertEqual(jni_mangle("[Lorg/a_b;"), "_3Lorg_a_1b_2")
        self.assertEqual(jni_mangle("é"), "_000e9")
        self.assertEqual(jni_mangle("😀"), "_0d83d_0de00")

    def test_malformed_class_fails_instead_of_inventing_signatures(self):
        for data in (b"", b"not a class", class_fixture()[:-1], class_fixture() + b"junk"):
            with self.subTest(size=len(data)), self.assertRaises((ValueError, IndexError, TypeError)):
                inspect_class(data)

    def test_desktop_elf_dependency_and_wrong_arch_are_blockers(self):
        text = """Class: ELF64
Type: DYN (Shared object file)
Machine: Advanced Micro Devices X86-64
0x1 (NEEDED) Shared library: [libc.so.6]
Version needs section: GLIBC_2.17
1: 00001 12 FUNC GLOBAL DEFAULT 12 Java_org_test_Krunch_step
2: 00000 0 FUNC GLOBAL DEFAULT UND Java_not_an_export
"""
        result = inspect_readelf(text)
        self.assertIn("Not AArch64", result["static_blockers"])
        self.assertIn("Desktop glibc/GNU runtime dependency", result["static_blockers"])
        self.assertEqual(result["needed"], ["libc.so.6"])
        self.assertEqual(result["jni_exports"], ["Java_org_test_Krunch_step"])
        self.assertFalse(result["jni_runtime_verified"])

    def test_android_note_never_certifies_provenance_or_runtime(self):
        text = """Class: ELF64
Type: DYN (Shared object file)
Machine: AArch64
0x1 (NEEDED) Shared library: [libc.so]
.note.android.ident Android
"""
        result = inspect_readelf(text)
        self.assertTrue(result["static_architecture_and_glibc_checks_passed"])
        self.assertFalse(result["android_provenance_verified"])
        self.assertFalse(result["jni_runtime_verified"])
        self.assertIn("Not ELF64", inspect_readelf(".note.android.ident")["static_blockers"])

    def test_report_transport_roundtrips_data_but_refuses_release_claims(self):
        import base64
        import json
        import zlib
        data = json.dumps({"android_release_ready": False, "android_native_built": False, "evidence": "data"}).encode()
        parts = chunks(data)
        self.assertEqual(zlib.decompress(base64.b64decode("".join(parts))), data)
        annotations = [{"title": f"VS audit evidence {i + 1:02d} of {len(parts):02d}", "message": part} for i, part in enumerate(parts)]
        self.assertEqual(decode_evidence(annotations)[0], data)
        with self.assertRaises(ValueError):
            decode_evidence([])
        with self.assertRaises(ValueError):
            decode_evidence(annotations + annotations)
        with self.assertRaises(ValueError):
            chunks(b'{"android_release_ready":true,"android_native_built":false}')

    def test_audit_target_cannot_be_mistaken_for_a_release_manifest(self):
        import json
        root = Path(__file__).resolve().parents[2]
        data = json.loads((root / "third_party/valkyrien-android/audit-target.json").read_text())
        self.assertFalse(data["android_release_authorized"])
        self.assertEqual(data["target"]["minimum_android_api"], 30)
        self.assertEqual(data["target"]["abi"], "arm64-v8a")
        self.assertEqual(len(data["source_commit"]), 40)
        workflow = (root / ".github/workflows/vs-android-audit.yml").read_text()
        self.assertNotIn("gh release", workflow)
        self.assertNotIn("secrets.", workflow)
        self.assertNotIn("contents: write", workflow)


if __name__ == "__main__":
    unittest.main()
