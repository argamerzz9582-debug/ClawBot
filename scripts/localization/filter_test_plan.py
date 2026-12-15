#!/usr/bin/env python3
"""Keep test descriptions/UI contracts while excluding functional CJK fixtures.

A blanket NMT pass over test bodies can destroy Unicode-width, parser, replay,
and legacy-compatibility coverage. Non-test edits and comments pass through.
Test strings must be descriptions or exact units already present in the
production plan / reviewed overrides, and every occurrence of that unit in the
test file must occupy a recognized UI/assertion role.
"""
from __future__ import annotations

import argparse
from collections import Counter, defaultdict
import json
import re
from pathlib import Path

from collect_localization import (
    CODE_EXTS, ROOT, STRING_TYPES, byte_to_char_map, is_test,
)

DESCRIPTION_CALLS = {"test", "testWidgets", "group", "describe"}
UI_ASSERTION_CALLS = {
    "text", "textContaining", "Text", "SelectableText", "RichText", "Tooltip",
    "bySemanticsLabel", "byTooltip", "widgetWithText", "expect-expected",
    "assertEquals-expected", "assertContentEquals-expected",
}


def test_call_role(node, src: bytes) -> str:
    """Return only a literal's own call role, never an outer test lambda owner."""
    current = node.parent
    for _ in range(10):
        if current is None:
            return ""
        if current.type in {"lambda_literal", "annotated_lambda", "lambda_expression", "function_expression"}:
            return ""
        if current.type in {"value_arguments", "arguments", "argument_list"}:
            prefix = src[max(0, current.start_byte - 400):current.start_byte].decode("utf-8", "replace")
            match = re.search(r"([A-Za-z_][A-Za-z0-9_]*)\s*(?:<[^<>]*>)?\s*$", prefix)
            name = match.group(1) if match else ""
            child = node
            while child.parent is not None and child.parent != current:
                child = child.parent
            positional = [
                candidate for candidate in current.named_children
                if candidate.type not in {"named_argument", "named_argument_assignment"}
            ]
            position = positional.index(child) if child in positional else -1
            if name in DESCRIPTION_CALLS:
                return name if position == 0 else f"{name}-nonfirst"
            if name == "expect":
                # Dart expect(actual, expected): a direct first-argument string
                # is an actual/fixture value, not a UI expectation.
                return "expect-expected" if position == 1 else "expect-nonexpected"
            if name in {"assertEquals", "assertContentEquals"}:
                # JUnit assertEquals(expected, actual).
                return f"{name}-expected" if position == 0 else f"{name}-nonexpected"
            return name
        current = current.parent
    return ""


def literal_owner(edit: dict, literals: list[tuple[int, int, str]]) -> tuple[int, int, str] | None:
    for start, end, role in literals:
        if start <= edit["start"] and edit["end"] <= end:
            return start, end, role
    return None


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--plan", type=Path, required=True)
    parser.add_argument("--production-plan", type=Path, required=True)
    parser.add_argument("--root", type=Path, default=ROOT)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    plan = json.loads(args.plan.read_text())
    production = json.loads(args.production_plan.read_text())
    units = {unit["id"]: unit for unit in plan["units"]}
    production_ids = {unit["id"] for unit in production["units"]}

    by_file: dict[str, list[dict]] = defaultdict(list)
    for edit in plan["edits"]:
        by_file[edit["file"]].append(edit)
    literal_roles: dict[str, list[tuple[int, int, str]]] = {}
    for rel in by_file:
        path = args.root / rel
        if not is_test(rel) or path.suffix not in CODE_EXTS:
            continue
        from tree_sitter import Language, Parser
        import tree_sitter_dart
        import tree_sitter_kotlin
        src = path.read_bytes()
        offsets = byte_to_char_map(src)
        grammar = tree_sitter_dart if path.suffix == ".dart" else tree_sitter_kotlin
        tree = Parser(Language(grammar.language())).parse(src)
        nodes = []
        stack = [tree.root_node]
        while stack:
            node = stack.pop()
            if node.type in STRING_TYPES:
                nodes.append(node)
            stack.extend(node.children)
        nodes.sort(key=lambda node: node.end_byte - node.start_byte)
        literal_roles[rel] = [
            (offsets[node.start_byte], offsets[node.end_byte], test_call_role(node, src))
            for node in nodes
        ]

    owners = {
        (edit["file"], edit["start"], edit["end"]): literal_owner(edit, literal_roles.get(edit["file"], []))
        for edit in plan["edits"]
    }
    roles = {
        key: owner[2] if owner else ""
        for key, owner in owners.items()
    }
    key_of = lambda edit: (edit["file"], edit["start"], edit["end"])
    by_unit_file: dict[tuple[str, str], list[dict]] = defaultdict(list)
    by_literal: dict[tuple[str, int, int], list[dict]] = defaultdict(list)
    for edit in plan["edits"]:
        rel = edit["file"]
        if is_test(rel) and edit["category"] == "string":
            by_unit_file[(rel, edit["unit"])].append(edit)
            owner = owners[key_of(edit)]
            if owner:
                by_literal[(rel, owner[0], owner[1])].append(edit)

    allowed: set[tuple[str, int, int]] = set()
    candidates: set[tuple[str, int, int]] = set()
    counts = Counter()
    for edit in plan["edits"]:
        rel = edit["file"]
        key = key_of(edit)
        if not is_test(rel):
            allowed.add(key)
            counts["non-test"] += 1
        elif edit["category"] == "comment" or roles[key] in DESCRIPTION_CALLS:
            allowed.add(key)
            counts["test-comment-or-description"] += 1
        elif edit["category"] == "string":
            candidates.add(key)

    # A unit shared by an input fixture and an assertion in the same test file
    # is a compatibility probe: translating only its expectation would silently
    # stop exercising the legacy input branch.
    for (rel, uid), occurrences in by_unit_file.items():
        ordinary = [edit for edit in occurrences if key_of(edit) in candidates]
        if not ordinary:
            continue
        known = uid in production_ids or bool(units[uid].get("override"))
        if not (known and all(roles[key_of(edit)] in UI_ASSERTION_CALLS for edit in ordinary)):
            for edit in ordinary:
                candidates.discard(key_of(edit))

    # Multiline/interpolated literals are atomic. Do not translate one line of
    # an expected value while leaving another line of the same literal intact.
    for literal_edits in by_literal.values():
        ordinary = [edit for edit in literal_edits if edit["category"] == "string" and roles[key_of(edit)] not in DESCRIPTION_CALLS]
        if ordinary and not all(key_of(edit) in candidates for edit in ordinary):
            for edit in ordinary:
                candidates.discard(key_of(edit))

    allowed.update(candidates)
    counts["coupled-ui-assertion"] = len(candidates)
    for edit in plan["edits"]:
        key = key_of(edit)
        if key in allowed or not is_test(edit["file"]):
            continue
        uid = edit["unit"]
        known = uid in production_ids or bool(units[uid].get("override"))
        counts["preserved-mixed-role-or-partial-fixture" if known else "preserved-test-only-fixture"] += 1

    edits = [edit for edit in plan["edits"] if (edit["file"], edit["start"], edit["end"]) in allowed]
    used_ids = {edit["unit"] for edit in edits}
    preserved = [edit for edit in plan["edits"] if (edit["file"], edit["start"], edit["end"]) not in allowed]
    output = {
        "version": 1,
        "root": plan["root"],
        "units": [unit for unit in plan["units"] if unit["id"] in used_ids],
        "edits": edits,
        "skipped": plan.get("skipped", []) + [
            {
                "file": edit["file"], "reason": "functional-test-fixture-preserved",
                "category": edit["category"], "excerpt": edit["original"][:240],
            }
            for edit in preserved
        ],
        "safe_test_filter": dict(counts),
    }
    # Preserve deterministic unit ordering and exact-span ordering invariants.
    output["units"].sort(key=lambda unit: unit["id"])
    args.output.write_text(json.dumps(output, ensure_ascii=False, indent=2) + "\n")
    print(json.dumps({
        "input_units": len(plan["units"]), "output_units": len(output["units"]),
        "input_edits": len(plan["edits"]), "output_edits": len(edits),
        "preserved_fixture_edits": len(preserved), "roles": dict(counts),
        "output": str(args.output),
    }, indent=2))


if __name__ == "__main__":
    main()
