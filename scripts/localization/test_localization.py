#!/usr/bin/env python3
from __future__ import annotations

import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

from apply_localization import render_file
from collect_localization import PlanBuilder, dangerous_payload
from text_mask import MaskedText, mask_text, render_target
from translation_audit import audit_unit


class MaskRenderTests(unittest.TestCase):
    def test_nested_dart_interpolation_and_unicode_escape_round_trip(self) -> None:
        source = r"值 ${items.length} / \u{4E2D} / $name"
        masked = mask_text(source)
        self.assertEqual(masked.text, "值 __PH0__ / __PH1__ / __PH2__")
        target = "Value __PH0__ / __PH1__ for __PH2__ costs $5"
        rendered = render_target(
            masked, target, escape="code", quote="'", raw=False, language="dart",
        )
        self.assertEqual(rendered, r"Value ${items.length} / \u{4E2D} for $name costs \$5")

    def test_adjacent_tokens_are_compacted(self) -> None:
        masked = mask_text("<b>ClawBot</b>")
        self.assertEqual(masked.tokens, ("<b>ClawBot</b>",))
        self.assertNotRegex(masked.text, r"__PH\d+____PH\d+__")

    def test_link_spacing_repair_does_not_repair_dropped_label(self) -> None:
        masked = MaskedText("[文档](__PH0__)", ("https://example.com",))
        self.assertEqual(render_target(masked, "[Docs] (__PH0__)"), "[Docs](https://example.com)")
        unit = {"source": masked.text, "tokens": list(masked.tokens)}
        self.assertIn("markdown-link-count", audit_unit(unit, "Docs __PH0__"))

    def test_structural_audit_rejects_html_fallback_damage(self) -> None:
        unit = {
            "source": "使用 [Mockito](__PH0__) 和 **真实夹具**。",
            "tokens": ["https://mockito.org"],
        }
        self.assertEqual(audit_unit(unit, "Use [Mockito](__PH0__) with **real fixtures**."), [])
        self.assertIn("markdown-link-count", audit_unit(unit, "Use [Mockito]__PH0__() with **real fixtures**."))
        self.assertIn("markdown-bold-count", audit_unit(unit, "Use [Mockito](__PH0__) with real fixtures**."))

    def test_structural_audit_rejects_glued_code_and_assignments(self) -> None:
        count = {"source": "__PH0__ 条消息", "tokens": ["$messageCount"]}
        self.assertIn("interpolated-identifier-gluing", audit_unit(count, "__PH0__messages"))
        self.assertEqual(audit_unit(count, "__PH0__ messages"), [])
        route = {
            "source": "跳转 route=__PH0__ needClear=__PH1__",
            "tokens": ["$targetRoute", "$needClear"],
        }
        self.assertIn("assignment-value-gluing", audit_unit(route, "route=__PH0__extra needClear=__PH1__"))
        self.assertEqual(audit_unit(route, "navigate route=__PH0__ needClear=__PH1__"), [])

    def test_html_nesting_and_mixed_english_are_checked(self) -> None:
        html = {
            "source": "__PH0__ 标题 __PH1__ 正文 __PH2____PH3__",
            "tokens": ["<b>", "</b>", "<i>", "</i>"],
        }
        self.assertIn("html-tag-order", audit_unit(html, "__PH0__ title __PH2__ body __PH1____PH3__"))
        mixed = {
            "source": "Every AI action must preserve visible status and cancellation while showing “正在分析记录…” to the user.",
            "tokens": [],
        }
        damaged = "Every AI action visible status \"Analyzing...\""
        self.assertIn("mixed-english-mutation", audit_unit(mixed, damaged))

    def test_split_note_tags_generics_and_doc_references_are_not_markup_errors(self) -> None:
        note = {"source": "更多说明。 __PH0__", "tokens": ["</Note>"]}
        self.assertEqual(audit_unit(note, "More details. __PH0__"), [])
        generic = {"source": "转换为 Map__PH0__", "tokens": ["<String, dynamic>"]}
        self.assertEqual(audit_unit(generic, "Convert to Map__PH0__"), [])
        doc_ref = {"source": "[AcpAgentProfile.id]（例如 __PH0__）。", "tokens": ["`codex`"]}
        self.assertEqual(audit_unit(doc_ref, "[AcpAgentProfile.id] (for example __PH0__)."), [])


class PayloadGuardTests(unittest.TestCase):
    def test_log_tags_and_prose_indexes_are_not_regex_payloads(self) -> None:
        self.assertIsNone(dangerous_payload("[ImagePrewarmCache] Cache failed: $error", raw_string=False))
        self.assertIsNone(dangerous_payload("OpenAI response is invalid (choices[0] missing)", raw_string=False))
        self.assertEqual(dangerous_payload(r"[a-z0-9]+\\s+失败", raw_string=False), "regex-payload")


class SafeTestPlanTests(unittest.TestCase):
    def test_outer_test_lambda_does_not_turn_fixture_into_description(self) -> None:
        try:
            from tree_sitter import Language, Parser
            import tree_sitter_dart
        except ImportError as exc:  # Dependency is installed by prepare_nmt.py.
            self.skipTest(f"tree-sitter unavailable: {exc}")
        from filter_test_plan import test_call_role

        src = b"void main() { test('English description', () { final fixture = '\xe4\xb8\xad\xe6\x96\x87__bold__\xe5\x90\x8e\xe7\xbc\x80'; }); }"
        tree = Parser(Language(tree_sitter_dart.language())).parse(src)
        stack = [tree.root_node]
        roles = []
        while stack:
            node = stack.pop()
            if node.type == "string_literal":
                roles.append(test_call_role(node, src))
            stack.extend(node.children)
        self.assertCountEqual(roles, ["test", ""])

    def test_only_expected_assertion_arguments_are_ui_roles(self) -> None:
        try:
            from tree_sitter import Language, Parser
            import tree_sitter_dart
            import tree_sitter_kotlin
        except ImportError as exc:
            self.skipTest(f"tree-sitter unavailable: {exc}")
        from filter_test_plan import test_call_role

        def roles(module, source: bytes) -> list[str]:
            tree = Parser(Language(module.language())).parse(source)
            stack = [tree.root_node]
            found = []
            while stack:
                node = stack.pop()
                if node.type == "string_literal":
                    found.append(test_call_role(node, source))
                stack.extend(node.children)
            return found

        dart = b"void f() { expect('actual', 'expected'); expect(find.text('label'), findsOneWidget); }"
        self.assertCountEqual(
            roles(tree_sitter_dart, dart),
            ["expect-nonexpected", "expect-expected", "text"],
        )
        kotlin = b'fun f() { assertEquals("expected", "actual") }'
        self.assertCountEqual(
            roles(tree_sitter_kotlin, kotlin),
            ["assertEquals-expected", "assertEquals-nonexpected"],
        )


class TreeSitterAuditTests(unittest.TestCase):
    def test_only_inherited_ordered_error_subsequences_are_accepted(self) -> None:
        from audit_tree_sitter import ParseError, inherited_error_shape

        def errors(*kinds: str) -> list[ParseError]:
            return [ParseError(kind, 0, 0, 0, 0) for kind in kinds]

        old = errors("ERROR", "ERROR", "}", "ERROR")
        self.assertTrue(inherited_error_shape(old, old))
        self.assertTrue(inherited_error_shape(old, errors("ERROR", "ERROR", "}")))
        self.assertFalse(inherited_error_shape(old, errors("}", "ERROR", "ERROR")))
        self.assertFalse(inherited_error_shape(old, [*old, "ERROR"]))
        self.assertFalse(inherited_error_shape([], errors("ERROR")))


class BaselineOverrideTests(unittest.TestCase):
    def test_english_map_bounds_exclude_other_locales_and_use_bytes(self) -> None:
        from build_baseline_overrides import english_map_byte_bounds

        text = "// 中文\n_exactEn = {'取消': 'Cancel'};\n_exactPt = {'取消': 'Cancelar'};"
        start, end = english_map_byte_bounds(text)
        self.assertEqual(text.encode()[start:end].decode(), "{'取消': 'Cancel'};\n")

    def test_core_reviewed_actions_are_not_machine_translated(self) -> None:
        baseline = json.loads(
            (ROOT / "scripts/localization/baseline_overrides.json").read_text()
        )
        expected = {
            "取消": "Cancel",
            "确认": "Confirm",
            "保存": "Save",
            "删除": "Delete",
            "刷新": "Refresh",
        }
        for source, target in expected.items():
            self.assertEqual(baseline[source]["en"], target)
            self.assertNotEqual(baseline[source]["source"], "ambiguous")


class OverrideBindingTests(unittest.TestCase):
    def test_exact_and_single_positional_dynamic_binding(self) -> None:
        self.assertEqual(
            PlanBuilder.bind_override("__PH0__ messages", ("$messageCount",)),
            "__PH0__ messages",
        )
        self.assertEqual(
            PlanBuilder.bind_override("{count} messages", ("$messageCount",)),
            "__PH0__ messages",
        )
        self.assertEqual(
            PlanBuilder.bind_override("upgrade to v%s", ("$minimumVersion",)),
            "upgrade to v__PH0__",
        )

    def test_ambiguous_or_incomplete_override_is_rejected(self) -> None:
        self.assertIsNone(PlanBuilder.bind_override("{a} and {b}", ("$first", "$second")))
        self.assertIsNone(PlanBuilder.bind_override("static text", ("$first",)))
        self.assertIsNone(PlanBuilder.bind_override("中文 __PH0__", ("$first",)))


class TransactionTests(unittest.TestCase):
    def _plan(self) -> tuple[dict[str, dict], dict, list[dict]]:
        unit = {"id": "u", "source": "你好 __PH0__", "tokens": ["$name"]}
        edit = {
            "file": "sample.dart", "unit": "u", "start": 1, "end": 9,
            "original": "你好 $name", "tokens": ["$name"], "escape": "code",
            "quote": "'", "raw": False, "language": "dart",
        }
        cache = {"u": {"source": unit["source"], "target": "Hello __PH0__", "origin": "test"}}
        return {"u": unit}, cache, [edit]

    def test_render_file_and_stale_span_rejection(self) -> None:
        units, cache, edits = self._plan()
        rendered, _ = render_file("'你好 $name'", edits, units, cache)
        self.assertEqual(rendered, "'Hello $name'")
        stale = [dict(edits[0], original="wrong")]
        with self.assertRaisesRegex(ValueError, "stale source span"):
            render_file("'你好 $name'", stale, units, cache)

    def test_stale_reviewed_cache_entry_cannot_bypass_binding(self) -> None:
        units, cache, edits = self._plan()
        unit_source = units["u"]["source"]
        cache["u"] = {"source": unit_source, "target": "{name}", "origin": "reviewed-override"}
        self.assertEqual(unit_source, "你好 __PH0__")
        with self.assertRaisesRegex(ValueError, "missing 1 translations"):
            render_file("'你好 $name'", edits, units, cache)


if __name__ == "__main__":
    unittest.main()
