#!/usr/bin/env python3
"""iOS archive 서명 설정 규칙 시험 (secbrief #306): python3 -m unittest discover -s .github/scripts -p 'test_ios_release_signing.py'"""
import plistlib
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from ios_release_rules import assign_profile_to_app_targets, development_team_override  # noqa: E402

BUNDLE_ID = "kr.suhsaechan.secbrief"


def configuration(bundle_id: str, extra: str = "") -> str:
    return (
        "\t\t\tisa = XCBuildConfiguration;\n\t\t\tbuildSettings = {\n"
        f"{extra}\t\t\t\tLD_RUNPATH_SEARCH_PATHS = (\n\t\t\t\t\t\"$(inherited)\",\n\t\t\t\t);\n"
        f"\t\t\t\tPRODUCT_BUNDLE_IDENTIFIER = {bundle_id};\n\t\t\t}};\n\t\t\tname = Release;\n"
    )


class SigningRuleTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.export_options = Path(self.directory.name) / "ExportOptions.plist"
        self.project = Path(self.directory.name) / "project.pbxproj"

    def write_export_options(self, **values):
        self.export_options.write_bytes(plistlib.dumps(values))

    def test_team_id_becomes_development_team(self):
        self.write_export_options(teamID="TEAM123456")
        self.assertEqual(development_team_override(self.export_options), ["DEVELOPMENT_TEAM=TEAM123456"])

    def test_missing_team_or_file_gives_no_override(self):
        self.assertEqual(development_team_override(self.export_options), [])
        self.write_export_options(method="app-store")
        self.assertEqual(development_team_override(self.export_options), [])

    def test_profile_is_written_only_into_app_target(self):
        self.write_export_options(provisioningProfiles={BUNDLE_ID: "App Store Profile"})
        other = configuration("org.cocoapods.Other")
        self.project.write_text(configuration(BUNDLE_ID) + other, encoding="utf-8")
        self.assertTrue(assign_profile_to_app_targets("App Store Profile", self.export_options, self.project))
        written = self.project.read_text(encoding="utf-8")
        self.assertEqual(written.count('PROVISIONING_PROFILE_SPECIFIER = "App Store Profile";'), 1)
        self.assertTrue(written.endswith(other))

    def test_existing_profile_line_is_replaced(self):
        self.write_export_options(provisioningProfiles={BUNDLE_ID: "New"})
        self.project.write_text(
            configuration(f'"{BUNDLE_ID}"', '\t\t\t\tPROVISIONING_PROFILE_SPECIFIER = Old;\n'), encoding="utf-8")
        self.assertTrue(assign_profile_to_app_targets("New", self.export_options, self.project))
        written = self.project.read_text(encoding="utf-8")
        self.assertNotIn("Old", written)
        self.assertEqual(written.count("PROVISIONING_PROFILE_SPECIFIER"), 1)

    def test_no_matching_target_keeps_project_unchanged(self):
        self.write_export_options(provisioningProfiles={BUNDLE_ID: "Profile"})
        self.project.write_text(configuration("kr.example.other"), encoding="utf-8")
        self.assertFalse(assign_profile_to_app_targets("Profile", self.export_options, self.project))
        self.assertEqual(self.project.read_text(encoding="utf-8"), configuration("kr.example.other"))


if __name__ == "__main__":
    unittest.main()
