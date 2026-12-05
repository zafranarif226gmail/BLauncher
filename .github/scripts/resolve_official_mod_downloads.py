"""Resolve official Forge 1.20.1 JAR links; verify files, never rehost/install them."""
import hashlib
import html
import io
import json
from pathlib import Path
import re
import tomllib
import urllib.parse
import zipfile

from audit_vs_android import fetch

PROJECTS = {
    "Create": "create", "Trackwork": "trackwork", "Valkyrien Skies": "valkyrien-skies",
    "Clockwork": "84USeAvk", "Eureka Ships": "EO8aSHxh",
    "Architectury API": "architectury-api", "Kotlin for Forge": "ordsPcFz",
}

# Exact required dependency observed in official Clockwork version 59xsEihl.
PINNED = {"Kelvin (Clockwork dependency)": ("dJYaD0al", "ksuir4gC")}


def choose_version(versions):
    compatible = [v for v in versions if "1.20.1" in v.get("game_versions", []) and "forge" in v.get("loaders", [])]
    stable = [v for v in compatible if v.get("version_type") == "release"]
    if not stable:
        raise ValueError("No official stable Forge 1.20.1 release found; do not silently substitute a beta")
    return max(stable, key=lambda v: v["date_published"])


def select_file(version):
    files = version["files"]
    primary = [f for f in files if f.get("primary")]
    selected = primary[0] if len(primary) == 1 else files[0] if len(files) == 1 else None
    if not selected or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._+() -]{0,199}\.jar", selected["filename"]):
        raise ValueError("No unambiguous safe official JAR")
    url = urllib.parse.urlsplit(selected["url"])
    if url.scheme != "https" or url.hostname != "cdn.modrinth.com" or url.username or url.port:
        raise ValueError("Wrong official file host")
    if not re.fullmatch(r"[a-f0-9]{128}", selected["hashes"].get("sha512", "")):
        raise ValueError("Missing SHA-512")
    return selected


def resolve(name, project, version_id=None):
    query = urllib.parse.urlencode({"loaders": '["forge"]', "game_versions": '["1.20.1"]'})
    endpoint = f"https://api.modrinth.com/v2/version/{version_id}" if version_id else f"https://api.modrinth.com/v2/project/{project}/version?{query}"
    metadata, raw = fetch(endpoint, limit=8 * 1024 * 1024)
    if metadata["http"] != 200:
        raise ValueError(f"Official metadata unavailable: {metadata}")
    version = json.loads(raw) if version_id else choose_version(json.loads(raw))
    if version_id and (version.get("id") != version_id or version.get("project_id") != project or
                       "1.20.1" not in version.get("game_versions", []) or "forge" not in version.get("loaders", [])):
        raise ValueError("Pinned official dependency identity/platform mismatch")
    file = select_file(version)
    downloaded, blob = fetch(file["url"])
    if downloaded["http"] != 200 or len(blob) != file["size"] or hashlib.sha512(blob).hexdigest() != file["hashes"]["sha512"]:
        raise ValueError("Official download failed SHA-512/size validation")
    with zipfile.ZipFile(io.BytesIO(blob)) as jar:
        if jar.testzip() is not None:
            raise ValueError("Corrupt official JAR")
        if "META-INF/mods.toml" in jar.namelist():
            metadata = tomllib.loads(jar.read("META-INF/mods.toml").decode())
        elif name == "Kotlin for Forge" and any(
                path.startswith("META-INF/services/") or path == "META-INF/jarjar/metadata.json" for path in jar.namelist()):
            # A Forge language-provider distribution need not be a root @Mod JAR.
            metadata = {"kind": "Forge language-provider/container, not a root mod",
                        "service_entries": [path for path in jar.namelist() if path.startswith("META-INF/services/")],
                        "jarjar_metadata": json.loads(jar.read("META-INF/jarjar/metadata.json")) if "META-INF/jarjar/metadata.json" in jar.namelist() else None}
        else:
            raise ValueError("Missing expected Forge mod/provider metadata")
        root_natives = [path for path in jar.namelist() if path.endswith((".so", ".dll", ".dylib"))]
    return {"name": name, "selection": "Exact required Clockwork catalog dependency" if version_id else "Newest stable matching official Modrinth release", "project_id": version["project_id"], "version_id": version["id"],
            "version": version["version_number"], "version_type": version["version_type"],
            "catalog_dependencies": version.get("dependencies", []),
            "date_published": version["date_published"], "loaders": version["loaders"], "game_versions": version["game_versions"],
            "file": file, "download_sha512_and_size_verified": True,
            "forge_metadata": metadata, "root_native_entries": root_natives,
            "origin": "Unmodified official author-published JAR; NOT rebuilt or rehosted by BLauncher.",
            "android_verified": False, "installed": False}


def main():
    output = Path("official-mod-downloads")
    output.mkdir(exist_ok=False)
    report = {"scope": "Official stable Forge 1.20.1 files, NOT a resolved/tested modpack or Android port.",
              "android_verified": False, "installed": False, "downloads": [], "errors": {}}
    targets = [(name, project, None) for name, project in PROJECTS.items()] + [(name, project, version) for name, (project, version) in PINNED.items()]
    for name, project, version in targets:
        try:
            row = resolve(name, project, version)
            report["downloads"].append(row)
            message = json.dumps(row).replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
            print(f"::notice title=Official JAR {name}::{message}")
        except Exception as error:
            report["errors"][name] = str(error)
            message = str(error).replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
            print(f"::warning title=Official JAR unavailable {name}::{message}")
    (output / "downloads.json").write_text(json.dumps(report, indent=2) + "\n")
    warning = ("These are OFFICIAL ORIGINAL Forge 1.20.1 JARs, not BLauncher rebuilds or Android ports. "
               "Valkyrien Skies contains desktop native physics and is NOT Android-compatible. "
               "Do not bypass native checks. Mods have additional dependencies; these independently latest "
               "versions have NOT been tested together or against Forge 47.4.2. Nothing is installed.")
    rows = "".join(f'<tr><td>{html.escape(row["name"])}</td><td>{html.escape(row["version"])}</td>'
                   f'<td><a href="{html.escape(row["file"]["url"], quote=True)}">{html.escape(row["file"]["filename"])}</a></td></tr>'
                   for row in report["downloads"])
    document = ('<!doctype html><html lang="en"><meta charset="utf-8"><title>Official Forge JAR links</title>'
                '<meta name="viewport" content="width=device-width, initial-scale=1">'
                '<style>body{font:17px system-ui;max-width:1000px;margin:32px auto;padding:16px}td,th{padding:12px;text-align:left}table{border-collapse:collapse}tr{border-bottom:1px solid #ccc}a{overflow-wrap:anywhere}</style>'
                '<h1>Official Forge 1.20.1 JAR links</h1><p>' + html.escape(warning) + '</p>'
                '<p>Each listed file was downloaded in the verification job and matched its official SHA-512 and size. '
                'Files link directly to the author publication on Modrinth; this page does not rehost them.</p>'
                '<table><tr><th>Mod</th><th>Version</th><th>Download JAR</th></tr>' + rows + '</table></html>')
    (output / "index.html").write_text(document)
    if report["errors"]:
        raise SystemExit("Some official downloads could not be verified; see downloads.json")


if __name__ == "__main__":
    main()
