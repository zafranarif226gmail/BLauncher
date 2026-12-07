import contextlib
import importlib.util
import io
import json
from pathlib import Path
import struct
import tempfile
import unittest
from unittest.mock import patch
import zipfile

from package_mod_download import package

MODULE = Path(__file__).with_name("build_mod_sources.py")
SPEC = importlib.util.spec_from_file_location("mod_source_build", MODULE)
build = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(build)


class ModSourceBuildTest(unittest.TestCase):
    def make_jar(self, root, spec, major=61, desktop=False, dependency=True, version="1.0-blauncher-prep.1", mod_id=None):
        path = Path(root) / "mod.jar"
        meta = f'''modLoader="javafml"
loaderVersion="[47,)"
[[mods]]
modId="{mod_id or spec['mod_id']}"
version="{version}"
'''
        if dependency:
            meta += f'''[[dependencies.{spec['mod_id']}]]
modId="valkyrienskies"
mandatory=true
versionRange="[2.4.11,)"
'''
        with zipfile.ZipFile(path, "w") as jar:
            jar.writestr("META-INF/mods.toml", meta)
            # Synthetic inspection fixture, not executable bytecode or a real mod build.
            jar.writestr(spec["class_prefix"] + "Fixture.class", b"\xca\xfe\xba\xbe" + struct.pack(">HH", 0, major) + (b"java/awt/Point" if desktop else b"fixture"))
        return path

    def test_inspection_records_scope_and_distinct_version(self):
        _, spec = build.load_spec("clockwork")
        with tempfile.TemporaryDirectory() as root:
            result = build.inspect_jar(self.make_jar(root, spec), spec)
        self.assertEqual(result["mod_class_count"], 1)
        self.assertEqual(result["direct_desktop_ui_references"], [])
        self.assertIn("unverified", result["scope"])
        self.assertEqual(len(result["sha256"]), 64)

    def test_inspection_rejects_wrong_version_mod_java_and_desktop_dependency(self):
        _, spec = build.load_spec("clockwork")
        for override in ({"major": 65}, {"desktop": True}, {"dependency": False}, {"mod_id": "different"}, {"version": "0.5.7.2"}):
            with self.subTest(override=override), tempfile.TemporaryDirectory() as root:
                with self.assertRaises(ValueError):
                    build.inspect_jar(self.make_jar(root, spec, **override), spec)

    def test_pins_and_android11_contract_do_not_claim_gameplay(self):
        data = json.loads(build.MANIFEST.read_text())
        self.assertEqual(set(data["mods"]), {"clockwork", "trackwork", "eureka"})
        self.assertFalse(data["target"]["android_gameplay_verified"])
        self.assertTrue(data["target"]["valkyrien_skies_android_physics_required"])
        for mod in data["mods"]:
            target, spec = build.load_spec(mod)
            self.assertEqual(target["minimum_android_api"], 30)
            self.assertEqual(target["java"], 17)
            self.assertNotIn("publish", " ".join(spec["tasks"]))
        # This standalone source-build contract must not depend on the removed app preset.
        for field, invalid in (("minimum_android_api", 29), ("java", 21)):
            with self.subTest(field=field), tempfile.TemporaryDirectory() as root:
                changed = json.loads(build.MANIFEST.read_text())
                changed["target"][field] = invalid
                manifest = Path(root) / "source-builds.json"
                manifest.write_text(json.dumps(changed))
                with patch.object(build, "MANIFEST", manifest), self.assertRaisesRegex(ValueError, "Unexpected Android"):
                    build.load_spec("clockwork")

    def test_download_packaging_preserves_identity_not_android_claim(self):
        _, spec = build.load_spec("eureka")
        with tempfile.TemporaryDirectory() as root:
            source = Path(root) / "source"
            reports = Path(root) / "reports"
            jars = source / spec["jar_directory"]
            jars.mkdir(parents=True)
            reports.mkdir()
            jar = self.make_jar(jars, spec)
            (source / "LICENSE").write_bytes((build.ROOT / "third_party/mods/licenses/Apache-2.0.txt").read_bytes())
            result = {"status": "source_build_passed_not_android_verified", "commit": spec["commit"], "output": build.inspect_jar(jar, spec)}
            (reports / "source-build.json").write_text(json.dumps(result))
            output = Path(root) / "download"
            with contextlib.redirect_stdout(io.StringIO()):
                package("eureka", source, reports, output)
            self.assertEqual((output / jar.name).read_bytes(), jar.read_bytes())
            self.assertIn("NOT verified Android", (output / "READ-ME-FIRST.txt").read_text())
            with self.assertRaises(FileExistsError):
                package("eureka", source, reports, output)
            result["output"]["sha256"] = "bad"
            (reports / "source-build.json").write_text(json.dumps(result))
            with self.assertRaisesRegex(ValueError, "Changed output"):
                package("eureka", source, reports, Path(root) / "other")

    def test_clockwork_external_architectury_is_required_not_bundled(self):
        _, spec = build.load_spec("clockwork")
        for required, bundled in [(True, False), (False, False), (True, True)]:
            with self.subTest(required=required, bundled=bundled), tempfile.TemporaryDirectory() as root:
                source, reports, output = [Path(root) / name for name in ("source", "reports", "download")]
                jars = source / spec["jar_directory"]
                jars.mkdir(parents=True)
                reports.mkdir()
                fixture = self.make_jar(jars, spec, version="0.5.7.2-blauncher-prep.1-external-architectury")
                # Rebuild the synthetic ZIP rather than append duplicate metadata entries.
                with zipfile.ZipFile(fixture) as jar:
                    entries = {item.filename: jar.read(item) for item in jar.infolist()}
                if required:
                    entries["META-INF/mods.toml"] += b'\n[[dependencies.vs_clockwork]]\nmodId="architectury"\nmandatory=true\nversionRange="[9.1.12,)"\n'
                if bundled:
                    entries["META-INF/jars/architectury-forge-9.1.12.jar"] = b"synthetic fixture, never executed"
                with zipfile.ZipFile(fixture, "w") as jar:
                    for name, raw in entries.items():
                        jar.writestr(name, raw)
                (source / "LICENSE").write_bytes((build.ROOT / "third_party/mods/licenses/Apache-2.0.txt").read_bytes())
                result = {"status": "source_build_passed_not_android_verified", "commit": spec["commit"], "output": build.inspect_jar(fixture, spec)}
                (reports / "source-build.json").write_text(json.dumps(result))
                if required and not bundled:
                    with contextlib.redirect_stdout(io.StringIO()):
                        package("clockwork", source, reports, output)
                    self.assertEqual((output / fixture.name).read_bytes(), fixture.read_bytes())
                else:
                    with self.assertRaises(ValueError):
                        package("clockwork", source, reports, output)
                    self.assertFalse(output.exists())

    def test_trackwork_distribution_blocked_before_reading_or_copying(self):
        with tempfile.TemporaryDirectory() as root:
            path = Path(root)
            with self.assertRaisesRegex(ValueError, "ARR assets"):
                package("trackwork", path, path, path / "output")
            self.assertFalse((path / "output").exists())

    def test_wrong_source_checkout_fails_before_build_or_patching(self):
        with tempfile.TemporaryDirectory() as root, contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            reports = Path(root) / "reports"
            result = build.run_build("clockwork", build.ROOT, reports)
            report = json.loads((reports / "source-build.json").read_text())
        self.assertEqual(result, 1)
        self.assertEqual(report["status"], "failed")
        self.assertFalse(report["android_gameplay_verified"])
        self.assertFalse(report["public_jar_release"])
        self.assertIn("pinned source commit", report["error"])


if __name__ == "__main__":
    unittest.main()
