#!/usr/bin/env python3
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import ci_diagnostics as diag


class CiDiagnosticsTest(unittest.TestCase):
    def test_flutter_machine_parsing_and_comment(self):
        events = [
            {"type": "suite", "suite": {"id": 0, "path": "/ws/ui/test/settings_test.dart"}},
            {
                "type": "testStart",
                "test": {
                    "id": 1,
                    "name": "settings save shows confirmation",
                    "suiteID": 0,
                    "line": 42,
                    "root_url": "file:///ws/ui/test/settings_test.dart",
                },
            },
            {
                "type": "testStart",
                "test": {"id": 2, "name": "passing case", "suiteID": 0, "line": 10},
            },
            {"type": "testDone", "testID": 2, "result": "success", "hidden": False},
            {
                "type": "error",
                "testID": 1,
                "error": "Expected: exactly one matching candidate\n  Actual: _TextFinder:<zero>\n"
                + "\n".join(f"frame {i} package:test internal" for i in range(50)),
                "stackTrace": "test/settings_test.dart 44:9 main.<fn>\npackage:test runner frame\n",
            },
            {"type": "testDone", "testID": 1, "result": "failure", "hidden": False},
            {"type": "done", "success": False},
        ]
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            jsonl = tmp_path / "events.jsonl"
            jsonl.write_text("\n".join(json.dumps(e) for e in events), encoding="utf-8")
            result = diag.parse_flutter_machine(jsonl, Path("/ws"))
            self.assertEqual(result["passed"], 1)
            self.assertEqual(len(result["failed"]), 1)
            row = result["failed"][0]
            self.assertEqual(row["path"], "ui/test/settings_test.dart")
            self.assertEqual(row["line"], 42)
            self.assertFalse(result["success"])

            md = tmp_path / "report.md"
            proc = subprocess.run(
                [
                    sys.executable,
                    str(Path(diag.__file__)),
                    "flutter-test",
                    "--jsonl",
                    str(jsonl),
                    "--workspace",
                    "/ws",
                    "--md-out",
                    str(md),
                ],
                capture_output=True,
                text=True,
                check=True,
            )
            self.assertIn("::error file=ui/test/settings_test.dart,line=42::", proc.stdout)
            report = md.read_text(encoding="utf-8")
            self.assertIn("1 passed, 1 failed", report)
            self.assertIn("settings save shows confirmation", report)
            self.assertIn("zero", report)
            self.assertNotIn("frame 49", report)

            comments = diag.compose_comments(
                [("ci-flutter-test", report)],
                "https://github.com/o/r/actions/runs/1",
                ["**Flutter test:** 1 passed, 1 failed."],
            )
            self.assertEqual(len(comments), 1)
            self.assertTrue(comments[0].startswith(diag.MARKER_PREFIX + ":1 -->"))
            self.assertIn("actions/runs/1", comments[0])
            self.assertIn("settings save shows confirmation", comments[0])
            self.assertLess(len(comments[0]), diag.MAX_COMMENT_CHARS)

    def test_multi_part_packing_never_splits_entries_or_fences(self):
        blocks = []
        for index in range(200):
            blocks.append(
                f"\n### `test/file_{index // 5}_test.dart` (5 failed)\n\n"
                f"- **case number {index}** (`file_test.dart:{index}`)\n\n"
                "  ```text\nExpected: ### not a heading\n  Actual: - **not an entry**\n  ```\n"
                + ("padding\n" * 40)
            )
        report = "## Flutter test\n\n**Flutter test: 0 passed, 200 failed.**\n" + "".join(blocks)
        comments = diag.compose_comments(
            [("ci-flutter-test", report)], "https://example.invalid/run"
        )
        self.assertGreater(len(comments), 1)
        rejoined = "\n".join(comments)
        for index in range(200):
            self.assertIn(f"case number {index}", rejoined)
        for number, comment in enumerate(comments, start=1):
            self.assertTrue(comment.startswith(f"{diag.MARKER_PREFIX}:{number} -->"))
            self.assertLessEqual(len(comment), 65_536)
            # Fences must remain balanced within each comment part.
            self.assertEqual(comment.count("```") % 2, 0)

    def test_gradle_diagnostics(self):
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            log = tmp_path / "gradle.log"
            log.write_text(
                "\n".join(
                    [
                        "> Task :app:compileProductionStandardReleaseKotlin FAILED",
                        "e: file:///ws/app/src/main/java/com/clawbot/ai/Foo.kt:12:5 Unresolved reference: bar",
                        "* What went wrong:",
                        "Execution failed for task ':app:compileProductionStandardReleaseKotlin'.",
                        "> A failure occurred while executing compile",
                    ]
                ),
                encoding="utf-8",
            )
            md = tmp_path / "gradle.md"
            proc = subprocess.run(
                [
                    sys.executable,
                    str(Path(diag.__file__)),
                    "gradle",
                    "--log",
                    str(log),
                    "--workspace",
                    "/ws",
                    "--md-out",
                    str(md),
                ],
                capture_output=True,
                text=True,
                check=True,
            )
            self.assertIn("Unresolved reference: bar", proc.stdout)
            report = md.read_text(encoding="utf-8")
            self.assertIn("app/src/main/java/com/clawbot/ai/Foo.kt:12:", report)
            self.assertIn("What went wrong", report)


    def test_load_failures_deduplicate_compiler_errors_without_truncation(self):
        long_prefix = "Compilation failed for testPath=x: " + ("context " * 120)
        errors = (
            long_prefix
            + "lib/a.dart:10:2: Error: First shared error\n"
            + "lib/b.dart:20:4: Error: Second error beyond the old excerpt limit\n"
        )
        events = []
        for suite_id in range(3):
            events.append({"type": "suite", "suite": {"id": suite_id, "path": f"/ws/ui/test/s{suite_id}_test.dart"}})
            events.append({
                "type": "testStart",
                "test": {"id": suite_id + 1, "name": f"loading /ws/ui/test/s{suite_id}_test.dart", "suiteID": suite_id},
            })
            events.append({"type": "error", "testID": suite_id + 1, "error": f'Failed to load "s{suite_id}":\n' + errors, "stackTrace": ""})
            events.append({"type": "testDone", "testID": suite_id + 1, "result": "failure", "hidden": False})
        events.append({"type": "done", "success": False})
        with tempfile.TemporaryDirectory() as tmp:
            jsonl = Path(tmp) / "load.jsonl"
            jsonl.write_text("\n".join(json.dumps(e) for e in events), encoding="utf-8")
            result = diag.parse_flutter_machine(jsonl, Path("/ws"))
            self.assertEqual(len(result["failed"]), 3)
            header, blocks = diag.flutter_report_parts(result)
            self.assertIn("3 suite(s) failed to compile/load", header)
            report = header + "".join(blocks)
            self.assertIn("2 unique diagnostic(s)", report)
            self.assertEqual(report.count("First shared error"), 1)
            self.assertIn("Second error beyond the old excerpt limit", report)
            annotations = diag.flutter_annotations(result)
            self.assertEqual(
                [(a[0], a[1]) for a in annotations],
                [("ui/lib/a.dart", 10), ("ui/lib/b.dart", 20)],
            )

    def test_check_run_summary_targets_matching_job(self):
        calls = []

        def fake_api(token, method, url, payload=None):
            calls.append((method, url, payload))
            if method == "GET":
                return {
                    "jobs": [
                        {"name": "other", "run_attempt": 1, "check_run_url": "https://api.github.com/repos/o/r/check-runs/1"},
                        {"name": "build", "run_attempt": 2, "check_run_url": "https://api.github.com/repos/o/r/check-runs/2"},
                        {"name": "build", "run_attempt": 1, "check_run_url": "https://api.github.com/repos/o/r/check-runs/3"},
                    ]
                }, {}
            return None, {}

        original = diag.api_request
        diag.api_request = fake_api
        saved = {k: diag.os.environ.get(k) for k in ("GITHUB_TOKEN", "GITHUB_RUN_ATTEMPT")}
        diag.os.environ["GITHUB_TOKEN"] = "test-token"
        diag.os.environ["GITHUB_RUN_ATTEMPT"] = "2"
        try:
            diag.publish_check_run_summary("o/r", "99", "build", "ClawBot release APK verified", "| a | b |", "")
        finally:
            diag.api_request = original
            for key, value in saved.items():
                if value is None:
                    diag.os.environ.pop(key, None)
                else:
                    diag.os.environ[key] = value
        self.assertEqual(calls[1][0], "PATCH")
        self.assertTrue(calls[1][1].endswith("/check-runs/2"))
        self.assertEqual(calls[1][2]["output"]["title"], "ClawBot release APK verified")
        self.assertNotIn("text", calls[1][2]["output"])

    def test_check_run_summary_labels_failure_log(self):
        calls = []

        def fake_api(token, method, url, payload=None):
            calls.append((method, url, payload))
            if method == "GET":
                return {
                    "jobs": [
                        {"name": "build", "run_attempt": 1, "check_run_url": "https://api.github.com/repos/o/r/check-runs/7"},
                    ]
                }, {}
            return None, {}

        original = diag.api_request
        diag.api_request = fake_api
        saved = {k: diag.os.environ.get(k) for k in ("GITHUB_TOKEN", "GITHUB_RUN_ATTEMPT")}
        diag.os.environ["GITHUB_TOKEN"] = "test-token"
        diag.os.environ["GITHUB_RUN_ATTEMPT"] = "1"
        try:
            diag.publish_check_run_summary(
                "o/r",
                "99",
                "build",
                "ClawBot release verification failed",
                "verification failed",
                "Unexpected applicationId 'x'",
                log_label="APK verification log",
            )
        finally:
            diag.api_request = original
            for key, value in saved.items():
                if value is None:
                    diag.os.environ.pop(key, None)
                else:
                    diag.os.environ[key] = value
        text = calls[1][2]["output"]["text"]
        self.assertTrue(text.startswith("### APK verification log\n"))
        self.assertIn("Unexpected applicationId 'x'", text)




class CiDiagnosticsFocusTest(unittest.TestCase):
    def test_repo_frame_survives_framework_frames_and_long_output(self):
        error = "Bad state: No element"
        stack = (
            "#0      Iterable.last (dart:core/iterable.dart:679:7)\n"
            "#1      _LastFinderMixin.filter (package:flutter_test/src/finders.dart:1410:28)\n"
            "#2      _FinderBase.apply (package:flutter_test/src/finders.dart:100:5)\n"
            "#3      main.<anonymous closure> (file:///w/ClawBot/ui/test/features/x/foo_test.dart:812:9)\n"
            + "\n".join(f"#{i} package:test internal" for i in range(4, 40))
        )
        excerpt = diag.block_excerpt(error, stack, max_lines=8, max_chars=700)
        self.assertIn("foo_test.dart:812:9", excerpt)

        out = "\n".join(
            ["══╡ EXCEPTION ╞═", "The following StateError was thrown:", "Bad state: No element"]
            + [f"noise {i} " + "x" * 120 for i in range(30)]
            + ["#1 package:flutter_test/src/controller.dart:887:30",
               "#3 tapVisible (file:///w/ClawBot/ui/test/features/x/foo_test.dart:77:5)"]
        )
        focused = diag.focus_output(out)
        self.assertLessEqual(len(focused), 900)
        self.assertIn("Bad state: No element", focused)
        self.assertIn("foo_test.dart:77:5", focused)

class CiDiagnosticsRenderFlexTest(unittest.TestCase):
    def test_renderflex_creator_surfaces_product_row(self):
        out = (
            "══╡ EXCEPTION CAUGHT BY RENDERING LIBRARY ╞════\n"
            "The following assertion was thrown during layout:\n"
            "A RenderFlex overflowed by 51 pixels on the right.\n"
            + "\n".join(f"diagnostic noise {i} " + "y" * 140 for i in range(40))
            + "\nThe relevant error-causing widget was:\n"
            "  Row file:///w/ClawBot/ui/lib/features/home/pages/agent/na_composio_page.dart:412:12\n"
            "  more context\n"
        )
        focused = diag.focus_output(out)
        self.assertIn("RenderFlex overflowed by 51 pixels", focused)
        self.assertIn("na_composio_page.dart:412:12", focused)
        self.assertLessEqual(len(focused), 1100)

    def test_headline_only_overflow_preserves_assertion_context(self):
        out = (
            "Expected: null\n"
            "Actual: FlutterError:<A RenderFlex overflowed by 51 pixels on the right.>\n"
            "Which: is not null\n"
        )
        self.assertEqual(diag.renderflex_creator(out), [])
        focused = diag.focus_output(out)
        self.assertIn("Expected: null", focused)
        self.assertIn("Actual: FlutterError", focused)
        self.assertIn("Which: is not null", focused)


class CiDiagnosticsOverflowSitesTest(unittest.TestCase):
    def test_renderflex_locations_from_stderr(self):
        stderr = (
            "The following assertion was thrown during layout:\n"
            "A RenderFlex overflowed by 51 pixels on the right.\n"
            "The relevant error-causing widget was:\n"
            "  Row\n"
            "  Row:file:///w/ClawBot/ui/lib/features/home/pages/agent/na_events.dart:210:14\n"
            "#4 main.<fn> (file:///w/ClawBot/ui/test/foo_test.dart:136:7)\n"
        )
        sites = diag.renderflex_locations(stderr, stderr)
        self.assertEqual(len(sites), 1)
        self.assertIn("na_events.dart:210:14", sites[0])
        self.assertIn("51 pixels", sites[0])


class CiDiagnosticsJunitTest(unittest.TestCase):
    def test_gradle_junit_xml_surfaces_assertion_and_source_line(self):
        with tempfile.TemporaryDirectory() as tmp:
            workspace = Path(tmp) / "ws"
            source = (
                workspace
                / "app/src/test/java/com/clawbot/ai/media/PlatformMediaGatewayTest.kt"
            )
            source.parent.mkdir(parents=True)
            source.write_text(
                "package com.clawbot.ai.media\n\n"
                "class PlatformMediaGatewayTest {\n"
                "  @Test\n"
                "  fun `maps stable messages`() {\n"
                "    assertEquals(\"old\", \"new\")\n"
                "  }\n"
                "}\n",
                encoding="utf-8",
            )
            results = workspace / "app/build/test-results/testDevelopStandardDebugUnitTest"
            results.mkdir(parents=True)
            (results / "TEST-com.clawbot.ai.media.PlatformMediaGatewayTest.xml").write_text(
                """<?xml version="1.0" encoding="UTF-8"?>
<testsuite tests="1" failures="1">
  <testcase classname="com.clawbot.ai.media.PlatformMediaGatewayTest" name="maps stable messages">
    <failure message="expected:&lt;old&gt; but was:&lt;new&gt;" type="org.junit.ComparisonFailure">org.junit.ComparisonFailure: expected:&lt;old&gt; but was:&lt;new&gt;
    at org.junit.Assert.assertEquals(Assert.java:117)
    at com.clawbot.ai.media.PlatformMediaGatewayTest.maps stable messages(PlatformMediaGatewayTest.kt:6)
</failure>
  </testcase>
</testsuite>
""",
                encoding="utf-8",
            )
            log = Path(tmp) / "gradle.log"
            log.write_text(
                "com.clawbot.ai.media.PlatformMediaGatewayTest > maps stable messages FAILED\n"
                "> Task :app:testDevelopStandardDebugUnitTest FAILED\n",
                encoding="utf-8",
            )
            md = Path(tmp) / "gradle.md"
            proc = subprocess.run(
                [
                    sys.executable,
                    str(Path(diag.__file__)),
                    "gradle",
                    "--log",
                    str(log),
                    "--workspace",
                    str(workspace),
                    "--test-results",
                    str(results),
                    "--md-out",
                    str(md),
                ],
                capture_output=True,
                text=True,
                check=True,
            )
            report = md.read_text(encoding="utf-8")
            self.assertIn("Android unit test failures (1)", report)
            self.assertIn("expected:<old> but was:<new>", report)
            self.assertIn("PlatformMediaGatewayTest.kt:5", report)
            findings = report.split("### Android unit test failures", 1)[0]
            self.assertEqual(findings.count("maps stable messages FAILED"), 1)
            self.assertIn("PlatformMediaGatewayTest.kt,line=5", proc.stdout)

    def test_renderflex_locations_include_jsonl_output_and_non_json(self):
        output = (
            "A RenderFlex overflowed by 72 pixels on the right.\n"
            "The relevant error-causing widget was:\n"
            "  Row:file:///w/ClawBot/ui/lib/features/chat/run_header.dart:148:17\n"
        )
        non_json = (
            "A RenderFlex overflowed by 55 pixels on the bottom.\n"
            "  Column:file:///w/ClawBot/ui/lib/features/my/account.dart:1240:14\n"
        )
        result = {
            "passed": 0,
            "skipped": 0,
            "total_done": 1,
            "failed": [
                {
                    "name": "layout",
                    "path": "ui/test/layout_test.dart",
                    "line": 10,
                    "error": "Test failed",
                    "stack": "",
                    "output": output,
                }
            ],
            "non_json": [non_json],
            "stderr": "",
        }
        _, blocks = diag.flutter_report_parts(result)
        report = "".join(blocks)
        self.assertIn("run_header.dart:148:17", report)
        self.assertIn("72 pixels", report)
        self.assertIn("account.dart:1240:14", report)
        self.assertIn("55 pixels", report)


if __name__ == "__main__":
    unittest.main()
