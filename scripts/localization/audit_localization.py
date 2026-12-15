#!/usr/bin/env python3
"""Audit cached translations against the exact active localization plan."""
from __future__ import annotations

import argparse
from collections import Counter
import json
from pathlib import Path

from apply_localization import load_cache
from translation_audit import audit_unit, regeneration_reasons


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--plan", type=Path, required=True)
    parser.add_argument("--cache", type=Path, required=True)
    parser.add_argument("--write-force-ids", type=Path)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()

    plan = json.loads(args.plan.read_text())
    cache = load_cache(args.cache)
    active_failures: list[dict] = []
    regenerate: list[dict] = []
    for unit in plan["units"]:
        if unit.get("override"):
            target = unit["override"]
            origin = "reviewed-override"
        else:
            entry = cache.get(unit["id"], {})
            target = entry.get("target", "")
            origin = entry.get("origin", "")
            reasons = regeneration_reasons(unit, entry)
            if reasons:
                regenerate.append({"id": unit["id"], "source": unit["source"], "reasons": reasons})
        if entry_source_mismatch(unit, cache):
            failures = ["missing-or-stale-source"]
        else:
            failures = audit_unit(unit, target, origin=origin)
        if failures:
            active_failures.append({"id": unit["id"], "source": unit["source"], "target": target, "reasons": failures})

    override_ids = {unit["id"] for unit in plan["units"] if unit.get("override")}
    forced_ids = sorted({row["id"] for row in regenerate} | {row["id"] for row in active_failures if row["id"] not in override_ids})
    report = {
        "units": len(plan["units"]),
        "active_failures": len(active_failures),
        "active_failure_codes": dict(Counter(code for row in active_failures for code in row["reasons"])),
        "regeneration_candidates": len(regenerate),
        "regeneration_codes": dict(Counter(code for row in regenerate for code in row["reasons"])),
        "force_ids": len(forced_ids),
        "failures_detail": active_failures,
        "regeneration_detail": regenerate,
    }
    if args.report:
        args.report.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
    if args.write_force_ids:
        args.write_force_ids.write_text(json.dumps(forced_ids, indent=2) + "\n")
    print(json.dumps({key: value for key, value in report.items() if not key.endswith("_detail")}, indent=2))
    if active_failures:
        raise SystemExit(1)


def entry_source_mismatch(unit: dict, cache: dict) -> bool:
    if unit.get("override"):
        return False
    entry = cache.get(unit["id"], {})
    return entry.get("source") != unit["source"] or entry.get("origin") == "reviewed-override"


if __name__ == "__main__":
    main()
