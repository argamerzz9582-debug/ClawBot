#!/usr/bin/env python3
"""Compare Dart/Kotlin Tree-sitter errors with each file's original HEAD path.

This is a grammar regression check, not a substitute for dart analyze or the
Kotlin compiler. It deliberately maps renamed paths back to HEAD instead of
assuming that an untracked destination is a new file.
"""
from __future__ import annotations
import argparse
from dataclasses import dataclass
import subprocess
from pathlib import Path

from tree_sitter import Language, Parser
import tree_sitter_dart
import tree_sitter_kotlin

ROOT = Path(__file__).resolve().parents[2]
PARSERS = {
    ".dart": Parser(Language(tree_sitter_dart.language())),
    ".kt": Parser(Language(tree_sitter_kotlin.language())),
    ".kts": Parser(Language(tree_sitter_kotlin.language())),
}
# Path moves whose basename also changed and therefore cannot be inferred from
# path normalization alone. Keep this list explicit and reviewable.
ORIGINAL_PATHS = {
    "clawbot-flow-android/src/main/java/com/clawbot/ai/flow/ClawBotFlowPythonClient.kt":
        "omniflow-android/src/main/java/cn/com/omnimind/bot/omniflow/OmniFlowPythonClient.kt",
}
PATH_PART_RENAMES = {
    "omniflow-android": "clawbot-flow-android",
    "omniflow": "clawbotflow",
    "omnimind": "clawbot",
}
SKIP_DIRS = {".git", "build", ".dart_tool", ".gradle", "node_modules"}


@dataclass(frozen=True)
class ParseError:
    kind: str
    row: int
    column: int
    end_row: int
    end_column: int


def parse_errors(path: Path, data: bytes) -> list[ParseError]:
    parser = PARSERS[path.suffix]
    tree = parser.parse(data)
    found: list[ParseError] = []
    stack = [tree.root_node]
    while stack:
        node = stack.pop()
        if node.type == "ERROR" or node.is_missing:
            found.append(ParseError(
                node.type, node.start_point.row, node.start_point.column,
                node.end_point.row, node.end_point.column,
            ))
        stack.extend(reversed(node.children))
    return found


def inherited_error_shape(old: list[ParseError], current: list[ParseError]) -> bool:
    """Allow recovery to improve, but never accept new or reordered errors."""
    if not old or len(current) > len(old):
        return False
    iterator = iter(error.kind for error in old)
    return all(any(kind == candidate for candidate in iterator) for kind in (error.kind for error in current))


def head_bytes(rel: str) -> bytes | None:
    proc = subprocess.run(
        ["git", "show", f"HEAD:{rel}"], cwd=ROOT,
        stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
    )
    return proc.stdout if proc.returncode == 0 else None


def head_paths() -> set[str]:
    return set(subprocess.check_output(
        ["git", "ls-tree", "-r", "--name-only", "HEAD"], cwd=ROOT, text=True,
    ).splitlines())


def current_paths() -> list[str]:
    paths: set[str] = set()
    for base in ("ui/lib", "ui/test"):
        paths.update(p.relative_to(ROOT).as_posix() for p in (ROOT / base).rglob("*.dart"))
    for suffix in ("*.kt", "*.kts"):
        paths.update(
            p.relative_to(ROOT).as_posix() for p in ROOT.rglob(suffix)
            if not SKIP_DIRS.intersection(p.relative_to(ROOT).parts)
        )
    return sorted(paths)


def infer_original(rel: str, baseline: set[str]) -> str | None:
    if rel in baseline:
        return rel
    if rel in ORIGINAL_PATHS:
        return ORIGINAL_PATHS[rel]
    parts = rel.split("/")
    candidates: list[str] = []
    for old_root, new_root in (("clawbot-flow-android", "omniflow-android"),):
        if parts[0] != old_root:
            continue
        tail = [PATH_PART_RENAMES.get(part, part) for part in parts[1:]]
        # Try the inverse brand mapping for every Java package component.
        inverse = {"clawbotflow": "omniflow", "clawbot": "omnimind", "com": "com"}
        java_tail = [
            "cn" if i == 2 and part == "com" else inverse.get(part, part)
            for i, part in enumerate(tail)
        ]
        # Package prefix cn/com/omnimind/bot replaces com/clawbot/ai.
        if java_tail[:3] == ["com", "omnimind", "ai"]:
            java_tail = ["cn", "com", "omnimind", "bot", *java_tail[3:]]
        candidates.append("/".join([new_root, *java_tail]))
    for candidate in candidates:
        if candidate in baseline:
            return candidate
    # For same-basename package moves, uniqueness is sufficient and avoids
    # guessing between similarly named classes.
    basename = parts[-1]
    matches = [p for p in baseline if p.endswith("/" + basename) and Path(p).suffix == Path(rel).suffix]
    return matches[0] if len(matches) == 1 else None


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--verbose", action="store_true")
    args = parser.parse_args()
    baseline = head_paths()
    regressions: list[tuple[str, str | None, list[ParseError], list[ParseError]]] = []
    inherited: list[tuple[str, str, list[ParseError], list[ParseError]]] = []
    parsed: dict[str, int] = {}
    for rel in current_paths():
        data = (ROOT / rel).read_bytes()
        current = parse_errors(Path(rel), data)
        lang = "dart" if rel.endswith(".dart") else "kotlin"
        parsed[lang] = parsed.get(lang, 0) + 1
        if not current:
            continue
        original = infer_original(rel, baseline)
        old_data = head_bytes(original) if original else None
        old = parse_errors(Path(original), old_data) if original and old_data is not None else []
        # Line/column positions can move when comments are translated, and a
        # shorter literal can let Tree-sitter recover with fewer false errors.
        # Accept only an ordered subsequence of the baseline's error kinds.
        if original and inherited_error_shape(old, current):
            inherited.append((rel, original, old, current))
        else:
            regressions.append((rel, original, old, current))
    for rel, original, old, current in inherited:
        print(f"INHERITED {rel} <- {original}: {len(current)} error(s)")
        if args.verbose:
            print(f"  HEAD={old}\n  NOW ={current}")
    for rel, original, old, current in regressions:
        print(f"REGRESSION {rel} <- {original}: HEAD={old} NOW={current}")
    print(
        f"TREE_SITTER_AUDIT parsed_dart={parsed.get('dart', 0)} "
        f"parsed_kotlin={parsed.get('kotlin', 0)} inherited_files={len(inherited)} "
        f"regressions={len(regressions)}"
    )
    raise SystemExit(1 if regressions else 0)


if __name__ == "__main__":
    main()
