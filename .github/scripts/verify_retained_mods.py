"""Read original retained rebuild bundles; never build, repackage, install or execute mods."""
import argparse
from collections import Counter
import hashlib
import io
import json
from pathlib import Path
import re
import tomllib
import zipfile

from vs_binary_inspection import inspect_class

ROOT = Path(__file__).resolve().parents[2]
MANIFEST = ROOT / "experimental/android-physics-testing/manifest.json"


def numeric_version(value):
    if not re.fullmatch(r"\d+(?:\.\d+)*", value):
        raise ValueError("Only numeric versions are supported by this limited metadata checker")
    return tuple(int(part) for part in value.split('.')) + (0,) * (8 - len(value.split('.')))


def accepts(version, requirement):
    """Narrow numeric range evaluator, not a general Forge/Maven replacement; unknown syntax fails."""
    if requirement == '*':
        return True
    if re.fullmatch(r"\d+(?:\.\d+)*", requirement):
        return numeric_version(version) == numeric_version(requirement)
    exact = re.fullmatch(r"\[(\d+(?:\.\d+)*)\]", requirement)
    if exact:
        return numeric_version(version) == numeric_version(exact[1])
    interval = re.fullmatch(r"([\[(])(\d+(?:\.\d+)*)?,(\d+(?:\.\d+)*)?([\])])", requirement)
    if not interval:
        raise ValueError("Unsupported range, needs authoritative Forge resolution: " + requirement)
    left, low, high, right = interval.groups()
    current = numeric_version(version)
    return ((not low or (current >= numeric_version(low) if left == '[' else current > numeric_version(low))) and
            (not high or (current <= numeric_version(high) if right == ']' else current < numeric_version(high))))


def inspect_archive(blob):
    counts = Counter()
    natives, ignored_mr, notices = [], [], []
    budget = [512 * 1024 * 1024, 64]
    def walk(data, prefix, depth):
        budget[1] -= 1
        if depth > 4 or budget[1] < 0:
            raise ValueError("Archive depth/count limit exceeded")
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            entries = jar.infolist()
            if len(entries) > 100000 or len({entry.filename for entry in entries}) != len(entries):
                raise ValueError("Oversized or duplicate ZIP directory")
            for entry in entries:
                if entry.is_dir():
                    continue
                if entry.file_size > 64 * 1024 * 1024 or entry.file_size < 0:
                    raise ValueError("Oversized archive entry")
                budget[0] -= entry.file_size
                if budget[0] < 0:
                    raise ValueError("Archive decompression budget exceeded")
                name = entry.filename
                if '\\' in name or name.startswith('/') or '..' in name.split('/'):
                    raise ValueError("Unsafe archive entry")
                content = jar.read(entry)
                label = prefix + '!/' + name
                if any(term in name.lower() for term in ('license', 'licence', 'notice')):
                    text = content.decode('utf-8', errors='replace')
                    mit = 'Permission is hereby granted, free of charge' in text and 'THE SOFTWARE IS PROVIDED' in text
                    notices.append({'path': label, 'sha256': hashlib.sha256(content).hexdigest(), 'bytes': len(content),
                                    'licence_text_observation': 'MIT grant/disclaimer text observed' if mit else 'Unclassified notice; manual review required',
                                    'copyright_lines': [line.strip() for line in text.splitlines() if 'copyright' in line.lower()][:4]})
                if name.lower().endswith(('.so', '.dll', '.dylib', '.jnilib')):
                    natives.append(label)
                if name.endswith('.jar'):
                    walk(content, label, depth + 1)
                elif name.endswith('.class'):
                    mr = re.match(r'META-INF/versions/(\d+)/', name)
                    # Entries above 17 are never selected by Java 17; retain the observation.
                    if mr and int(mr[1]) > 17:
                        ignored_mr.append(label)
                        continue
                    inspected = inspect_class(content)
                    counts[str(inspected['major'])] += 1
                    if inspected['major'] > 61 or inspected['minor'] == 65535:
                        raise ValueError("Newer-than-Java-17 or preview bytecode: " + label)
    walk(blob, 'original.jar', 0)
    if not counts:
        raise ValueError("No Java classes inspected")
    return {'java_class_major_counts': dict(counts), 'java17_eligible_class_screen_passed': True,
            'ignored_java18plus_multi_release_entries': ignored_mr, 'native_entries': natives,
            'retained_notice_entries': notices, 'scope': 'Recursive JAR static inspection only, not JVM/linkage/Android execution.'}


def verify_bundle(directory, spec, providers):
    if not directory.is_dir() or directory.is_symlink():
        raise ValueError("Expected independent original bundle directory")
    if any(path.is_symlink() for path in directory.rglob('*')):
        raise ValueError('Symlink in original bundle')
    expected = spec['expected']
    paths = sorted(directory.rglob('*.jar'))
    if len(paths) != 1 or paths[0].name != expected['file'] or paths[0].is_symlink():
        raise ValueError("Missing, extra, substituted or wrong-name rebuilt JAR")
    jar_path = paths[0]
    before = jar_path.read_bytes()
    digest = hashlib.sha256(before).hexdigest()
    if digest != expected['sha256'] or len(before) != expected['bytes']:
        raise ValueError("Original rebuilt JAR hash/size mismatch")
    receipt = json.loads((directory / 'source-build.json').read_text())
    if receipt.get('status') != 'source_build_passed_not_android_verified' or receipt.get('output') != expected:
        raise ValueError("Original build receipt does not match the requested build")
    licence_path = directory / 'LICENSE.upstream'
    licence = licence_path.read_bytes()
    if licence.strip() != (ROOT / 'third_party/mods/licenses/Apache-2.0.txt').read_bytes().strip():
        raise ValueError("Missing/changed upstream licence; review before redistribution")
    with zipfile.ZipFile(io.BytesIO(before)) as jar:
        metadata = tomllib.loads(jar.read('META-INF/mods.toml').decode())
        mod = next((row for row in metadata['mods'] if row['modId'] == spec['mod_id']), None)
        if not mod or mod['version'] != expected['version']:
            raise ValueError("Wrong rebuilt mod/version")
        requirements = metadata.get('dependencies', {}).get(spec['mod_id'], [])
    if not any(dep.get('mandatory') is True and dep.get('modId') == 'valkyrienskies' for dep in requirements):
        raise ValueError("VS dependency removed")
    requirement_checks = []
    for dep in requirements:
        if dep.get('mandatory') is not True:
            continue
        candidate = providers.get(dep['modId'])
        compatible = candidate is not None and accepts(candidate, dep['versionRange'])
        requirement_checks.append(dict(dep, candidate_version=candidate, candidate_satisfies_declared_range=compatible))
        if not compatible:
            raise ValueError("Candidate provider absent/incompatible: " + dep['modId'])
    target_checks = {key: next((row['candidate_satisfies_declared_range'] for row in requirement_checks if row['modId'] == key), False)
                     for key in ('minecraft', 'forge')}
    if not all(target_checks.values()):
        raise ValueError("MC/Forge metadata not verified")
    loader = metadata.get('modLoader')
    loader_provider = 'forge' if loader == 'javafml' else 'kotlinforforge' if loader == 'kotlinforforge' else None
    if loader_provider is None or not accepts(providers[loader_provider], metadata.get('loaderVersion', '')):
        raise ValueError('Forge language-loader metadata incompatible/unsupported')
    scan = inspect_archive(before)
    if scan['native_entries']:
        raise ValueError("Unexpected native payload; separate native audit required")
    after = hashlib.sha256(jar_path.read_bytes()).hexdigest()
    if after != digest:
        raise ValueError("Original changed during read-only inspection")
    return {'status': 'retained_original_verified_static_only', 'filename': jar_path.name, 'bytes': len(before), 'sha256': digest,
            'original_bytes_unchanged': True, 'minecraft_1_20_1_declared_range_accepted': target_checks['minecraft'],
            'forge_47_4_2_declared_range_accepted': target_checks['forge'],
            'forge_language_loader': metadata.get('modLoader'), 'loader_version_range': metadata.get('loaderVersion'),
            'language_loader_declared_range_accepted': True,
            'declared_requirements': requirement_checks, 'class_and_native_scan': scan,
            'licence': {'root': 'Apache-2.0 text matched', 'bundle_licence_sha256': hashlib.sha256(licence).hexdigest(),
                        'nested_notices_observed': bool(scan['retained_notice_entries']),
                        'redistribution_review': 'Root Apache terms permit redistribution subject to obligations; retain original bundle notices and patches. No blanket clearance of external dependencies or assets is inferred.'},
            'runtime_linkage_verified': False, 'dependencies_present_or_executed': False, 'android_verified': False,
            'activation_allowed': False}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--quarantine', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if args.output.exists() or args.output.suffix != '.json':
        parser.error('Choose a NEW JSON report; original files/reports are never overwritten')
    manifest = json.loads(MANIFEST.read_text())
    if manifest['activation_allowed'] is not False or manifest['android_verified'] is not False:
        raise ValueError('Quarantine must never authorize activation')
    report = {'scope': 'Independent read-only original bundle verification; NOT Android/JNI/Forge runtime testing.',
              'android_verified': False, 'activation_allowed': False, 'mods': {}}
    failed = False
    for name, spec in manifest['mods'].items():
        if not spec['retained_jar']:
            report['mods'][name] = {'status': 'original_rebuilt_jar_not_retained_not_downloadable',
                'historical_output_only': spec['expected'], 'fresh_byte_verification': False,
                'reason': spec['reason'], 'licence': spec['licence_review'], 'activation_allowed': False}
            receipt_path = args.quarantine / 'receipts' / name / 'source-build.json'
            try:
                receipt = json.loads(receipt_path.read_text())
                if receipt.get('status') != 'source_build_passed_not_android_verified' or receipt.get('output') != spec['expected']:
                    raise ValueError('Original Trackwork report identity mismatch')
                if list((args.quarantine / 'originals' / name).rglob('*.jar')):
                    raise ValueError('Unexpected Trackwork candidate; do not substitute unavailable original bytes')
                report['mods'][name]['historical_receipt_downloaded_and_matched'] = True
                report['mods'][name]['historical_receipt_sha256'] = hashlib.sha256(receipt_path.read_bytes()).hexdigest()
            except Exception as error:
                failed = True
                report['mods'][name]['receipt_error'] = str(error)
        else:
            try:
                report['mods'][name] = verify_bundle(args.quarantine / 'originals' / name, spec, manifest['candidate_provider_versions_for_metadata_only'])
            except Exception as error:
                failed = True
                report['mods'][name] = {'status': 'verification_failed', 'error': str(error), 'activation_allowed': False}
        message = json.dumps(report['mods'][name]).replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A')
        print(f"::notice title=Retained rebuild {name}::{message}")
    report['status'] = 'failed' if failed else 'verification_completed_trackwork_unavailable_no_activation'
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open('x') as output:
        json.dump(report, output, indent=2)
        output.write('\n')
    if failed:
        raise SystemExit('Available original bundle verification failed; see report')


if __name__ == '__main__':
    main()
