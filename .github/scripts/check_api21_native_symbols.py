#!/usr/bin/env python3
"""Check native libraries used by core launcher/game paths against API 21 stubs.

A higher Android API level in an ELF build note is not itself proof of
incompatibility. This resolves actual strong undefined imports through each
library's bundled dependencies and the API-21 NDK system-library stubs.
Optional renderer libraries are reported as warnings; OpenAL and SDL are core
runtime dependencies and must resolve on API 21.
"""

from __future__ import annotations

import re
import subprocess
import sys
import tempfile
import zipfile
from dataclasses import dataclass
from pathlib import Path

ABI_TARGETS = {
    "arm64-v8a": "aarch64-linux-android",
    "armeabi-v7a": "arm-linux-androideabi",
    "x86": "i686-linux-android",
    "x86_64": "x86_64-linux-android",
}
CORE_NATIVE_LIBS = {"libopenal.so", "libSDL2.so", "libSDL3.so"}


@dataclass
class NativeLibrary:
    aar: str
    abi: str
    path: Path
    dependencies: set[str]
    exports: set[str]
    imports: set[str]
    weak_imports: set[str]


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


def dynamic_symbols(readelf_bin: Path, path: Path) -> tuple[set[str], set[str]]:
    defined: set[str] = set()
    undefined: set[str] = set()
    weak_undefined: set[str] = set()
    for line in readelf(readelf_bin, "--dyn-syms", "--wide", path=path).splitlines():
        fields = line.split()
        if len(fields) < 8:
            continue
        name = fields[7].split("@", 1)[0]
        if not name:
            continue
        if fields[6] == "UND":
            (weak_undefined if fields[4] == "WEAK" else undefined).add(name)
        else:
            defined.add(name)
    return defined, undefined | {f"?WEAK?{name}" for name in weak_undefined}


def collect_libraries(
    readelf_bin: Path,
    aar_files: list[Path],
    temp_root: Path,
) -> dict[str, dict[str, NativeLibrary]]:
    libraries: dict[str, dict[str, NativeLibrary]] = {}
    for aar in aar_files:
        try:
            with zipfile.ZipFile(aar) as archive:
                for native_path in archive.namelist():
                    if not native_path.startswith("jni/") or not native_path.endswith(".so"):
                        continue
                    parts = Path(native_path).parts
                    if len(parts) < 3 or parts[1] not in ABI_TARGETS:
                        continue
                    extracted = temp_root / aar.stem / parts[1] / Path(native_path).name
                    extracted.parent.mkdir(parents=True, exist_ok=True)
                    extracted.write_bytes(archive.read(native_path))
                    exports, imports = dynamic_symbols(readelf_bin, extracted)
                    library = NativeLibrary(
                        aar=aar.name,
                        abi=parts[1],
                        path=extracted,
                        dependencies=dynamic_dependencies(readelf_bin, extracted),
                        exports=exports,
                        imports={name for name in imports if not name.startswith("?WEAK?")},
                        weak_imports={name.removeprefix("?WEAK?") for name in imports if name.startswith("?WEAK?")},
                    )
                    libraries.setdefault(parts[1], {})[Path(native_path).name] = library
        except (OSError, zipfile.BadZipFile) as error:
            raise RuntimeError(f"Could not inspect {aar.name}: {error}") from error
    return libraries


def unresolved_symbols(
    readelf_bin: Path,
    sysroot: Path,
    library_map: dict[str, NativeLibrary],
    library: NativeLibrary,
    stub_cache: dict[tuple[str, str], set[str]],
) -> list[str]:
    target = ABI_TARGETS[library.abi]
    stub_dir = sysroot / "usr" / "lib" / target / "21"
    if not stub_dir.is_dir():
        raise RuntimeError(f"API-21 NDK stubs are missing: {stub_dir}")

    available: set[str] = set()
    missing_dependencies: set[str] = set()
    visited: set[str] = set()
    pending = list(library.dependencies)
    while pending:
        dependency = pending.pop()
        if dependency in visited:
            continue
        visited.add(dependency)
        bundled = library_map.get(dependency)
        if bundled is not None:
            available.update(bundled.exports)
            pending.extend(bundled.dependencies)
            continue
        stub = stub_dir / dependency
        if not stub.is_file():
            missing_dependencies.add(dependency)
            continue
        cache_key = (library.abi, dependency)
        stub_exports = stub_cache.get(cache_key)
        if stub_exports is None:
            stub_exports, _ = dynamic_symbols(readelf_bin, stub)
            stub_cache[cache_key] = stub_exports
        available.update(stub_exports)

    unresolved = sorted(library.imports - available)
    unresolved.extend(f"<no API-21 stub for {name}>" for name in sorted(missing_dependencies))
    return unresolved


def main() -> int:
    ndk = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else None
    if ndk is None:
        raise SystemExit("Usage: check_api21_native_symbols.py <ANDROID_NDK_HOME>")
    toolchain = ndk / "toolchains" / "llvm" / "prebuilt" / "linux-x86_64"
    readelf_bin = toolchain / "bin" / "llvm-readelf"
    sysroot = toolchain / "sysroot"
    if not readelf_bin.is_file():
        raise SystemExit(f"NDK llvm-readelf not found: {readelf_bin}")

    aar_files = sorted(Path("ZalithLauncher/libs").glob("*.aar"))
    core_failures: list[str] = []
    optional_warnings: list[str] = []
    checked = 0
    stub_cache: dict[tuple[str, str], set[str]] = {}
    with tempfile.TemporaryDirectory(prefix="api21-native-check-") as temp_dir:
        try:
            libraries = collect_libraries(readelf_bin, aar_files, Path(temp_dir))
            for abi, library_map in libraries.items():
                for library in library_map.values():
                    checked += 1
                    missing = unresolved_symbols(readelf_bin, sysroot, library_map, library, stub_cache)
                    if not missing:
                        continue
                    diagnostic = f"{library.aar}: {library.path.name} ({abi}) missing " + ", ".join(missing[:40])
                    if library.path.name in CORE_NATIVE_LIBS:
                        core_failures.append(diagnostic)
                    else:
                        optional_warnings.append(diagnostic)
        except (OSError, RuntimeError) as error:
            raise SystemExit(str(error)) from error

    if checked == 0:
        raise SystemExit("No bundled Android native libraries were checked")
    print(f"Checked {checked} bundled native libraries against API-21 NDK stubs.")
    if optional_warnings:
        message = " | ".join(optional_warnings).replace("%", "%25").replace("\r", "").replace("\n", " ")
        print(f"::warning title=Optional renderer native API floors::{message}")
    if core_failures:
        message = " | ".join(core_failures).replace("%", "%25").replace("\r", "").replace("\n", " ")
        print(f"::error title=API-21 core native compatibility::{message}")
        return 1
    print("Core OpenAL and SDL imports resolve from API-21 NDK system stubs.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
