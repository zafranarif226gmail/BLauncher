import contextlib
import importlib.util
import io
import json
from pathlib import Path
import struct
import tempfile
import unittest
import zipfile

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
        policy = (build.ROOT / "ZalithLauncher/src/main/java/com/movtery/zalithlauncher/game/download/wow/WowCatalog.kt").read_text()
        self.assertIn("require(sdk >= 30)", policy)
        self.assertIn("require(process64)", policy)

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
