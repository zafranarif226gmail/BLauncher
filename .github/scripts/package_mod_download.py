"""Prepare experimental Forge JAR downloads, never activate them or certify Android."""
import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import shutil
import zipfile

from build_mod_sources import ROOT, inspect_jar, load_spec


def package(mod, source, reports, output):
    # Trackwork's asset terms do not grant redistribution; fail before copying anything.
    if mod not in {"clockwork", "eureka"}:
        raise ValueError("Complete Trackwork JAR distribution is blocked by ARR assets")
    _, spec = load_spec(mod)
    result = json.loads((reports / "source-build.json").read_text())
    if result["status"] != "source_build_passed_not_android_verified" or result["commit"] != spec["commit"]:
        raise ValueError("A successful matching source build is required")
    jar = source / spec["jar_directory"] / result["output"]["file"]
    actual = inspect_jar(jar, spec)
    if actual["sha256"] != result["output"]["sha256"] or actual["root_native_entries"]:
        raise ValueError("Changed output or unexpected native payload")
    if mod == "clockwork":
        if not any(dep.get("modId") == "architectury" and dep.get("mandatory") is True
                   and dep.get("versionRange") == "[9.1.12,)" for dep in actual["forge_dependencies"]):
            raise ValueError("Clockwork must retain mandatory external Architectury >=9.1.12")
        if "external-architectury" not in actual["version"]:
            raise ValueError("Clockwork distribution variant must be clearly labelled")
    licence = source / "LICENSE"
    expected = ROOT / "third_party/mods/licenses/Apache-2.0.txt"
    if licence.read_bytes().strip() != expected.read_bytes().strip():
        raise ValueError("Upstream licence changed; review before distribution")
    # Reject unexpected bundled native/proprietary engines; keep original JAR unmodified.
    nested = []
    with zipfile.ZipFile(jar) as archive:
        for entry in archive.infolist():
            if not entry.filename.endswith(".jar"):
                continue
            if not any(name in entry.filename.lower() for name in ("mixinextras", "architectury")):
                raise ValueError("Unreviewed bundled library: " + entry.filename)
            if mod == "clockwork" and "architectury" in entry.filename.lower():
                raise ValueError("External-Architectury variant must not bundle Architectury")
            raw = archive.read(entry)
            with zipfile.ZipFile(io.BytesIO(raw)) as dependency:
                files = dependency.namelist()
                if any(name.lower().endswith((".so", ".dll", ".dylib")) for name in files):
                    raise ValueError("Nested native payload not approved")
                notices = [name for name in files if any(part in name.lower() for part in ("license", "licence", "notice"))]
                if not notices:
                    raise ValueError("Bundled dependency has no retained licence/notice: " + entry.filename)
                nested.append({"path": entry.filename, "sha256": hashlib.sha256(raw).hexdigest(), "retained_notices": notices})
    output.mkdir(parents=True, exist_ok=False)
    shutil.copy2(jar, output / jar.name)
    shutil.copy2(licence, output / "LICENSE.upstream")
    for notice in source.glob("NOTICE*"):
        if notice.is_file():
            shutil.copy2(notice, output / notice.name)
    shutil.copy2(reports / "source-build.json", output / "source-build.json")
    (output / "bundled-libraries.json").write_text(json.dumps(nested, indent=2) + "\n")
    (output / "SHA256SUMS.txt").write_text(actual["sha256"] + "  " + jar.name + "\n")
    (output / "READ-ME-FIRST.txt").write_text(
        f"Experimental {mod} source rebuild for Minecraft 1.20.1 / Forge 47.4.2 / Java 17.\n"
        "NOT an official upstream release. NOT verified Android compatible.\n"
        "Valkyrien Skies physics is still required and has NOT been ported to Android.\n"
        "Do not bypass BLauncher native checks or activate this in an existing world.\n"
        f"Original authors/source: https://github.com/{spec['repository']}/tree/{spec['commit']}\n"
        "Original authors retain their copyright; see LICENSE.upstream and bundled notices.\n"
        "BLauncher modifications: distinct preparation version; Clockwork only: replace gyro\n"
        "AWT Point with two integer fields (getter/setter ABI changed; external addons unverified).\n"
        "Clockwork distribution variant: Architectury is NOT bundled. Install the real Forge\n"
        "Architectury API >=9.1.12 separately. Its mandatory dependency is preserved.\n"
        "No empty/stub replacement was added. All other declared dependencies remain required.\n"
        "See included source-build.json, source patches and checksums for precise provenance.\n"
    )
    patches = output / "patches"
    patches.mkdir()
    for patch in spec["patches"]:
        shutil.copy2(ROOT / "third_party/mods/patches" / patch, patches / patch)
    print(f"Experimental download staged: {output}; Android unverified, no installation")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mod", required=True, choices=["clockwork", "trackwork", "eureka"])
    parser.add_argument("--source", type=Path, required=True)
    parser.add_argument("--reports", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    try:
        package(args.mod, args.source.resolve(), args.reports.resolve(), args.output.resolve())
    except Exception as error:
        if os.environ.get("GITHUB_ACTIONS") == "true":
            message = str(error).replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
            print(f"::error title={args.mod} download packaging blocked::{message}")
        raise
