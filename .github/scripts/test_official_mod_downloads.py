import unittest

from resolve_official_mod_downloads import choose_version, select_file


class OfficialModTest(unittest.TestCase):
    def version(self, date="2026-01-01", kind="release", mc="1.20.1", loader="forge"):
        return {"date_published": date, "version_type": kind, "game_versions": [mc], "loaders": [loader]}

    def test_newest_matching_stable_not_wrong_loader_mc_or_beta(self):
        expected = self.version("2026-02-01")
        self.assertIs(choose_version([self.version(), expected, self.version("2026-03-01", "beta"),
                                      self.version("2026-04-01", mc="1.21.1"), self.version("2026-05-01", loader="fabric")]), expected)
        with self.assertRaises(ValueError):
            choose_version([self.version(kind="beta")])

    def test_only_unambiguous_safe_official_hashed_jar(self):
        file = {"filename": "mod-1.20.1.jar", "url": "https://cdn.modrinth.com/data/example/mod.jar",
                "hashes": {"sha512": "a" * 128}, "primary": True}
        self.assertEqual(select_file({"files": [file]}), file)
        for change in ({"filename": "../evil.jar"}, {"url": "https://example.com/mod.jar"},
                       {"hashes": {}}, {"url": "https://user@cdn.modrinth.com/mod.jar"}):
            with self.subTest(change=change), self.assertRaises(ValueError):
                select_file({"files": [dict(file, **change)]})
        with self.assertRaises(ValueError):
            select_file({"files": [file, file]})


if __name__ == "__main__":
    unittest.main()
