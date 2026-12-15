#!/usr/bin/env python3
"""Transactionally apply a collected plan and its reviewed/offline NMT cache."""
from __future__ import annotations
import argparse
from collections import defaultdict
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

from text_mask import MaskedText, render_target
from translation_audit import audit_unit

HERE = Path(__file__).resolve().parent
REPO_ROOT = HERE.parents[1]


def load_cache(path: Path) -> dict:
    data = json.loads(path.read_text()) if path.exists() else {}
    return data.get("entries", data)


def render_file(text: str, edits: list[dict], units: dict[str, dict], cache: dict) -> tuple[str, list[str]]:
    ordered = sorted(edits, key=lambda e: (e["start"], e["end"]))
    previous_end = -1
    for edit in ordered:
        if edit["start"] < previous_end:
            raise ValueError(f"overlapping edits at {edit['file']}:{edit['start']}")
        if text[edit["start"]:edit["end"]] != edit["original"]:
            raise ValueError(f"stale source span at {edit['file']}:{edit['start']}")
        previous_end = edit["end"]
    targets: dict[str, str] = {}
    missing: list[str] = []
    quality_errors: list[str] = []
    for edit in ordered:
        uid = edit["unit"]
        unit = units[uid]
        target = unit.get("override")
        origin = "reviewed-override"
        if target is None:
            entry = cache.get(uid, {})
            origin = entry.get("origin", "")
            # A rejected/stale reviewed override must never bypass the current
            # plan's token binding. NMT entries are also tied to exact source.
            if entry.get("origin") != "reviewed-override" and entry.get("source") == unit["source"]:
                target = entry.get("target")
        if target is None:
            missing.append(uid)
        else:
            targets[uid] = target
            problems = audit_unit(unit, target, origin=origin)
            if problems:
                quality_errors.append(f"{edit['file']}:{edit['start']}: {uid}: {','.join(problems)}")
    if missing:
        raise ValueError(f"missing {len(set(missing))} translations for {edits[0]['file']}")
    if quality_errors:
        raise ValueError("translation audit failed:\n" + "\n".join(quality_errors[:30]))
    rendered = text
    errors: list[str] = []
    for edit in reversed(ordered):
        unit = units[edit["unit"]]
        target = targets[edit["unit"]]
        masked = MaskedText(unit["source"], tuple(edit["tokens"]))
        try:
            replacement = render_target(
                masked, target, escape=edit["escape"], quote=edit["quote"],
                raw=edit["raw"], language=edit["language"],
            )
        except ValueError as exc:
            errors.append(f"{edit['file']}:{edit['start']}: {exc}")
            continue
        rendered = rendered[:edit["start"]] + replacement + rendered[edit["end"]:]
    if errors:
        raise ValueError("render errors:\n" + "\n".join(errors[:30]))
    return rendered, missing


def validate_structured(rel: str, text: str) -> None:
    if rel.endswith(".json"):
        json.loads(text)
    elif rel.endswith(".xml"):
        ET.fromstring(text)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--plan", type=Path, required=True)
    parser.add_argument("--cache", type=Path, required=True)
    parser.add_argument("--root", type=Path, default=REPO_ROOT)
    parser.add_argument("--output-root", type=Path, help="write a sparse validated mirror instead of modifying --root")
    parser.add_argument("--check", action="store_true", help="validate in memory without writing")
    args = parser.parse_args()
    plan = json.loads(args.plan.read_text())
    units = {unit["id"]: unit for unit in plan["units"]}
    cache = load_cache(args.cache)
    by_file: dict[str, list[dict]] = defaultdict(list)
    for edit in plan["edits"]:
        by_file[edit["file"]].append(edit)
    changed: dict[str, str] = {}
    for rel, edits in sorted(by_file.items()):
        path = args.root / rel
        original = path.read_text()
        rendered, _ = render_file(original, edits, units, cache)
        validate_structured(rel, rendered)
        if rendered != original:
            changed[rel] = rendered
    if args.output_root:
        for rel, content in changed.items():
            destination = args.output_root / rel
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_text(content)
    elif not args.check:
        # All plans are rendered and structurally validated before the first
        # checkout write. Source-span checks make partial stale writes impossible.
        for rel, content in changed.items():
            (args.root / rel).write_text(content)
    print(f"LOCALIZATION_APPLY files={len(by_file)} changed={len(changed)} edits={len(plan['edits'])} mode={'check' if args.check else 'write'}")
    if args.output_root:
        print(f"LOCALIZATION_MIRROR root={args.output_root}")


if __name__ == "__main__":
    main()
