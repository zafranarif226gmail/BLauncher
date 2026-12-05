"""Evidence-only VS/Krunch audit. No builds, native execution, installation or release publication."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
import zipfile

from vs_binary_inspection import inspect_class, inspect_readelf

ROOT = Path(__file__).resolve().parents[2]
TARGET_FILE = ROOT / "third_party/valkyrien-android/audit-target.json"
NATIVE_EXTENSIONS = (".cpp", ".cc", ".cxx", ".c", ".h", ".hpp", ".cmake", ".rs", ".zig", ".go", ".m", ".mm", ".s", ".cu", ".cuh")
NATIVE_BUILD_NAMES = ("CMakeLists.txt", "Cargo.toml", "Makefile", "build.rs")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def fetch(url, limit=128 * 1024 * 1024):
    parsed = urllib.parse.urlsplit(url)
    if parsed.scheme != "https" or parsed.hostname not in ("api.modrinth.com", "cdn.modrinth.com", "maven.valkyrienskies.org") or parsed.username or parsed.port:
        raise ValueError("Unapproved artifact origin")
    request = urllib.request.Request(url, headers={"User-Agent": "BLauncher-VS-Android-Audit/1.0 (github.com/zafranarif226gmail/BLauncher)"})
    try:
        with urllib.request.build_opener(NoRedirect).open(request, timeout=90) as response:
            data = response.read(limit + 1)
            if len(data) > limit:
                raise ValueError("Artifact response too large")
            return {"url": url, "http": response.status, "bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}, data
    except urllib.error.HTTPError as error:
        return {"url": url, "http": error.code}, None
    except (urllib.error.URLError, TimeoutError, OSError) as error:
        return {"url": url, "http": None, "error_type": type(error).__name__}, None


def source_audit(source, target):
    commit = subprocess.check_output(["git", "-C", str(source), "rev-parse", "HEAD"], text=True).strip()
    if commit != target["source_commit"]:
        raise ValueError("Wrong VS source commit")
    props = dict(re.findall(r"^\s*([a-z_]+)\s*=\s*(.*?)\s*$", (source / "gradle.properties").read_text(), re.M))
    for key, value in target["source_properties"].items():
        if props.get(key) != value:
            raise ValueError(f"Pinned source dependency changed: {key}")
    tree = subprocess.check_output(["git", "-C", str(source), "ls-tree", "-r", "HEAD"], text=True).splitlines()
    gitlinks = [line for line in tree if line.startswith("160000 ")]
    native = []
    assumptions = []
    dependencies = []
    file_count = 0
    for file in sorted(source.rglob("*")):
        if not file.is_file() or ".git" in file.relative_to(source).parts or file.is_symlink():
            continue
        relative = file.relative_to(source).as_posix()
        file_count += 1
        if file.suffix.lower() in NATIVE_EXTENSIONS or file.name in NATIVE_BUILD_NAMES:
            native.append(relative)
        if file.suffix not in (".java", ".kt", ".gradle", ".kts", ".properties") or file.stat().st_size > 2 * 1024 * 1024:
            continue
        for number, line in enumerate(file.read_text(errors="replace").splitlines(), 1):
            if re.search(r"System\.(?:load|loadLibrary)|java\.awt|os\.(?:name|arch)|Krunch|isKrunchSupported|vs-core|physics_api|core:impl|lwjgl|native", line, re.I):
                assumptions.append({"file": relative, "line": number, "text": line.strip()[:500]})
            if file.suffix in (".gradle", ".kts") and re.search(r"(?:implementation|runtimeOnly|compileOnly|modApi|modImplementation|include|forgeRuntimeLibrary)\s*\(?\s*[\"']", line, re.I):
                dependencies.append({"file": relative, "line": number, "text": line.strip()[:500]})
    return {"repository": target["repository"], "commit": commit, "tracked_tree_entries": len(tree), "reviewed_files": file_count,
            "gitlinks": gitlinks, "gitmodules_text": (source / ".gitmodules").read_text() if (source / ".gitmodules").exists() else None,
            "source_pins": {key: props[key] for key in target["source_properties"]}, "native_source_candidates": native,
            "available_tree_assumptions": assumptions, "declared_dependencies": dependencies,
            "licence_sha256": hashlib.sha256((source / "LICENSE").read_bytes()).hexdigest(),
            "scope": "All available pinned VS tree files inventoried; missing external Core/native implementation is not audited or rebuilt."}


def archive_inspection(data, label, reports, readelf, inspect_binaries=True):
    result = {"label": label, "native_files": [], "native_methods": [], "loader_classes": [], "bytecode_major_counts": {}, "nested_archives": [], "cpp_source_entries": [], "native_source_entries": [], "jvm_source_files": [], "source_platform_findings": [], "embedded_archive_candidates": [], "licence_entries": []}
    budget = [1024 * 1024 * 1024, 128]
    def scan(blob, prefix, depth):
        budget[1] -= 1
        if depth > 4 or budget[1] < 0:
            raise ValueError("Archive nesting/count limit exceeded")
        with zipfile.ZipFile(io.BytesIO(blob)) as archive:
            entries = archive.infolist()
            if len(entries) > 100000:
                raise ValueError("Archive entry count limit exceeded")
            for entry in entries:
                name = entry.filename
                lower = name.lower()
                if entry.is_dir():
                    continue
                path = prefix + "!/" + name
                if lower.endswith(NATIVE_EXTENSIONS) or name.rsplit("/", 1)[-1] in NATIVE_BUILD_NAMES:
                    result["native_source_entries"].append(path)
                if lower.endswith((".cpp", ".cc", ".cxx", ".c", ".h", ".hpp", ".cmake")) or name.endswith("CMakeLists.txt"):
                    result["cpp_source_entries"].append(path)
                if lower.endswith((".zip", ".tar", ".tar.gz", ".7z")):
                    result["embedded_archive_candidates"].append(path)
                if lower.endswith((".java", ".kt")):
                    if entry.file_size > 2 * 1024 * 1024 or entry.file_size > budget[0]:
                        raise ValueError("Oversized JVM source entry")
                    source = archive.read(entry)
                    budget[0] -= len(source)
                    result["jvm_source_files"].append({"path": path, "sha256": hashlib.sha256(source).hexdigest()})
                    for number, line in enumerate(source.decode(errors="replace").splitlines(), 1):
                        if re.search(r"System\.(?:load|loadLibrary)|external fun|\bnative\s+\w|os\.(?:name|arch)|java\.awt|GLIBC|libKrunch|isAndroid|java\.(?:vm|runtime)\.name|mapLibraryName|platformName|krunchFileName|isARM|is64Bit|isWindows|isLinux|isMac|KrunchJni", line):
                            result["source_platform_findings"].append({"path": path, "line": number, "text": line.strip()[:500]})
                if re.search(r"(?i)(^|/)(license|licence|notice|copying)(\.|$)", name):
                    result["licence_entries"].append(path)
                selected = lower.endswith((".jar", ".so", ".dll", ".dylib", ".jnilib")) or (inspect_binaries and lower.endswith(".class"))
                if not selected:
                    continue
                if entry.file_size < 0 or entry.file_size > 128 * 1024 * 1024 or entry.file_size > budget[0]:
                    raise ValueError("Archive inspection byte limit exceeded")
                content = archive.read(entry)
                budget[0] -= len(content)
                if lower.endswith(".jar"):
                    result["nested_archives"].append(path)
                    scan(content, path, depth + 1)
                elif lower.endswith(".class"):
                    info = inspect_class(content)
                    major = str(info["major"])
                    if not name.startswith("META-INF/versions/"):
                        result["bytecode_major_counts"][major] = result["bytecode_major_counts"].get(major, 0) + 1
                    for method in info["native_methods"]:
                        result["native_methods"].append({"archive_path": path, "class": info["class"], **method})
                    if info["loader_strings"] and re.search(r"(?i)(krunch|native|bootstrap|coreprovider)", info["class"]):
                        result["loader_classes"].append({"archive_path": path, **info})
                else:
                    native = {"path": path, "bytes": len(content), "sha256": hashlib.sha256(content).hexdigest(), "elf": content.startswith(b"\x7fELF")}
                    if native["elf"]:
                        stem = hashlib.sha256(path.encode()).hexdigest()[:16]
                        with tempfile.TemporaryDirectory() as folder:
                            file = Path(folder) / "inspect.so"
                            file.write_bytes(content)
                            raw = subprocess.check_output([str(readelf), "--file-header", "--dynamic", "--notes", "--version-info", "--dyn-syms", "--wide", str(file)], text=True, stderr=subprocess.STDOUT)
                        (reports / (stem + "-readelf.txt")).write_text(raw)
                        native.update(inspect_readelf(raw))
                        native["tool_report"] = stem + "-readelf.txt"
                    result["native_files"].append(native)
    scan(data, label, 0)
    exported = set(symbol for file in result["native_files"] for symbol in file.get("jni_exports", []))
    for method in result["native_methods"]:
        method["name_based_export_in_any_architecture"] = method["jni_short_name"] in exported or method["jni_long_name"] in exported
    result["java17_bytecode_screen_passed"] = all(int(major) <= 61 for major in result["bytecode_major_counts"]) if result["bytecode_major_counts"] else None
    result["jni_runtime_verified"] = False
    result["scope"] = "JNI descriptors and symbol names observed statically; no native implementation/JNI calling-convention correctness or runtime execution verified."
    return result


def maven_audit(target, reports, readelf, packaged):
    props = target["source_properties"]
    coordinates = [("org.valkyrienskies.core", artifact, props["vs_core_version"]) for artifact in ("api", "internal", "util", "impl")]
    coordinates += [("org.valkyrienskies", "physics_api_krunch", props["krunch_version"]), ("org.valkyrienskies", "physics_api", props["krunch_api_version"])]
    result, visited = [], set()
    while coordinates:
        group, artifact, version = coordinates.pop(0)
        if (group, artifact, version) in visited:
            continue
        visited.add((group, artifact, version))
        if not all(re.fullmatch(r"[A-Za-z0-9_.+-]+", value) for value in (group, artifact, version)):
            raise ValueError("Unresolved/unsafe Maven coordinate")
        coordinate = f"{group}:{artifact}:{version}"
        base = "https://maven.valkyrienskies.org/" + group.replace(".", "/") + f"/{artifact}/{version}/{artifact}-{version}"
        record = {"coordinate": coordinate}
        record["pom"], pom = fetch(base + ".pom", 2 * 1024 * 1024)
        if pom:
            xml = ET.fromstring(pom)
            ns = {"m": "http://maven.apache.org/POM/4.0.0"}
            def value(node, key):
                return node.findtext("m:" + key, default="", namespaces=ns)
            record["project_url"] = xml.findtext("m:url", default="", namespaces=ns)
            record["scm"] = {key: xml.findtext("m:scm/m:" + key, default="", namespaces=ns) for key in ("url", "connection", "developerConnection", "tag")}
            record["declared_licences"] = [{"name": value(node, "name"), "url": value(node, "url")} for node in xml.findall("m:licenses/m:license", ns)]
            record["dependencies"] = [{key: value(node, key) for key in ("groupId", "artifactId", "version", "scope", "classifier")} for node in xml.findall("m:dependencies/m:dependency", ns)]
            for dep in record["dependencies"]:
                if dep["groupId"].startswith("org.valkyrienskies") and re.search(r"(?i)(krunch|physics_api)", dep["artifactId"]) and "$" not in dep["version"]:
                    coordinates.append((dep["groupId"], dep["artifactId"], dep["version"]))
        record["sources"], sources = fetch(base + "-sources.jar", 64 * 1024 * 1024)
        if sources:
            record["source_archive"] = archive_inspection(sources, coordinate + ":sources", reports, readelf, inspect_binaries=False)
        if re.search("krunch", artifact, re.I):
            record["binary"], binary = fetch(base + ".jar")
            if binary:
                inspected = archive_inspection(binary, coordinate, reports, readelf)
                record["binary_inspection"] = inspected
                packaged_hashes = {item["sha256"] for item in packaged["native_files"]}
                record["native_hashes_matching_published_vs"] = [item["sha256"] for item in inspected["native_files"] if item["sha256"] in packaged_hashes]
        result.append(record)
        if len(visited) > 20:
            raise ValueError("Too many native dependency coordinates")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, required=True)
    parser.add_argument("--reports", type=Path, required=True)
    parser.add_argument("--readelf", type=Path, required=True)
    args = parser.parse_args()
    target = json.loads(TARGET_FILE.read_text())
    args.reports.mkdir(parents=True, exist_ok=True)
    report = {"target": target, "android_release_ready": False, "android_native_built": False, "jni_runtime_verified": False,
              "forge_startup_tested": False, "physics_simulation_tested": False, "phone_tested": False,
              "status": "audit_in_progress_no_android_build"}
    code = 0
    try:
        report["source_audit"] = source_audit(args.source.resolve(), target)
        report["ndk_readelf_version"] = subprocess.check_output([str(args.readelf), "--version"], text=True).splitlines()[0]
        artifact = target["published_artifact"]
        metadata_status, raw = fetch("https://api.modrinth.com/v2/version/" + artifact["modrinth_version"], 2 * 1024 * 1024)
        if raw is None:
            raise ValueError("Required published VS metadata unavailable")
        metadata = json.loads(raw)
        if metadata["project_id"] != artifact["project_id"] or "1.20.1" not in metadata["game_versions"] or "forge" not in metadata["loaders"]:
            raise ValueError("Wrong published VS project/loader/version")
        file = next(f for f in metadata["files"] if f["filename"] == artifact["filename"] and f["hashes"]["sha512"] == artifact["sha512"])
        report["artifact_download"], binary = fetch(file["url"])
        if binary is None or len(binary) != file["size"] or hashlib.sha512(binary).hexdigest() != artifact["sha512"]:
            raise ValueError("Required published VS artifact failed SHA-512/size validation")
        report["published_artifact"] = archive_inspection(binary, artifact["filename"], args.reports, args.readelf)
        report["maven_dependencies"] = maven_audit(target, args.reports, args.readelf, report["published_artifact"])
        report["status"] = "audit_completed_port_blocked_no_android_build"
        report["missing_work"] = ["Matching complete native physics/JNI implementation and build/dependency source with suitable rights", "Genuine NDK/Bionic build with verified provenance and Android-compatible dependency closure", "Core/loader integration and actual Java 17 JNI initialization on Android", "Forge startup, ship/collision/movement/memory/stability tests and physical-device validation"]
    except Exception as error:
        report["status"] = "audit_failed_incomplete_evidence"
        report["error"] = str(error)
        code = 1
    finally:
        (args.reports / "vs-android-audit.json").write_text(json.dumps(report, indent=2) + "\n")
        summary = {key: report[key] for key in ("status", "android_release_ready", "android_native_built", "jni_runtime_verified", "phone_tested")}
        if "error" in report:
            summary["error"] = report["error"]
        if "published_artifact" in report:
            summary["native_methods"] = len(report["published_artifact"]["native_methods"])
            summary["natives"] = [{key: n[key] for key in ("path", "sha256", "needed", "static_blockers") if key in n} for n in report["published_artifact"]["native_files"]]
        if "maven_dependencies" in report:
            summary["maven"] = [{"coordinate": m["coordinate"], "pom_http": m["pom"].get("http"), "sources_http": m["sources"].get("http"), "licences": m.get("declared_licences", []), "cpp_entries": m.get("source_archive", {}).get("cpp_source_entries", []), "matching_native_hashes": m.get("native_hashes_matching_published_vs", [])} for m in report["maven_dependencies"]]
        text = json.dumps(summary)
        print(text)
        escaped = text[:20000].replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
        print(f"::{'error' if code else 'notice'} title=VS audit ONLY - no Android build::{escaped}")
        for native in summary.get("natives", []):
            message = json.dumps(native).replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
            print(f"::notice title=VS native ELF audit::{message}")
        for coordinate in summary.get("maven", []):
            message = json.dumps(coordinate).replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
            print(f"::notice title=VS dependency source audit::{message}")
    return code


if __name__ == "__main__":
    raise SystemExit(main())
