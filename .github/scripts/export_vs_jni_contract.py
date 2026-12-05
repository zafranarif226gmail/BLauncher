"""Freeze audited Java/JNI contracts for future genuine port work; never generate a stub engine."""
import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path
import re

from vs_binary_inspection import jni_mangle

ROOT = Path(__file__).resolve().parents[2]
AUDIT = ROOT / 'docs/VS-ANDROID-AUDIT.json'


def descriptor_parts(descriptor):
    """Validate a JVM method descriptor and retain exact argument/return descriptors."""
    if not isinstance(descriptor, str) or not descriptor.startswith('('):
        raise ValueError('Invalid method descriptor')
    position = 1
    def field(allow_void=False):
        nonlocal position
        start = position
        while position < len(descriptor) and descriptor[position] == '[':
            position += 1
        array = position != start
        if position >= len(descriptor):
            raise ValueError('Truncated descriptor')
        token = descriptor[position]
        position += 1
        if token == 'L':
            end = descriptor.find(';', position)
            if end < 0 or not re.fullmatch(r'[A-Za-z0-9_$/]+', descriptor[position:end]):
                raise ValueError('Invalid object descriptor')
            position = end + 1
        elif token not in 'BCDFIJSZ' and not (allow_void and not array and token == 'V'):
            raise ValueError('Invalid JVM descriptor type')
        return descriptor[start:position]
    arguments = []
    while position < len(descriptor) and descriptor[position] != ')':
        arguments.append(field())
    if position >= len(descriptor):
        raise ValueError('Missing descriptor terminator')
    position += 1
    returned = field(True)
    if position != len(descriptor):
        raise ValueError('Trailing descriptor data')
    return arguments, returned


def export_contract(audit):
    data = audit['audit']
    if any(data.get(key) is not False for key in ('android_release_ready', 'android_native_built', 'jni_runtime_verified')):
        raise ValueError('Expected the blocked static evidence baseline, not Android certification')
    methods = data['published_artifact']['native_methods']
    elf_exports = {row['path']: set(row.get('jni_exports', [])) for row in data['published_artifact']['native_files'] if row.get('elf')}
    seen, rows = set(), []
    for method in methods:
        identity = (method['class'], method['name'], method['descriptor'])
        if identity in seen or method['native'] is not True:
            raise ValueError('Duplicate or non-native contract entry')
        seen.add(identity)
        arguments, returned = descriptor_parts(method['descriptor'])
        short = 'Java_' + jni_mangle(method['class']) + '_' + jni_mangle(method['name'])
        long = short + '__' + jni_mangle(''.join(arguments))
        if (short, long) != (method['jni_short_name'], method['jni_long_name']):
            raise ValueError('Audited JNI name differs from reconstructed descriptor contract')
        rows.append({'class': method['class'], 'method': method['name'], 'descriptor': method['descriptor'],
                     'static': method['static'], 'arguments': arguments, 'returns': returned,
                     'jni_short_name': short, 'jni_long_name': long, 'overloaded': method['overloaded'],
                     'name_observations': {path: {'short_defined': short in exports, 'long_defined': long in exports}
                                           for path, exports in elf_exports.items()},
                     'runtime_verified': False})
    rows.sort(key=lambda row: (row['class'], row['method'], row['descriptor']))
    unmatched = [f"{row['class']}.{row['method']}{row['descriptor']}" for row in rows
                 if not any(match['short_defined'] or match['long_defined'] for match in row['name_observations'].values())]
    return {'schema': 1, 'milestone': 'M1.1 static contract snapshot ONLY; Java harness/full linkage checks not completed',
            'source_audit_provenance': audit['provenance'], 'method_count': len(rows),
            'class_counts': dict(Counter(row['class'] for row in rows)),
            'contract_sha256': hashlib.sha256(json.dumps(rows, sort_keys=True, separators=(',', ':')).encode()).hexdigest(),
            'methods': rows, 'no_name_match_observed': unmatched,
            'scope': 'Names/descriptors reconstructed from prior SHA-verified release inspection. Export name matches do NOT prove registration, ABI correctness, source revision or runtime behavior. Unmatched methods require call-path/registration investigation, not stubs.',
            'native_code_generated': False, 'native_engine_built': False, 'android_verified': False, 'activation_allowed': False,
            'missing_inputs': ['Matching authorized Krunch/JNI implementation/build source and native dependency revisions',
                               'Authoritative direct-buffer/struct layouts and JNI lifecycle/registration contracts',
                               'Required-method runtime coverage and upstream physics regression data',
                               'Core loader/implementation integration rights/source or verified upstream build path']}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if args.output.exists() or args.output.suffix != '.json':
        parser.error('Use a NEW JSON file; never overwrite existing artifacts')
    raw = AUDIT.read_bytes()
    report = export_contract(json.loads(raw))
    report['input_evidence_sha256'] = hashlib.sha256(raw).hexdigest()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open('x') as output:
        json.dump(report, output, indent=2)
        output.write('\n')
    print(f"Saved {report['method_count']} static JNI contracts; {len(report['no_name_match_observed'])} unresolved name matches; NO native build/activation")


if __name__ == '__main__':
    main()
