#!/usr/bin/env python3
"""Surface GitHub Actions failure diagnostics through api.github.com only.

Sandboxed/maintainer tooling cannot always download raw Actions logs or
artifacts (those are served from non-api.github.com hosts). This helper makes
CI failures observable without log downloads by:

* parsing ``flutter test --machine`` JSON events into ``::error`` annotations
  and a grouped Markdown report;
* extracting Kotlin/Java/Dart/lint/Gradle failure lines into ``::error``
  annotations and a Markdown report;
* upserting one marked pull-request comment with those reports using only the
  standard library and the workflow's ``GITHUB_TOKEN``.

Every reporter is best-effort: reporting must never hide the real build exit
code, which the workflow preserves explicitly.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
import time
import xml.etree.ElementTree as ET
import urllib.error
import urllib.request
from pathlib import Path

MARKER_PREFIX = "<!-- clawbot-ci-diagnostics"
MARKER = MARKER_PREFIX + " -->"
MAX_COMMENT_CHARS = 60_000
MAX_ANNOTATIONS = 50
SECTION_TITLES = {
    "ci-flutter-test": "Flutter test",
    "ci-flutter-analyze": "Flutter analyze",
    "ci-gradle": "Gradle unit tests, lint and debug APK",
    "ci-release-build": "Production release APK build",
}


def escape_data(value: str) -> str:
    return value.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def escape_property(value: str) -> str:
    return (
        escape_data(value)
        .replace(":", "%3A")
        .replace(",", "%2C")
    )


def annotation(level: str, message: str, path: str = "", line: int | None = None) -> str:
    props = ""
    if path:
        props = f" file={escape_property(path)}"
        if line and line > 0:
            props += f",line={line}"
    return f"::{level}{props}::{escape_data(message)}"


def rel_path(raw: str, workspace: Path) -> str:
    if not raw:
        return ""
    value = raw
    if value.startswith("file://"):
        value = value[7:]
    value = value.replace("\\", "/")
    ws = str(workspace).replace("\\", "/").rstrip("/") + "/"
    if value.startswith(ws):
        return value[len(ws):]
    # Flutter suite paths may be relative to the ui/ directory already.
    return value.lstrip("./") if value.startswith("./") else value


def short_error(error: str, limit: int = 300) -> str:
    text = " ".join((error or "").strip().split())
    return text if len(text) <= limit else text[: limit - 1] + "…"


REPO_FRAME = re.compile(
    r"(?:[\w./-]*ui/(?:test|lib)/[\w./-]+\.dart:\d+(?::\d+)?|package:ui/[\w./-]+\.dart:\d+(?::\d+)?)"
)
SIGNAL_LINE = re.compile(
    r"^(?:Expected:|Actual:|Which:|The finder|Bad state:|StateError|"
    r".*RenderFlex overflowed|A call to (?:tap|ensureVisible)|Warning: A call to tap)",
)


def repo_source_frames(*texts: str, limit: int = 2) -> list[str]:
    """Return the first stack frames that point into this repository.

    Flutter/test-runner stacks list many package:flutter_test/package:test
    frames before the frame inside ui/test or package:ui; a naive head cut (or
    stopping at the first framework frame) discards the only actionable line.
    """
    found: list[str] = []
    for text in texts:
        for ln in (text or "").splitlines():
            stripped = ln.strip()
            if REPO_FRAME.search(stripped) and stripped not in found:
                found.append(stripped)
                if len(found) >= limit:
                    return found
    return found


def renderflex_creator(out: str) -> list[str]:
    """Extract the offending widget + product file:line from a RenderFlex dump.

    Uncaught rendering errors are forwarded through JSONL print events and
    stderr with the full creator tree. Tests that consume the error through
    ``tester.takeException()`` should ``debugPrint`` the deep error if they
    want the same diagnostics.
    """
    if "RenderFlex overflowed" not in out and "relevant error-causing widget" not in out:
        return []
    lines = out.splitlines()
    kept: list[str] = []
    saw_creator = False
    for i, ln in enumerate(lines):
        stripped = ln.strip()
        if "RenderFlex overflowed" in ln:
            kept.append(stripped[:200])
        geometry_count = sum(
            "BoxConstraints" in item or item.startswith("size: Size(") for item in kept
        )
        if (
            ("constraints: BoxConstraints" in stripped or stripped.startswith("size: Size("))
            and geometry_count < 2
            and stripped not in kept
        ):
            kept.append(stripped[:200])
        if "relevant error-causing widget" in ln:
            saw_creator = True
            for follow in lines[i : i + 4]:
                s = follow.strip()
                if s and not s.startswith("╞") and not s.startswith("═"):
                    kept.append(s[:220])
    product_frames = [frame for frame in repo_source_frames(out, limit=4) if "ui/lib/" in frame]
    for frame in product_frames:
        if frame not in kept:
            kept.append(frame[:220])
    # A one-line takeException() summary is not a creator dump. Let the normal
    # output focuser preserve Expected/Actual/context instead of replacing it
    # with just the RenderFlex headline.
    return kept if saw_creator or product_frames else []


def renderflex_locations(*texts: str) -> list[str]:
    """Deduplicate product creator frames across stderr, errors, and JSONL output."""
    locations: list[str] = []
    for text in texts:
        if not text or ("RenderFlex overflowed" not in text and "relevant error-causing widget" not in text):
            continue
        amount = ""
        m = re.search(r"A RenderFlex overflowed by ([^\n]+)", text)
        if m:
            amount = m.group(1).strip()
        for ln in text.splitlines():
            s = ln.strip()
            if s.startswith("#") or "ui/lib/" not in s or not REPO_FRAME.search(s):
                continue
            entry = f"{s[:200]} — overflowed by {amount}" if amount else s[:200]
            if entry not in locations:
                locations.append(entry)
    return locations


def focus_output(out: str, max_chars: int = 900) -> str:
    """Keep a long Flutter test-output dump actionable within a small budget."""
    creator = renderflex_creator(out)
    if creator:
        text = "\n".join(creator)
        return text if len(text) <= 1100 else text[:1099] + "…"
    if len(out) <= max_chars:
        return out
    lines = [ln.rstrip() for ln in out.splitlines()]
    head: list[str] = []
    for ln in lines:
        stripped = ln.strip()
        if not stripped:
            continue
        if stripped.startswith("══╡") or stripped.startswith("The following"):
            continue
        head.append(stripped)
        if len(head) >= 6:
            break
    kept = list(head)
    for ln in lines:
        stripped = ln.strip()
        if SIGNAL_LINE.match(stripped) and stripped not in kept:
            kept.append(stripped[:220])
    for frame in repo_source_frames(out):
        if frame not in kept:
            kept.append(frame)
    text = "\n".join(kept)
    return text if len(text) <= max_chars else text[: max_chars - 1] + "…"


def block_excerpt(error: str, stack: str = "", max_lines: int = 10, max_chars: int = 900) -> str:
    lines = [ln.rstrip() for ln in (error or "").strip().splitlines() if ln.strip()]
    repo_frames = repo_source_frames(stack, error)
    for ln in (stack or "").strip().splitlines():
        stripped = ln.strip()
        if not stripped:
            continue
        # Keep the first few stack frames for context; package:test stacks can
        # be hundreds of frames of test-runner internals. Always retain any
        # repo-local frame even when it appears below those internals.
        if "package:test" in stripped or "package:flutter_test" in stripped:
            if REPO_FRAME.search(stripped):
                lines.append(stripped)
            continue
        lines.append(stripped)
        if len(lines) >= max_lines:
            break
    for frame in repo_frames:
        if frame not in lines:
            lines.append(frame)
    text = "\n".join(lines[: max_lines + len(repo_frames)])
    return text if len(text) <= max_chars else text[: max_chars - 1] + "…"


def parse_flutter_machine(jsonl: Path, workspace: Path) -> dict:
    suites: dict[int, str] = {}
    tests: dict[int, dict] = {}
    errors: dict[int, list[tuple[str, str]]] = {}
    prints: dict[int, list[str]] = {}
    non_json: list[str] = []
    failed: dict[int, str] = {}
    done_success = True
    passed = 0
    skipped = 0
    total_done = 0

    for raw in jsonl.read_text(encoding="utf-8", errors="replace").splitlines():
        line = raw.strip()
        if not line.startswith("{"):
            non_json.append(raw.rstrip())
            continue
        try:
            event = json.loads(line)
        except json.JSONDecodeError:
            non_json.append(raw.rstrip())
            continue
        kind = event.get("type")
        if kind == "suite":
            suite = event.get("suite") or {}
            suites[suite.get("id", -1)] = suite.get("path") or ""
        elif kind == "testStart":
            test = event.get("test") or {}
            tid = test.get("id")
            if tid is not None:
                tests[tid] = test
        elif kind == "error":
            tid = event.get("testID")
            if tid is not None:
                errors.setdefault(tid, []).append(
                    (event.get("error") or "", event.get("stackTrace") or "")
                )
        elif kind == "print":
            tid = event.get("testID")
            if tid is not None:
                prints.setdefault(tid, []).append(event.get("message") or "")
        elif kind == "testDone":
            tid = event.get("testID")
            result = event.get("result")
            hidden = bool(event.get("hidden"))
            if event.get("skipped"):
                skipped += 1
            if not hidden:
                total_done += 1
            if result == "success":
                passed += 1
            elif tid is not None and (result in ("failure", "error") or tid in errors):
                failed[tid] = result or "error"
        elif kind == "done":
            done_success = bool(event.get("success"))

    # Some runners report a failing test via an error event even when testDone
    # is absent (e.g. crashes); include those too.
    for tid in errors:
        if tid in tests and tid not in failed:
            failed.setdefault(tid, "error")

    rows = []
    for tid, result in sorted(failed.items()):
        test = tests.get(tid, {})
        suite_path = suites.get(test.get("suiteID", -1), "")
        url = test.get("root_url") or test.get("url") or suite_path
        path = rel_path(url or suite_path, workspace)
        line = test.get("line") or 0
        name = test.get("name") or f"test #{tid}"
        if test.get("hidden"):
            name = f"{name} (setUpAll/tearDownAll)"
        err_list = errors.get(tid) or [("", "")]
        error, stack = err_list[0]
        messages = prints.get(tid, [])
        if len(messages) > 120:
            messages = messages[:80] + messages[-40:]
        output = "\n".join(messages)
        rows.append(
            {
                "id": tid,
                "name": name,
                "path": path,
                "line": line,
                "result": result,
                "error": error,
                "stack": stack,
                "output": output,
            }
        )
    return {
        "passed": passed,
        "skipped": skipped,
        "total_done": total_done,
        "failed": rows,
        "non_json": non_json,
        "success": done_success and not rows,
    }


COMPILE_ERROR = re.compile(r"\S+\.dart:\d+:\d+: (?:Error|Warning): [^\n]+")


def flutter_report_parts(result: dict) -> tuple[str, list[str]]:
    rows = result["failed"]
    load_rows = [r for r in rows if r["name"].startswith("loading ")]
    test_rows = [r for r in rows if not r["name"].startswith("loading ")]
    summary = (
        f"Flutter test: {result['passed']} passed, {len(rows)} failed"
        + (f", {result['skipped']} skipped" if result["skipped"] else "")
        + (f" ({len(load_rows)} suite(s) failed to compile/load)" if load_rows else "")
    )
    header = f"## Flutter test\n\n**{summary}.**\n"
    blocks: list[str] = []
    if load_rows:
        # A single lib compile error fails every importing suite. Deduplicate
        # the compiler diagnostics and never truncate them per-suite.
        unique_errors: list[str] = []
        seen: set[str] = set()
        for row in load_rows:
            full = "\n".join([row["error"], row.get("output", "")])
            matches = COMPILE_ERROR.findall(full)
            if not matches:
                first = short_error(row["error"], 500)
                matches = [first] if first else []
            for match in matches:
                if match not in seen:
                    seen.add(match)
                    unique_errors.append(match)
        block = [
            f"\n### Compilation/load failures — {len(load_rows)} test file(s), "
            f"{len(unique_errors)} unique diagnostic(s)\n\n```text\n"
        ]
        block.extend(err + "\n" for err in unique_errors)
        block.append("```\n\nAffected test files:\n")
        for row in load_rows:
            block.append(f"- `{row['path']}`\n")
        blocks.append("".join(block))
    rows = test_rows
    if not rows and not load_rows:
        blocks.append("\nJSON reporter captured no failing tests; check stderr/raw log.\n")
    elif rows:
        by_file: dict[str, list[dict]] = {}
        for row in rows:
            by_file.setdefault(row["path"] or "(unknown suite)", []).append(row)
        index_lines = [f"{len(by_file)} test file(s) with failures:\n"]
        for path in sorted(by_file):
            index_lines.append(f"- `{path}` — {len(by_file[path])}\n")
        blocks.append("\n" + "".join(index_lines))
        for path in sorted(by_file):
            file_rows = by_file[path]
            for index, row in enumerate(file_rows):
                prefix = f"\n### `{path}` ({len(file_rows)} failed)\n" if index == 0 else ""
                loc = f":{row['line']}" if row["line"] else ""
                entry = f"{prefix}\n- **{row['name']}** (`{Path(path).name}{loc}`)\n"
                excerpt = block_excerpt(row["error"], row["stack"], max_lines=8, max_chars=700)
                if excerpt:
                    entry += f"\n  ```text\n{excerpt}\n  ```\n"
                if row.get("output"):
                    out = focus_output(row["output"])
                    entry += f"\n  <details><summary>Test output</summary>\n\n  ```text\n{out}\n  ```\n\n  </details>\n"
                blocks.append(entry)
    overflow_sites = renderflex_locations(
        result.get("stderr", ""),
        *(r.get("error", "") for r in rows),
        *(r.get("output", "") for r in rows),
        *result.get("non_json", []),
    )
    if overflow_sites:
        section = ["\n### RenderFlex overflow locations\n\n```text\n"]
        section.extend(site + "\n" for site in overflow_sites[:20])
        section.append("```\n")
        blocks.append("".join(section))
    non_json = [ln for ln in result.get("non_json", []) if ln.strip()]
    if non_json and (not rows or result["total_done"] == 0):
        tail = "\n".join(non_json[-50:])
        blocks.append(f"\n**Non-JSON runner output (last 50 lines):**\n\n```text\n{tail}\n```\n")
    return header, blocks


def flutter_annotations(result: dict) -> list[tuple[str, int, str]]:
    load_rows = [r for r in result["failed"] if r["name"].startswith("loading ")]
    items: list[tuple[str, int, str]] = []
    if load_rows:
        seen: set[str] = set()
        for row in load_rows:
            full = row["error"] + "\n" + row.get("output", "")
            for match in re.finditer(
                r"(?:file://)?(\S+\.dart):(\d+):(\d+): (?:Error|Warning): ([^\n]+)", full
            ):
                if match.group(0) in seen:
                    continue
                seen.add(match.group(0))
                path = match.group(1)
                if path.startswith(("lib/", "test/")):
                    path = "ui/" + path
                items.append((path, int(match.group(2)), match.group(4)))
    else:
        for row in result["failed"]:
            items.append(
                (row["path"], row["line"], f"{row['name']} — {short_error(row['error'] or row['result'])}")
            )
    return items


def write_flutter_report(result: dict, md_out: Path, annotate: bool = True) -> None:
    header, blocks = flutter_report_parts(result)
    print(header.splitlines()[2])
    if annotate:
        items = flutter_annotations(result)
        for path, line_no, msg in items[:MAX_ANNOTATIONS]:
            print(annotation("error", msg, path, line_no))
        if len(items) > MAX_ANNOTATIONS:
            print(
                annotation(
                    "notice",
                    f"{len(items) - MAX_ANNOTATIONS} additional diagnostics are listed in the PR diagnostics comment.",
                )
            )
    md_out.write_text(header + "".join(blocks), encoding="utf-8")


KOTLIN_ERROR = re.compile(r"^e:\s+(?:file://)?(.+?):(\d+):(?:(\d+):)?\s*(.*)$")
DART_ERROR = re.compile(r"^(\S+\.dart):(\d+):(?:(\d+):)?\s*(?:Error|error):?\s*(.*)$")
JAVA_ERROR = re.compile(r"^(\S+\.java):(\d+):\s*error:\s*(.*)$")
LINT_ERROR = re.compile(r"^(\S+):(\d+):\s*Error:\s*(.*)$")
GRADLE_TEST_FAILURE = re.compile(r"^[\w.$]+Test > .+ FAILED(?:\s*\(\d+\))?$")
ANSI_ESCAPE = re.compile(r"\x1b\[[0-?]*[ -/]*[@-~]")


def _junit_source(class_name: str, method: str, workspace: Path) -> tuple[str, int]:
    """Map a JUnit class/method back to its Kotlin or Java test declaration."""
    top_level = class_name.split("$", 1)[0]
    relative = Path(*top_level.split("."))
    simple_name = relative.name
    candidates: list[Path] = []
    for source_set in ("test", "testDebug", "testDevelop", "androidTest"):
        for extension in (".kt", ".java"):
            candidates.append(
                workspace / "app" / "src" / source_set / "java"
                / relative.with_suffix(extension)
            )
    path = next((candidate for candidate in candidates if candidate.is_file()), None)
    if path is None:
        test_root = workspace / "app" / "src"
        if test_root.is_dir():
            for extension in (".kt", ".java"):
                path = next(
                    (
                        candidate
                        for candidate in test_root.rglob(simple_name + extension)
                        if candidate.as_posix().endswith(relative.with_suffix(extension).as_posix())
                    ),
                    None,
                )
                if path is not None:
                    break
    if path is None:
        return "", 0
    method_name = re.split(r"[\[(]", method, maxsplit=1)[0].strip()
    declaration = re.compile(r"\bfun\s+`?" + re.escape(method_name) + r"`?\s*\(")
    line_no = 0
    for number, line in enumerate(path.read_text(encoding="utf-8", errors="replace").splitlines(), 1):
        if declaration.search(line):
            line_no = number
            break
    return rel_path(str(path), workspace), line_no


def _junit_excerpt(message: str, detail: str) -> str:
    detail = ANSI_ESCAPE.sub("", detail).strip()
    message = ANSI_ESCAPE.sub("", message).strip()
    if message and not detail:
        detail = message
    elif message and message.splitlines()[0] not in detail[:600]:
        detail = message + "\n" + detail
    lines = [line.rstrip() for line in detail.splitlines() if line.strip()]
    kept = lines[:18]
    for line in lines[18:]:
        stripped = line.strip()
        if ("Test.kt:" in stripped or "Test.java:" in stripped) and stripped not in kept:
            kept.append(stripped)
    excerpt = "\n".join(kept[:24])
    if len(excerpt) > 1800:
        # ComparisonFailure puts expected at the front and actual at the end of
        # one potentially long line; preserve both halves.
        excerpt = excerpt[:900] + "\n…\n" + excerpt[-850:]
    return excerpt


def parse_junit_failures(test_results: list[Path], workspace: Path) -> list[dict]:
    xml_files: list[Path] = []
    for entry in test_results:
        if entry.is_dir():
            xml_files.extend(entry.glob("TEST-*.xml"))
        elif entry.is_file():
            xml_files.append(entry)
    failures: list[dict] = []
    seen: set[tuple[str, str]] = set()
    for xml_path in sorted(set(xml_files)):
        try:
            root = ET.parse(xml_path).getroot()
        except (ET.ParseError, OSError):
            continue
        for case in root.iter("testcase"):
            problem = case.find("failure")
            if problem is None:
                problem = case.find("error")
            if problem is None:
                continue
            class_name = case.attrib.get("classname", xml_path.stem)
            method = case.attrib.get("name", "(unknown test)")
            key = (class_name, method)
            if key in seen:
                continue
            seen.add(key)
            path, line_no = _junit_source(class_name, method, workspace)
            failures.append(
                {
                    "class": class_name,
                    "method": method,
                    "path": path,
                    "line": line_no,
                    "excerpt": _junit_excerpt(
                        problem.attrib.get("message", ""), problem.text or ""
                    ),
                }
            )
    return failures


def write_gradle_report(
    log: Path,
    workspace: Path,
    md_out: Path,
    annotate: bool = True,
    test_results: list[Path] | None = None,
) -> None:
    lines = log.read_text(encoding="utf-8", errors="replace").splitlines()
    if test_results is None:
        default_results = workspace / "app/build/test-results/testDevelopStandardDebugUnitTest"
        test_results = [default_results] if default_results.is_dir() else []
    unit_failures = parse_junit_failures(test_results, workspace)
    findings: list[tuple[str, int, str]] = []
    seen: set[tuple[str, int, str]] = set()
    for raw in lines:
        line = raw.strip()
        if unit_failures and GRADLE_TEST_FAILURE.match(line):
            continue
        match = KOTLIN_ERROR.match(line) or DART_ERROR.match(line)
        if match:
            path = rel_path(match.group(1), workspace)
            item = (path, int(match.group(2)), match.group(4))
        else:
            match = JAVA_ERROR.match(line) or LINT_ERROR.match(line)
            if match:
                path = rel_path(match.group(1), workspace)
                item = (path, int(match.group(2)), match.group(3))
            elif line.endswith(" FAILED") or line.startswith("e: "):
                item = ("", 0, line)
            else:
                continue
        if item not in seen:
            seen.add(item)
            findings.append(item)
    for failure in unit_failures:
        first_line = failure["excerpt"].splitlines()[0] if failure["excerpt"] else "assertion failed"
        item = (
            failure["path"],
            failure["line"],
            f"{failure['class']} > {failure['method']} FAILED — {first_line}",
        )
        if item not in seen:
            seen.add(item)
            findings.append(item)

    if annotate:
        for path, line_no, message in findings[:MAX_ANNOTATIONS]:
            print(annotation("error", short_error(message), path, line_no))

    parts = ["## Gradle build diagnostics\n"]
    if findings:
        parts.append(f"\n**{len(findings)} compiler/lint/test finding(s):**\n\n```text\n")
        for path, line_no, message in findings:
            loc = f"{path}:{line_no}: " if path else ""
            parts.append(f"{loc}{message}\n")
        parts.append("```\n")
    if unit_failures:
        parts.append(f"\n### Android unit test failures ({len(unit_failures)})\n")
        for failure in unit_failures:
            loc = (
                f" (`{failure['path']}:{failure['line']}`)"
                if failure["path"]
                else ""
            )
            parts.append(
                f"\n- **{failure['class']} › {failure['method']}**{loc}\n\n"
                f"  ```text\n{failure['excerpt']}\n  ```\n"
            )
    # Always include the "What went wrong" section and tail for task failures
    # that do not emit per-file diagnostics (e.g. missing SDK/signing).
    what_idx = next((i for i, ln in enumerate(lines) if "* What went wrong:" in ln), None)
    if what_idx is not None:
        excerpt = "\n".join(lines[what_idx : what_idx + 30])
        parts.append(f"\n**Gradle failure:**\n\n```text\n{excerpt}\n```\n")
    tail = "\n".join(lines[-40:])
    parts.append(f"\n<details><summary>Last 40 log lines</summary>\n\n```text\n{tail}\n```\n\n</details>\n")
    md_out.write_text("".join(parts), encoding="utf-8")


def write_log_snippet(log: Path, title: str, pattern: str, md_out: Path) -> None:
    lines = log.read_text(encoding="utf-8", errors="replace").splitlines()
    regex = re.compile(pattern)
    matched = [ln for ln in lines if regex.search(ln)]
    body = matched if matched else lines[-60:]
    parts = [f"## {title}\n\n```text\n" + "\n".join(body[:400]) + "\n```\n"]
    md_out.write_text("".join(parts), encoding="utf-8")


SECTION_HEAD = re.compile(r"\A(## [^\n]*\n(?:[ \t]*\n)?(?:\*\*[^\n]*\n)?)")


def split_blocks(text: str) -> list[str]:
    """Split a Markdown report at entry boundaries, never inside a code fence."""
    blocks: list[str] = []
    current: list[str] = []
    in_fence = False
    for line in text.splitlines(keepends=True):
        stripped = line.lstrip()
        if stripped.startswith("```"):
            in_fence = not in_fence
            current.append(line)
            continue
        boundary = not in_fence and (
            line.startswith("### ") or line.startswith("- **") or line.startswith("## ")
        )
        if boundary and current:
            blocks.append("".join(current))
            current = []
        current.append(line)
    if current:
        blocks.append("".join(current))
    return blocks


def compose_comments(sections: list[tuple[str, str]], run_url: str, summaries: list[str] | None = None) -> list[str]:
    stamp = time.strftime("%Y-%m-%d %H:%M:%S UTC", time.gmtime())
    chunks: list[str] = []
    for key, text in sections:
        match = SECTION_HEAD.match(text)
        if match:
            head_text = match.group(1).rstrip()
            body_text = text[match.end():]
        else:
            head_text = f"## {SECTION_TITLES.get(key, key)}"
            body_text = text
        chunks.append(f"\n---\n\n{head_text}\n")
        chunks.extend(split_blocks(body_text))

    parts: list[str] = []
    current = ""
    for chunk in chunks:
        if len(chunk) > MAX_COMMENT_CHARS - 3000:
            chunk = chunk[: MAX_COMMENT_CHARS - 3200] + "\n…_(entry truncated)_\n"
        if current and len(current) + len(chunk) > MAX_COMMENT_CHARS - 1200:
            parts.append(current)
            current = ""
        current += chunk
    if current.strip():
        parts.append(current)
    if not parts:
        parts = ["\n_No diagnostics captured._\n"]

    summary_block = ""
    if summaries:
        summary_block = "\n".join(f"- {s}" for s in summaries) + "\n"
    rendered = []
    total = len(parts)
    for index, part in enumerate(parts, start=1):
        header = (
            f"{MARKER_PREFIX}:{index} -->\n### Automated CI diagnostics"
            + (f" ({index}/{total})" if total > 1 else "")
            + f"\n\nUpdated {stamp} · [workflow run]({run_url})\n\n"
        )
        if index == 1:
            header += summary_block + "\n_Posted by Pull Request CI so failures are readable through the GitHub API._\n"
        rendered.append(header + part.rstrip() + "\n")
    return rendered


def api_request(token: str, method: str, url: str, payload: dict | None = None) -> tuple[object, dict]:
    data = json.dumps(payload).encode("utf-8") if payload is not None else None
    request = urllib.request.Request(url, data=data, method=method)
    request.add_header("Authorization", f"Bearer {token}")
    request.add_header("Accept", "application/vnd.github+json")
    request.add_header("X-GitHub-Api-Version", "2022-11-28")
    request.add_header("User-Agent", "clawbot-ci-diagnostics")
    if data is not None:
        request.add_header("Content-Type", "application/json")
    with urllib.request.urlopen(request, timeout=30) as response:
        raw = response.read().decode("utf-8")
        return (json.loads(raw) if raw else None), dict(response.headers)


def upsert_comments(repo: str, pr: int, bodies: list[str]) -> None:
    token = os.environ.get("GITHUB_TOKEN") or os.environ.get("GH_TOKEN")
    if not token:
        print("GITHUB_TOKEN not set; skipping PR diagnostics comment.", file=sys.stderr)
        return
    base = f"https://api.github.com/repos/{repo}"
    existing: dict[int, int] = {}
    page = 1
    while page <= 10:
        comments, _ = api_request(
            token, "GET", f"{base}/issues/{pr}/comments?per_page=100&page={page}"
        )
        if not comments:
            break
        for comment in comments:
            text = comment.get("body") or ""
            if text.startswith(MARKER_PREFIX + ":"):
                suffix = text[len(MARKER_PREFIX) + 1 :].split(" ", 1)[0]
                if suffix.isdigit():
                    existing[int(suffix)] = comment["id"]
            elif MARKER in text:
                existing[1] = comment["id"]
        if len(comments) < 100:
            break
        page += 1

    for index, body in enumerate(bodies, start=1):
        comment_id = existing.get(index)
        if comment_id is not None:
            api_request(token, "PATCH", f"{base}/issues/comments/{comment_id}", {"body": body})
            print(f"Updated CI diagnostics part {index}/{len(bodies)} (comment {comment_id}).")
        else:
            created, _ = api_request(token, "POST", f"{base}/issues/{pr}/comments", {"body": body})
            print(f"Created CI diagnostics part {index}/{len(bodies)} (comment {created.get('id')}).")
    for index, comment_id in sorted(existing.items()):
        if index > len(bodies):
            api_request(token, "DELETE", f"{base}/issues/comments/{comment_id}")
            print(f"Deleted stale CI diagnostics part {index} (comment {comment_id}).")


def publish_check_run_summary(
    repo: str,
    run_id: str,
    job_name: str,
    title: str,
    md: str,
    log_tail: str,
    log_label: str = "Build log tail",
) -> None:
    token = os.environ.get("GITHUB_TOKEN") or os.environ.get("GH_TOKEN")
    if not token:
        print("GITHUB_TOKEN not set; skipping check-run summary.", file=sys.stderr)
        return
    base = f"https://api.github.com/repos/{repo}"
    jobs, _ = api_request(token, "GET", f"{base}/actions/runs/{run_id}/jobs?filter=latest&per_page=100")
    attempt = int(os.environ.get("GITHUB_RUN_ATTEMPT", "1"))
    target = None
    for job in (jobs or {}).get("jobs", []):
        if job.get("run_attempt") != attempt:
            continue
        if job.get("name") == job_name or str(job.get("name", "")).startswith(job_name + " "):
            target = job
            break
    if target is None and (jobs or {}).get("jobs"):
        target = jobs["jobs"][0]
    if target is None or not target.get("check_run_url"):
        raise RuntimeError(f"Could not resolve check run for job {job_name!r} in run {run_id}.")
    summary = md[:60_000]
    output: dict[str, str] = {"title": title, "summary": summary}
    if log_tail.strip():
        tail = log_tail[-55_000:]
        output["text"] = f"### {log_label}\n\n```text\n{tail}\n```"
    api_request(token, "PATCH", target["check_run_url"], {"output": output})
    print(f"Published check-run summary to {target['check_run_url']}.")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)

    ft = sub.add_parser("flutter-test")
    ft.add_argument("--jsonl", type=Path, required=True)
    ft.add_argument("--stderr", type=Path)
    ft.add_argument("--workspace", type=Path, required=True)
    ft.add_argument("--md-out", type=Path, required=True)
    ft.add_argument("--no-annotate", action="store_true")

    gr = sub.add_parser("gradle")
    gr.add_argument("--log", type=Path, required=True)
    gr.add_argument("--workspace", type=Path, required=True)
    gr.add_argument("--md-out", type=Path, required=True)
    gr.add_argument(
        "--test-results",
        type=Path,
        action="append",
        help="Gradle JUnit XML directory or file (repeatable)",
    )
    gr.add_argument("--no-annotate", action="store_true")

    ls = sub.add_parser("log-snippet")
    ls.add_argument("--log", type=Path, required=True)
    ls.add_argument("--title", required=True)
    ls.add_argument("--pattern", required=True)
    ls.add_argument("--md-out", type=Path, required=True)

    uc = sub.add_parser("upsert-comment")
    uc.add_argument("--repo", required=True)
    uc.add_argument("--pr", type=int, required=True)
    uc.add_argument("--section", action="append", default=[], help="key=path")
    uc.add_argument("--run-url", default=os.environ.get("GITHUB_RUN_URL", ""))

    cs = sub.add_parser("check-run-summary")
    cs.add_argument("--repo", required=True)
    cs.add_argument("--run-id", required=True)
    cs.add_argument("--job", required=True)
    cs.add_argument("--title", required=True)
    cs.add_argument("--md", type=Path, required=True)
    cs.add_argument("--log", type=Path)
    cs.add_argument("--log-label", default="Build log tail")

    args = parser.parse_args(argv)
    if args.command == "flutter-test":
        result = parse_flutter_machine(args.jsonl, args.workspace)
        result["stderr"] = ""
        if args.stderr and args.stderr.exists() and args.stderr.stat().st_size:
            stderr_text = args.stderr.read_text(encoding="utf-8", errors="replace").strip()
            if stderr_text:
                result["stderr"] = stderr_text
                print(stderr_text[-4000:], file=sys.stderr)
        write_flutter_report(result, args.md_out, annotate=not args.no_annotate)
        if not result["failed"] and result["total_done"] == 0 and args.stderr:
            # --machine may be unsupported on an unexpected Flutter version;
            # fall back to a plain-text snippet so the failure is still visible.
            write_log_snippet(args.stderr, "Flutter test (stderr)", r".+", args.md_out)
        return 0
    if args.command == "gradle":
        write_gradle_report(
            args.log,
            args.workspace,
            args.md_out,
            annotate=not args.no_annotate,
            test_results=args.test_results,
        )
        return 0
    if args.command == "log-snippet":
        write_log_snippet(args.log, args.title, args.pattern, args.md_out)
        return 0
    if args.command == "upsert-comment":
        sections = []
        summaries = []
        for spec in args.section:
            key, _, raw_path = spec.partition("=")
            path = Path(raw_path)
            if path.exists() and path.stat().st_size:
                text = path.read_text(encoding="utf-8")
                sections.append((key, text))
                bold = re.search(r"^\*\*(.+?)\*\*", text, re.MULTILINE)
                summaries.append(f"**{SECTION_TITLES.get(key, key)}:** {bold.group(1) if bold else 'failed'}")
        if not sections:
            print("No non-empty diagnostics sections; nothing to post.")
            return 0
        run_url = args.run_url or (
            f"{os.environ.get('GITHUB_SERVER_URL', 'https://github.com')}/"
            f"{args.repo}/actions/runs/{os.environ.get('GITHUB_RUN_ID', '')}"
        )
        bodies = compose_comments(sections, run_url, summaries)
        upsert_comments(args.repo, args.pr, bodies)
        return 0
    if args.command == "check-run-summary":
        log_tail = ""
        if args.log and args.log.exists():
            # Only attach the log tail on failure; success summaries stay short.
            if "failed" in args.title.lower():
                log_tail = args.log.read_text(encoding="utf-8", errors="replace")[-80_000:]
        publish_check_run_summary(
            args.repo,
            args.run_id,
            args.job,
            args.title,
            args.md.read_text(encoding="utf-8"),
            log_tail,
            log_label=args.log_label,
        )
        return 0
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
