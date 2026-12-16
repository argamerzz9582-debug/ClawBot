#!/usr/bin/env python3
"""Unit tests for release_apk_badging.parse_package_line / CLI."""
from __future__ import annotations

import contextlib
import importlib.util
import io
import tempfile
import unittest
from pathlib import Path

# Exact header captured from GitHub Actions release run 49780100875, where
# greedy sed extraction returned applicationId '17' from compileSdkVersionCodename.
CI_BADGING = (
    "package: name='com.clawbot.ai' versionCode='22' versionName='0.7.0.6' "
    "platformBuildVersionName='17' platformBuildVersionCode='37' "
    "compileSdkVersion='37' compileSdkVersionCodename='17'"
)

spec = importlib.util.spec_from_file_location(
    "release_apk_badging", Path(__file__).with_name("release_apk_badging.py")
)
badging = importlib.util.module_from_spec(spec)
assert spec and spec.loader
spec.loader.exec_module(badging)


class ReleaseApkBadgingTest(unittest.TestCase):
    def test_ci_header_returns_real_identity_and_version(self):
        fields = badging.parse_package_line(CI_BADGING)
        self.assertEqual(fields["name"], "com.clawbot.ai")
        self.assertEqual(fields["versionCode"], "22")
        self.assertEqual(fields["versionName"], "0.7.0.6")
        # Suffix keys remain distinct fields rather than overwriting the app.
        self.assertEqual(fields["compileSdkVersionCodename"], "17")
        self.assertEqual(fields["platformBuildVersionName"], "17")
        self.assertEqual(fields["platformBuildVersionCode"], "37")

    def test_platform_build_version_does_not_shadow_app_version(self):
        fields = badging.parse_package_line(
            "package: name='com.example.app' versionCode='7' "
            "versionName='1.2.3' platformBuildVersionCode='35' platformBuildVersionName='15'"
        )
        self.assertEqual(fields["name"], "com.example.app")
        self.assertEqual(fields["versionCode"], "7")
        self.assertEqual(fields["versionName"], "1.2.3")

    def test_version_name_with_spaces_and_extra_lines(self):
        text = (
            "package: name='com.example.app' versionCode='9' versionName='1.0 beta 2'\n"
            "application-label:'Example'\n"
            "uses-permission: name='android.permission.INTERNET'\n"
        )
        fields = badging.parse_package_line(text)
        self.assertEqual(fields["versionName"], "1.0 beta 2")
        self.assertNotIn("android.permission.INTERNET", fields.values())

    def test_rejects_non_package_header(self):
        with self.assertRaises(ValueError):
            badging.parse_package_line("sdkVersion:'24'\n")
        with self.assertRaises(ValueError):
            badging.parse_package_line("")

    def test_cli_prints_field_and_reports_missing_key(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "badging.txt"
            path.write_text(CI_BADGING + "\nuses-permission: name='x'\n", encoding="utf-8")
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                rc = badging.main([str(path), "name"])
            self.assertEqual(rc, 0)
            self.assertEqual(out.getvalue().strip(), "com.clawbot.ai")

            path.write_text("package: name='com.example.app'\n", encoding="utf-8")
            err = io.StringIO()
            with contextlib.redirect_stderr(err):
                rc = badging.main([str(path), "versionName"])
            self.assertEqual(rc, 1)
            self.assertIn("versionName", err.getvalue())


if __name__ == "__main__":
    unittest.main()
