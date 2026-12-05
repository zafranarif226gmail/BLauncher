"""Offline boundaries for read-only feasibility tooling; no game/native execution."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from probe_vs_port_leads import read_public


class FeasibilityToolTest(unittest.TestCase):
    def test_public_lead_reader_rejects_unapproved_origins_before_network(self):
        for url in ["http://api.modrinth.com/v2/project/valdroid", "https://example.com/",
                    "https://user@api.modrinth.com/v2/project/valdroid", "https://www.curseforge.com:443/"]:
            with self.subTest(url=url), self.assertRaises(ValueError):
                read_public(url)

    def test_source_inventory_refuses_existing_file_before_network(self):
        with tempfile.TemporaryDirectory() as temp:
            output = Path(temp) / "existing.json"
            output.write_text("preserve this")
            result = subprocess.run([sys.executable, str(Path(__file__).with_name("audit_vs_addon_requirements.py")),
                                     "--output", str(output)], capture_output=True, text=True)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("existing files are not overwritten", result.stderr)
            self.assertEqual(output.read_text(), "preserve this")

    def test_source_inventory_requires_new_json_report_not_binary_output(self):
        with tempfile.TemporaryDirectory() as temp:
            output = Path(temp) / "not-an-engine.so"
            result = subprocess.run([sys.executable, str(Path(__file__).with_name("audit_vs_addon_requirements.py")),
                                     "--output", str(output)], capture_output=True, text=True)
            self.assertNotEqual(result.returncode, 0)
            self.assertFalse(output.exists())


if __name__ == "__main__":
    unittest.main()
