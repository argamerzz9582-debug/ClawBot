#!/usr/bin/env python3
"""Extract exact reviewed Chinese->English UI pairs from the git baseline.

Only complete literals are emitted.  These are not a word glossary: callers must
never apply them as substring or token replacements in source code.
"""
from __future__ import annotations
import argparse
import json
import re
import subprocess
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HAN = re.compile(r"[\u3400-\u9fff\uf900-\ufaff]")


def head(path: str) -> str | None:
    proc = subprocess.run(
        ["git", "show", f"HEAD:{path}"], cwd=ROOT, text=True,
        stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
    )
    return proc.stdout if proc.returncode == 0 else None


def unquote_dart(raw: str) -> str:
    quote = raw[0]
    assert raw[-1] == quote and quote in "'\""
    body = raw[1:-1]
    out: list[str] = []
    i = 0
    escapes = {"n": "\n", "r": "\r", "t": "\t", "b": "\b", "f": "\f", "v": "\v", "\\": "\\", "'": "'", '"': '"', "$": "$"}
    while i < len(body):
        if body[i] != "\\":
            out.append(body[i]); i += 1; continue
        i += 1
        if i >= len(body):
            out.append("\\"); break
        c = body[i]; i += 1
        if c == "u":
            if i < len(body) and body[i] == "{":
                end = body.index("}", i)
                out.append(chr(int(body[i + 1:end], 16))); i = end + 1
            else:
                out.append(chr(int(body[i:i + 4], 16))); i += 4
        elif c == "x":
            out.append(chr(int(body[i:i + 2], 16))); i += 2
        else:
            out.append(escapes.get(c, c))
    return "".join(out)


def english_map_byte_bounds(text: str) -> tuple[int, int]:
    """Return byte bounds for _exactEn, excluding every later locale map."""
    en_start = re.search(r"\b_exactEn\s*=\s*", text)
    en_end = re.search(r"\b_exactPt\s*=\s*", text)
    if not en_start or not en_end or en_start.end() >= en_end.start():
        raise ValueError("legacy_text_localizer English map boundaries not found")
    return (
        len(text[:en_start.end()].encode()),
        len(text[:en_end.start()].encode()),
    )


def collect() -> dict[str, dict[str, str]]:
    pairs: dict[str, dict[str, str]] = {}
    inline_pairs: dict[str, dict[str, str]] = {}

    def add(zh: str, en: str, source: str, store: dict[str, dict[str, str]] | None = None) -> None:
        destination = pairs if store is None else store
        if not HAN.search(zh) or HAN.search(en) or zh == en or not en.strip():
            return
        old = destination.get(zh)
        if old and old["en"] != en:
            # Ambiguous pairs are unsafe as global exact-literal overrides.
            old["en"] = ""
            old["source"] = "ambiguous"
            return
        if old and not old["en"]:
            return
        if old:
            # Set-backed ARB key intersections must not make provenance vary
            # between Python hash seeds when several keys share one pair.
            old["source"] = min(old["source"], source)
            return
        destination[zh] = {"en": en, "source": source}

    # The baseline localizer contains separate English, Portuguese, and
    # Arabic maps. Only _exactEn is a Chinese->English source of truth;
    # walking the other maps used to mark core actions such as Cancel and
    # Save ambiguous and silently forced them through machine translation.
    try:
        from tree_sitter import Language, Parser
        import tree_sitter_dart
        text = head("ui/lib/l10n/legacy_text_localizer.dart")
        if text:
            src = text.encode()
            en_bytes = english_map_byte_bounds(text)
            tree = Parser(Language(tree_sitter_dart.language())).parse(src)
            def walk(node):
                if node.type == "pair" and en_bytes[0] <= node.start_byte < en_bytes[1]:
                    children = [c for c in node.named_children if c.type == "string_literal"]
                    if len(children) == 2:
                        a = src[children[0].start_byte:children[0].end_byte].decode()
                        b = src[children[1].start_byte:children[1].end_byte].decode()
                        if a[0] in "'\"" and b[0] in "'\"" and not a.startswith("r"):
                            add(unquote_dart(a), unquote_dart(b), "legacy_text_localizer")
                for child in node.children:
                    walk(child)
            walk(tree.root_node)
        # Many Flutter pages kept their reviewed pair inline as `_text(zh, en)`
        # rather than in the central map. Extract complete two-literal calls
        # from clean HEAD so test expectations can follow the exact production
        # copy selected by the original native-English migration.
        dart_files = subprocess.check_output(
            ["git", "ls-tree", "-r", "--name-only", "HEAD", "ui/lib"],
            cwd=ROOT, text=True,
        ).splitlines()
        parser = Parser(Language(tree_sitter_dart.language()))
        for rel in dart_files:
            if not rel.endswith(".dart") or rel.endswith("legacy_text_localizer.dart"):
                continue
            page = head(rel)
            if not page or "_text" not in page or not HAN.search(page):
                continue
            page_src = page.encode()
            page_tree = parser.parse(page_src)
            stack = [page_tree.root_node]
            while stack:
                node = stack.pop()
                if node.type == "arguments":
                    before = page_src[max(0, node.start_byte - 40):node.start_byte].decode("utf-8", "replace")
                    if re.search(r"\b_text\s*$", before):
                        literals = []
                        for argument in node.named_children:
                            direct = [child for child in argument.named_children if child.type == "string_literal"]
                            if argument.type == "argument" and len(argument.named_children) == 1 and len(direct) == 1:
                                literals.append(direct[0])
                        if len(literals) == 2 and len(node.named_children) == 2:
                            raw_pair = [page_src[item.start_byte:item.end_byte].decode() for item in literals]
                            if all(raw and raw[0] in "'\"" and not raw.startswith(("r", "'''", '\"\"\"')) for raw in raw_pair):
                                add(unquote_dart(raw_pair[0]), unquote_dart(raw_pair[1]), f"{rel}:_text", inline_pairs)
                stack.extend(node.children)
        # Central localizer/ARB/XML mappings keep priority. Inline page copy is
        # often context-specific for short labels, so conflicting or internally
        # ambiguous inline values are never promoted to global overrides.
        for zh, item in inline_pairs.items():
            if not item["en"]:
                continue
            existing = pairs.get(zh)
            if existing is None:
                pairs[zh] = item
            elif existing["en"] and existing["en"] != item["en"]:
                continue
    except ImportError:
        pass

    en = json.loads(head("ui/lib/l10n/app_en.arb") or "{}")
    zh = json.loads(head("ui/lib/l10n/app_zh.arb") or "{}")
    for key in en.keys() & zh.keys():
        if not key.startswith("@") and isinstance(en[key], str) and isinstance(zh[key], str):
            add(zh[key], en[key], f"arb:{key}")

    for module in ("app", "accessibility", "assists", "baselib", "clawbot-flow-android"):
        zh_xml = head(f"{module}/src/main/res/values/strings.xml")
        en_xml = head(f"{module}/src/main/res/values-en/strings.xml")
        if not zh_xml or not en_xml:
            continue
        def values(blob: str) -> dict[str, str]:
            return {e.attrib["name"]: "".join(e.itertext()) for e in ET.fromstring(blob) if e.tag == "string" and "name" in e.attrib}
        zhv, env = values(zh_xml), values(en_xml)
        for key in zhv.keys() & env.keys():
            add(zhv[key], env[key], f"{module}:{key}")

    # Never allow a tiny or ambiguous override to leak into non-UI contexts.
    return {zh: item for zh, item in sorted(pairs.items()) if item["en"]}


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, default=Path(__file__).with_name("baseline_overrides.json"))
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    expected = json.dumps(collect(), ensure_ascii=False, indent=2, sort_keys=True) + "\n"
    if args.check:
        actual = args.output.read_text() if args.output.exists() else ""
        if actual != expected:
            raise SystemExit(f"stale: {args.output}")
        print(f"BASELINE_OVERRIDES_CHECK=PASS entries={len(json.loads(expected))}")
    else:
        args.output.write_text(expected)
        print(f"BASELINE_OVERRIDES entries={len(json.loads(expected))} output={args.output}")


if __name__ == "__main__":
    main()
