import copy
import json
import unittest

from export_vs_jni_contract import AUDIT, descriptor_parts, export_contract


class JniContractTest(unittest.TestCase):
    def test_descriptor_arguments_arrays_objects_and_void_return(self):
        self.assertEqual(descriptor_parts('(J[DLjava/nio/ByteBuffer;)V'), (['J', '[D', 'Ljava/nio/ByteBuffer;'], 'V'))
        self.assertEqual(descriptor_parts('()[[I'), ([], '[[I'))
        for bad in ('', 'J)V', '(V)V', '([V)V', '(L;)J', '(Lbad)J', '(J)', '(J)Vjunk'):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                descriptor_parts(bad)

    def test_real_static_snapshot_preserves_unknowns_not_fake_compatibility(self):
        result = export_contract(json.loads(AUDIT.read_text()))
        self.assertEqual(result['method_count'], 141)
        self.assertEqual(len(result['no_name_match_observed']), 11)
        self.assertFalse(result['android_verified'])
        self.assertFalse(result['native_code_generated'])
        self.assertFalse(result['activation_allowed'])
        self.assertTrue(all(not row['runtime_verified'] for row in result['methods']))

    def test_tampered_or_duplicate_contract_entries_fail(self):
        data = json.loads(AUDIT.read_text())
        for mode in ('duplicate', 'jni_name', 'release_claim'):
            fixture = copy.deepcopy(data)
            methods = fixture['audit']['published_artifact']['native_methods']
            if mode == 'duplicate':
                methods.append(methods[0])
            elif mode == 'jni_name':
                methods[0]['jni_short_name'] = 'Java_fake'
            else:
                fixture['audit']['android_release_ready'] = True
            with self.subTest(mode=mode), self.assertRaises(ValueError):
                export_contract(fixture)


if __name__ == '__main__':
    unittest.main()
