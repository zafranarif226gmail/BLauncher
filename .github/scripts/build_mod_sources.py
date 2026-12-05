"""Pinned source-build experiment. Never publishes/installs mods or certifies Android support."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import struct
import subprocess
import sys
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[2]
MANIFEST = ROOT / "third_party/mods/source-builds.json"


def load_spec(mod):
    data = json.loads(MANIFEST.read_text())
    spec = data["mods"][mod]
    if not re.fullmatch(r"[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+", spec["repository"]):
        raise ValueError("Invalid pinned repository")
    if not re.fullmatch(r"[a-f0-9]{40}", spec["commit"]):
        raise ValueError("Source must be pinned to a full commit")
    if data["target"]["minimum_android_api"] != 30 or data["target"]["java"] != 17:
        raise ValueError("Unexpected Android 11+/Java 17 preparation target")
    for task in spec["tasks"]:
        if not re.fullmatch(r":?(?:common:|forge:)?(?:test|remapJar|jar|reobfJar)", task):
            raise ValueError("Only explicit build/test tasks are permitted")
    return data["target"], spec


def inspect_jar(path, spec):
    """Inspect the build output; does not execute its classes or inspect runtime native dependencies."""
    classes = []
    desktop = []
    natives = []
    maximum_major = 0
    with zipfile.ZipFile(path) as jar:
        if jar.testzip() is not None:
            raise ValueError("Corrupt source-build JAR")
        meta = tomllib.loads(jar.read("META-INF/mods.toml").decode())
        mod = next((m for m in meta.get("mods", []) if m.get("modId") == spec["mod_id"]), None)
        if not mod:
            raise ValueError("Wrong mod ID in source-build output")
        if "blauncher-prep.1" not in mod.get("version", ""):
            raise ValueError("Rebuild must be distinctly labelled, not passed off as an official release")
        deps = meta.get("dependencies", {}).get(spec["mod_id"], [])
        if not any(d.get("modId") == "valkyrienskies" and d.get("mandatory") is True for d in deps):
            raise ValueError("Required Valkyrien Skies dependency must not be removed")
        for entry in jar.infolist():
            if entry.file_size > 32 * 1024 * 1024:
                raise ValueError("Oversized build-output entry")
            if entry.filename.lower().endswith((".so", ".dll", ".dylib")):
                natives.append(entry.filename)
            if not entry.filename.endswith(".class") or entry.filename.startswith("META-INF/versions/"):
                continue
            content = jar.read(entry)
            if len(content) < 8 or content[:4] != b"\xca\xfe\xba\xbe":
                raise ValueError("Invalid class header")
            major = struct.unpack(">H", content[6:8])[0]
            maximum_major = max(maximum_major, major)
            if major > 61:
                raise ValueError(f"Class requires newer than Java 17: {entry.filename} ({major})")
            if entry.filename.startswith(spec["class_prefix"]):
                classes.append(entry.filename)
                if any(prefix in content for prefix in (b"java/awt/", b"javafx/", b"javax/swing/")):
                    desktop.append(entry.filename)
        if not classes:
            raise ValueError("No expected mod classes in build output")
        if desktop:
            raise ValueError("Direct desktop UI references remain: " + ", ".join(desktop[:10]))
    with path.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    return {
        "file": path.name, "bytes": path.stat().st_size, "sha256": digest,
        "version": mod["version"], "mod_class_count": len(classes),
        "java_max_class_major": maximum_major, "maximum_allowed_class_major": 61, "direct_desktop_ui_references": desktop,
        "root_native_entries": natives, "forge_dependencies": deps,
        "scope": "Root JAR bytecode/metadata only; nested and external native runtime dependencies remain unverified."
    }


def run_build(mod, source, reports):
    target, spec = load_spec(mod)
    reports.mkdir(parents=True, exist_ok=True)
    result = {"mod": mod, "repository": spec["repository"], "commit": spec["commit"],
              "target": target, "status": "started", "android_gameplay_verified": False,
              "installed_in_launcher": False, "public_jar_release": False,
              "scope": "Source compilation experiment, not an Android port or runtime certification."}
    try:
        actual = subprocess.check_output(["git", "-C", str(source), "rev-parse", "HEAD"], text=True).strip()
        if actual != spec["commit"]:
            raise ValueError("Upstream checkout does not match pinned source commit")
        dirty = subprocess.check_output(["git", "-C", str(source), "status", "--porcelain", "--untracked-files=all"], text=True)
        if dirty.strip():
            raise ValueError("Upstream source checkout must start clean")
        result["patches"] = []
        for name in spec["patches"]:
            if Path(name).name != name:
                raise ValueError("Unsafe patch name")
            patch = ROOT / "third_party/mods/patches" / name
            subprocess.run(["git", "-C", str(source), "apply", "--check", str(patch)], check=True)
            subprocess.run(["git", "-C", str(source), "apply", str(patch)], check=True)
            result["patches"].append({"file": name, "sha256": hashlib.sha256(patch.read_bytes()).hexdigest()})
        if mod == "clockwork":
            helper = source / "common/src/main/java/org/valkyrienskies/clockwork/content/physicalities/gyro/RedstonePower.java"
            classes = reports / "java-base-test"
            classes.mkdir(exist_ok=True)
            with (reports / "java-base-test.txt").open("w") as log:
                subprocess.run(["javac", "--release", "17", "--limit-modules", "java.base", "-d", str(classes), str(helper), str(ROOT / "third_party/mods/tests/RedstonePowerTest.java")], check=True, stdout=log, stderr=subprocess.STDOUT)
                subprocess.run(["java", "--limit-modules", "java.base", "-cp", str(classes), "RedstonePowerTest"], check=True, stdout=log, stderr=subprocess.STDOUT)
            result["java_base_test"] = "passed"
        version = subprocess.check_output(["gradle", "--version"], text=True)
        if f"Gradle {spec['gradle']}\n" not in version:
            raise ValueError("Unexpected Gradle version")
        properties = []
        for key, value in spec["properties"].items():
            if not re.fullmatch(r"[a-z_]+", key) or not re.fullmatch(r"[A-Za-z0-9.+_-]+", value):
                raise ValueError("Invalid build property")
            properties.append(f"-P{key}={value}")
        command = ["gradle", "--no-daemon", "--max-workers=2", "--console=plain", "--stacktrace",
                   "-Dorg.gradle.jvmargs=-Xmx4g -XX:MaxMetaspaceSize=1g", *properties, *spec["tasks"]]
        result["command"] = command
        result["status"] = "building"
        (reports / "source-build.json").write_text(json.dumps(result, indent=2) + "\n")
        with (reports / "gradle-build.log").open("w") as log:
            subprocess.run(command, cwd=source, check=True, stdout=log, stderr=subprocess.STDOUT)
        candidates = [p for p in (source / spec["jar_directory"]).glob("*.jar")
                      if not any(x in p.name for x in ("-sources", "-dev", "-javadoc", "-shadow"))]
        if len(candidates) != 1:
            raise ValueError(f"Expected one production Forge JAR, found {len(candidates)}")
        result["output"] = inspect_jar(candidates[0], spec)
        result["status"] = "source_build_passed_not_android_verified"
        return 0
    except Exception as error:
        result["status"] = "failed"
        result["error"] = str(error)
        print(f"{mod} source build FAILED: {error}", file=sys.stderr)
        log = reports / "gradle-build.log"
        if log.exists():
            content = log.read_text(errors="replace")
            if "* What went wrong:" in content:
                summary = content.split("* What went wrong:", 1)[1].split("* Try:", 1)[0]
            else:
                summary = "\n".join(line for line in content.splitlines() if any(word in line for word in ("e: ", "error:", "Could not", "FAILURE:")))
            result["build_error_summary"] = (summary.strip() or "\n".join(content.splitlines()[-80:]))[:12000]
            print(result["build_error_summary"], file=sys.stderr)
            print("\n".join(content.splitlines()[-80:]), file=sys.stderr)
        return 1
    finally:
        (reports / "source-build.json").write_text(json.dumps(result, indent=2) + "\n")
        print(json.dumps(result, indent=2))
        if os.environ.get("GITHUB_ACTIONS") == "true":
            kind = "error" if result["status"] == "failed" else "notice"
            message = json.dumps({key: result[key] for key in ("status", "error", "build_error_summary", "java_base_test", "output", "scope") if key in result})[:12000]
            message = message.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
            print(f"::{kind} title={mod} source-build result::{message}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["pin", "build"])
    parser.add_argument("--mod", choices=["clockwork", "trackwork", "eureka"], required=True)
    parser.add_argument("--source", type=Path)
    parser.add_argument("--reports", type=Path)
    args = parser.parse_args()
    _, spec = load_spec(args.mod)
    if args.action == "pin":
        for field in ("repository", "commit", "gradle"):
            print(f"{field}={spec[field]}")
        return 0
    if args.source is None or args.reports is None:
        parser.error("build requires --source and --reports")
    return run_build(args.mod, args.source.resolve(), args.reports.resolve())


if __name__ == "__main__":
    raise SystemExit(main())
