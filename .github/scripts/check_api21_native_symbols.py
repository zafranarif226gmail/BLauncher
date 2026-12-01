#!/usr/bin/env python3
"""Check bundled Android native libraries against API 21 NDK system-library stubs.

A higher API level in an ELF build note is not itself proof of incompatibility.
This checks the actual strong undefined symbols in each AAR's JNI libraries
against the corresponding API-21 stub libraries provided by the configured NDK.
"""

from __future__ import annotations

import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

ABI_TARGETS = {
    "arm64-v8a": "aarch64-linux-android",
    "armeabi-v7a": "arm-linux-androideabi",
    "x86": "i686-linux-android",
    "x86_64": "x86_64-linux-android",
}


def readelf(readelf_bin: Path, *args: str, path: Path) -> str:
    result = subprocess.run(
        [str(readelf_bin), *args, str(path)],
        check=False,
        capture_output=True,
        text=True,
    )
    if result.returncode != 0:
        raise RuntimeError(f"{readelf_bin.name} failed on {path}: {result.stderr.strip()}")
    return result.stdout


def dynamic_dependencies(readelf_bin: Path, path: Path) -> set[str]:
    return {
        match.group(1)
        for line in readelf(readelf_bin, "--dynamic", "--wide", path=path).splitlines()
        if (match := re.search(r"\(NEEDED\).*?\[([^\]]+)\]", line))
    }


def dynamic_symbols(readelf_bin: Path, path: Path, *, undefined: bool) -> tuple[set[str], set[str]]:
    symbols: set[str] = set()
    weak: set[str] = set()
    for line in readelf(readelf_bin, "--dyn-syms", "--wide", path=path).splitlines():
        fields = line.split()
        if len(fields) < 8:
            continue
        is_undefined = fields[6] == "UND"
        if is_undefined != undefined:
            continue
        name = fields[7].split("@", 1)[0]
        if not name:
            continue
        (weak if fields[4] == "WEAK" else symbols).add(name)
    return symbols, weak


def check_library(readelf_bin: Path, sysroot: Path, abi: str, so_path: Path) -> list[str]:
    target = ABI_TARGETS[abi]
    stub_dir = sysroot / "usr" / "lib" / target / "21"
    if not stub_dir.is_dir():
        raise RuntimeError(f"API-21 NDK stubs are missing: {stub_dir}")

    dependencies = dynamic_dependencies(readelf_bin, so_path)
    exported: set[str] = set()
    unresolved_stubs: list[str] = []
    for dependency in sorted(dependencies):
        stub = stub_dir / dependency
        if not stub.is_file():
            unresolved_stubs.append(dependency)
            continue
        symbols, _ = dynamic_symbols(readelf_bin, stub, undefined=False)
        exported.update(symbols)

    imports, weak_imports = dynamic_symbols(readelf_bin, so_path, undefined=True)
    unavailable = sorted(imports - exported)
    if unresolved_stubs:
        unavailable.extend(f"<no API-21 stub for {name}>" for name in unresolved_stubs)
    if unavailable:
        return [f"{so_path.name} ({abi}): {', '.join(unavailable[:30])}"]
    return []


def main() -> int:
    ndk = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else None
    if ndk is None:
        raise SystemExit("Usage: check_api21_native_symbols.py <ANDROID_NDK_HOME>")
    host_tag = "linux-x86_64"
    toolchain = ndk / "toolchains" / "llvm" / "prebuilt" / host_tag
    readelf_bin = toolchain / "bin" / "llvm-readelf"
    sysroot = toolchain / "sysroot"
    if not readelf_bin.is_file():
        raise SystemExit(f"NDK llvm-readelf not found: {readelf_bin}")

    aar_files = sorted(Path("ZalithLauncher/libs").glob("*.aar"))
    failures: list[str] = []
    checked = 0
    with tempfile.TemporaryDirectory(prefix="api21-native-check-") as temp_dir:
        temp_root = Path(temp_dir)
        for aar in aar_files:
            try:
                with zipfile.ZipFile(aar) as archive:
                    native_paths = [
                        name for name in archive.namelist()
                        if name.startswith("jni/") and name.endswith(".so")
                    ]
                    for native_path in native_paths:
                        parts = Path(native_path).parts
                        if len(parts) < 3 or parts[1] not in ABI_TARGETS:
                            continue
                        extracted = temp_root / aar.stem / parts[1] / parts[-1]
                        extracted.parent.mkdir(parents=True, exist_ok=True)
                        extracted.write_bytes(archive.read(native_path))
                        checked += 1
                        failures.extend(
                            check_library(readelf_bin, sysroot, parts[1], extracted)
                        )
            except (OSError, zipfile.BadZipFile) as error:
                failures.append(f"{aar.name}: {error}")

    if checked == 0:
        raise SystemExit("No bundled Android native libraries were checked")
    print(f"Checked {checked} bundled native libraries against API-21 NDK stubs.")
    if failures:
        for failure in failures:
            print(f"::error title=API-21 native compatibility::{failure}")
        return 1
    print("All strong native imports resolve from API-21 system-library stubs.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
