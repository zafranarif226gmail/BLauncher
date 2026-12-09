#!/usr/bin/env python3
"""Check native libraries on core launch paths against API-21 NDK stubs.

The checker resolves strong dynamic imports through bundled AAR dependencies,
API-21 system-library stubs, and app-native libraries that the launcher
explicitly preloads globally. Optional renderer libraries are warnings because
the app gates their use on newer Android versions; OpenAL and SDL are core.
This is a static symbol check, not proof of runtime compatibility.
"""

from __future__ import annotations

import argparse
import re
import subprocess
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
PRELOADED_SHIM = "libopenal_atfork_compat.so"


@dataclass
class NativeLibrary:
    source: str
    abi: str
    path: Path
    dependencies: set[str]
    exports: set[str]
    imports: set[str]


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
    strong_undefined: set[str] = set()
    for line in readelf(readelf_bin, "--dyn-syms", "--wide", path=path).splitlines():
        fields = line.split()
        if len(fields) < 8:
            continue
        name = fields[7].split("@", 1)[0]
        if not name:
            continue
        if fields[6] == "UND":
            if fields[4] != "WEAK":
                strong_undefined.add(name)
        else:
            defined.add(name)
    return defined, strong_undefined


def has_versioned_export(
    readelf_bin: Path,
    path: Path,
    symbol: str,
    version: str,
) -> bool:
    expected = f"{symbol}@@{version}"
    for line in readelf(readelf_bin, "--dyn-syms", "--wide", path=path).splitlines():
        fields = line.split()
        if len(fields) >= 8 and fields[6] != "UND" and fields[7] == expected:
            return True
    return False


def inspect_library(
    readelf_bin: Path,
    source: str,
    abi: str,
    path: Path,
) -> NativeLibrary:
    exports, imports = dynamic_symbols(readelf_bin, path)
    return NativeLibrary(
        source=source,
        abi=abi,
        path=path,
        dependencies=dynamic_dependencies(readelf_bin, path),
        exports=exports,
        imports=imports,
    )


def collect_aar_libraries(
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
                    library_name = Path(native_path).name
                    extracted = temp_root / aar.stem / parts[1] / library_name
                    extracted.parent.mkdir(parents=True, exist_ok=True)
                    extracted.write_bytes(archive.read(native_path))
                    libraries.setdefault(parts[1], {})[library_name] = inspect_library(
                        readelf_bin, aar.name, parts[1], extracted
                    )
        except (OSError, zipfile.BadZipFile) as error:
            raise RuntimeError(f"Could not inspect {aar.name}: {error}") from error
    return libraries


def infer_abi(path: Path) -> str | None:
    return next((part for part in path.parts if part in ABI_TARGETS), None)


def collect_preloaded_shims(
    readelf_bin: Path,
    app_native_dir: Path,
) -> dict[str, NativeLibrary]:
    matches = sorted(app_native_dir.rglob(PRELOADED_SHIM))
    if not matches:
        raise RuntimeError(
            f"Could not find {PRELOADED_SHIM} under {app_native_dir}; "
            "build :ZalithLauncher:externalNativeBuildDebug first"
        )

    shims: dict[str, NativeLibrary] = {}
    for path in matches:
        abi = infer_abi(path)
        if abi is None:
            raise RuntimeError(f"Could not infer ABI from app-native library path: {path}")
        shim = inspect_library(readelf_bin, "app native compatibility shim", abi, path)
        if not has_versioned_export(readelf_bin, path, "__register_atfork", "LIBC"):
            raise RuntimeError(f"{path} does not export the versioned __register_atfork@@LIBC symbol")
        if "__register_atfork" in shim.imports:
            raise RuntimeError(f"{path} must define, not import, __register_atfork")

        previous = shims.get(abi)
        if previous is not None:
            if (previous.exports, previous.imports, previous.dependencies) != (
                shim.exports,
                shim.imports,
                shim.dependencies,
            ):
                raise RuntimeError(f"Found conflicting {PRELOADED_SHIM} builds for {abi}")
            continue
        shims[abi] = shim

    missing_abis = sorted(set(ABI_TARGETS) - set(shims))
    if missing_abis:
        raise RuntimeError(f"{PRELOADED_SHIM} was not built for: {', '.join(missing_abis)}")
    return shims


def verify_openal_shim_is_preloaded() -> None:
    launcher = Path(
        "ZalithLauncher/src/main/java/com/movtery/zalithlauncher/game/launch/Launcher.kt"
    ).read_text(encoding="utf-8")
    method_start = launcher.find("protected open fun dlopenEngine()")
    if method_start < 0:
        raise RuntimeError("Could not verify the OpenAL native preload in Launcher.dlopenEngine()")
    method_end = launcher.find("\n    }", method_start)
    method = launcher[method_start:method_end if method_end >= 0 else None]
    api_guard = method.find("Build.VERSION.SDK_INT < Build.VERSION_CODES.M")
    shim_path = method.find(PRELOADED_SHIM)
    shim_load = method.find("ZLBridge.dlopen(atforkCompat)")
    openal_load = method.find("libopenal.so")
    if not (0 <= api_guard < shim_path < shim_load < openal_load):
        raise RuntimeError(
            "Launcher.dlopenEngine() must globally load the API-21 OpenAL shim before libopenal.so"
        )


def unresolved_symbols(
    readelf_bin: Path,
    sysroot: Path,
    library_map: dict[str, NativeLibrary],
    library: NativeLibrary,
    stub_cache: dict[tuple[str, str], set[str]],
    preloaded_symbols: set[str] | None = None,
) -> list[str]:
    target = ABI_TARGETS[library.abi]
    stub_dir = sysroot / "usr" / "lib" / target / "21"
    if not stub_dir.is_dir():
        raise RuntimeError(f"API-21 NDK stubs are missing: {stub_dir}")

    available: set[str] = set(preloaded_symbols or ())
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


def github_annotation(level: str, title: str, message: str) -> None:
    escaped = message.replace("%", "%25").replace("\r", "").replace("\n", " ")
    print(f"::{level} title={title}::{escaped}")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("ndk", type=Path, help="ANDROID_NDK_HOME")
    parser.add_argument(
        "--app-native-dir",
        type=Path,
        required=True,
        help="directory containing externalNativeBuildDebug outputs (including the OpenAL shim)",
    )
    args = parser.parse_args()

    ndk = args.ndk.resolve()
    app_native_dir = args.app_native_dir.resolve()
    toolchain = ndk / "toolchains" / "llvm" / "prebuilt" / "linux-x86_64"
    readelf_bin = toolchain / "bin" / "llvm-readelf"
    sysroot = toolchain / "sysroot"
    if not readelf_bin.is_file():
        raise SystemExit(f"NDK llvm-readelf not found: {readelf_bin}")
    if not app_native_dir.is_dir():
        raise SystemExit(f"App native build output directory is missing: {app_native_dir}")

    verify_openal_shim_is_preloaded()
    aar_files = sorted(Path("ZalithLauncher/libs").glob("*.aar"))
    core_failures: list[str] = []
    optional_warnings: list[str] = []
    checked = 0
    stub_cache: dict[tuple[str, str], set[str]] = {}
    with tempfile.TemporaryDirectory(prefix="api21-native-check-") as temp_dir:
        try:
            libraries = collect_aar_libraries(readelf_bin, aar_files, Path(temp_dir))
            shims = collect_preloaded_shims(readelf_bin, app_native_dir)

            # The shim is loaded with RTLD_GLOBAL before OpenAL on API 21-25.
            # Check its own imports first; it may only rely on API-21 symbols.
            for abi, shim in shims.items():
                checked += 1
                missing = unresolved_symbols(
                    readelf_bin,
                    sysroot,
                    libraries.get(abi, {}),
                    shim,
                    stub_cache,
                )
                if missing:
                    core_failures.append(
                        f"{shim.source}: {PRELOADED_SHIM} ({abi}) missing " + ", ".join(missing[:40])
                    )

            for abi, library_map in libraries.items():
                for library in library_map.values():
                    checked += 1
                    preload_exports = (
                        set(shims[abi].exports) if library.path.name == "libopenal.so" else set()
                    )
                    missing = unresolved_symbols(
                        readelf_bin,
                        sysroot,
                        library_map,
                        library,
                        stub_cache,
                        preload_exports,
                    )
                    if not missing:
                        continue
                    diagnostic = (
                        f"{library.source}: {library.path.name} ({abi}) missing "
                        + ", ".join(missing[:40])
                    )
                    if library.path.name in CORE_NATIVE_LIBS:
                        core_failures.append(diagnostic)
                    else:
                        optional_warnings.append(diagnostic)
        except (OSError, RuntimeError) as error:
            raise SystemExit(str(error)) from error

    if checked == 0:
        raise SystemExit("No bundled Android native libraries were checked")
    print(f"Checked {checked} bundled and app-native libraries against API-21 NDK stubs.")
    if optional_warnings:
        github_annotation(
            "warning",
            "Optional renderer native API floors",
            " | ".join(optional_warnings),
        )
    if core_failures:
        github_annotation(
            "error",
            "API-21 core native compatibility",
            " | ".join(core_failures),
        )
        return 1
    print("Core OpenAL and SDL imports resolve through API-21 system stubs and the checked shim.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
