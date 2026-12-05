"""Build actual pinned VS/Trackwork Forge JARs. No Android port, installation or publishing tasks."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import zipfile

import build_mod_sources as builder
from verify_retained_mods import inspect_archive

ROOT = Path(__file__).resolve().parents[2]
RECIPE = ROOT / 'third_party/mods/requested-forge-builds.json'


def inspect_vs_jar(path, spec):
    blob = path.read_bytes()
    # Recursive class-bytecode inspection only. Native payloads are read, NEVER loaded.
    screen = inspect_archive(blob)
    import tomllib
    with zipfile.ZipFile(path) as jar:
        meta = tomllib.loads(jar.read('META-INF/mods.toml').decode())
        mod = next((row for row in meta.get('mods', []) if row.get('modId') == 'valkyrienskies'), None)
        if not mod or '2.4.11-blauncher-prep.1-forge-rebuild' not in mod['version']:
            raise ValueError('Wrong VS identity or indistinguishable build version')
        baseline = json.loads((ROOT / 'docs/VS-ANDROID-AUDIT.json').read_text())['audit']['published_artifact']['native_files']
        expected = {row['path'].split('!/')[-1]: row['sha256'] for row in baseline}
        native_paths = [row.filename for row in jar.infolist() if row.filename.lower().endswith(('.so', '.dll', '.dylib'))]
        if set(native_paths) != set(expected):
            raise ValueError('Native payload set changed; no substitution/Android markers permitted')
        actual = {name: hashlib.sha256(jar.read(name)).hexdigest() for name in native_paths}
        if actual != expected:
            raise ValueError('Native payload differs from pinned published desktop engine; investigate, do not mislabel')
        namespace = sum(name.startswith(spec['class_prefix']) and name.endswith('.class') for name in jar.namelist())
        if not namespace:
            raise ValueError('No actual VS classes compiled')
    return {'file': path.name, 'bytes': len(blob), 'sha256': hashlib.sha256(blob).hexdigest(),
            'version': mod['version'], 'mod_class_count': namespace,
            'java_max_class_major': max(map(int, screen['java_class_major_counts'])),
            'forge_dependencies': meta.get('dependencies', {}).get('valkyrienskies', []),
            'recursive_class_screen': screen, 'unchanged_desktop_native_sha256': actual,
            'android_compatible': False, 'android_native_engine_built': False,
            'scope': 'Real Forge JVM source rebuild with UNCHANGED DESKTOP native resources. NOT an Android port. No game/native execution.'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=['pin', 'build'])
    parser.add_argument('--mod', required=True, choices=['valkyrienskies', 'trackwork'])
    parser.add_argument('--source', type=Path)
    parser.add_argument('--reports', type=Path)
    args = parser.parse_args()
    # Reuse the existing pinned/clean-checkout/tasks-only source builder in this isolated process.
    # Existing addon recipes and the launcher's native activation checker are NOT changed.
    builder.MANIFEST = RECIPE
    _, spec = builder.load_spec(args.mod)
    if args.action == 'pin':
        for key in ('repository', 'commit', 'gradle'):
            print(f'{key}={spec[key]}')
        return 0
    if args.source is None or args.reports is None:
        parser.error('Build requires source and report paths')
    if args.mod == 'valkyrienskies':
        builder.inspect_jar = inspect_vs_jar
    result = builder.run_build(args.mod, args.source.resolve(), args.reports.resolve())
    if result == 0:
        report = json.loads((args.reports / 'source-build.json').read_text())
        # Trackwork's actual full JAR remains build-only because its assets are ARR.
        # This script uploads no JAR and never substitutes official files for build outputs.
        print(f"::notice title=Actual Forge JAR built::{json.dumps(report['output'])}")
    return result


if __name__ == '__main__':
    raise SystemExit(main())
