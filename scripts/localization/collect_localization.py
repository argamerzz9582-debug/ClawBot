#!/usr/bin/env python3
"""Collect prose-only Chinese->English edits using syntax-aware boundaries.

The output is an immutable plan: apply_localization.py refuses to apply it if
any source span changed. Protected payloads and code selectors are reported,
never sent to NMT.
"""
from __future__ import annotations
import argparse
import fnmatch
import hashlib
import io
import json
from pathlib import Path
import re
import sys
import tokenize
from typing import Any

from text_mask import HAN_RE, MARKER_RE, MaskedText, mask_text

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
POLICY = json.loads((HERE / "policy.json").read_text())
SKIP_DIRS = {".git", "build", ".dart_tool", ".gradle", "node_modules", ".idea"}
CODE_EXTS = {".dart", ".kt", ".kts"}
SUPPORTED_EXTS = CODE_EXTS | {".md", ".xml", ".json", ".py"}
STRING_TYPES = {"string_literal", "multiline_string_literal"}
COMMENT_TYPES = {"comment", "documentation_comment", "line_comment", "block_comment"}


def matches(rel: str, patterns: list[str]) -> bool:
    return any(fnmatch.fnmatch(rel, pat) for pat in patterns)


def protected_reason(rel: str) -> str | None:
    if matches(rel, POLICY["protected_globs"]):
        return "protected-path"
    if matches(rel, POLICY["compatibility_fixture_globs"]):
        return "compatibility-fixture"
    return None


def is_test(rel: str) -> bool:
    name = Path(rel).name
    return ("/src/test/" in rel or rel.startswith("ui/test/") or "/tests/" in rel
            or ".test." in rel or name.startswith(("test_", "test-")))


class PlanBuilder:
    def __init__(self) -> None:
        self.units: dict[str, dict[str, Any]] = {}
        self.edits: list[dict[str, Any]] = []
        self.skipped: list[dict[str, str]] = []
        self.overrides = self._load_overrides()

    def _load_overrides(self) -> dict[str, str]:
        result: dict[str, str] = {}
        for filename in ("baseline_overrides.json", "manual_overrides.json"):
            path = HERE / filename
            if not path.exists():
                continue
            data = json.loads(path.read_text())
            for source, value in data.items():
                target = value["en"] if isinstance(value, dict) else value
                if not target or HAN_RE.search(target):
                    continue
                # Old product names in reviewed baseline copy must not undo the
                # canonical rebrand. Wire IDs are never collected as prose.
                target = re.sub(r"\b(?:OmniBot|Omnibot|omnibot)\b", "ClawBot", target)
                masked = mask_text(source, markdown=True)
                if HAN_RE.search(masked.text):
                    result[masked.text] = target
        return result

    def skip(self, rel: str, reason: str, excerpt: str, category: str = "literal") -> None:
        excerpt = re.sub(r"\s+", " ", excerpt).strip()
        self.skipped.append({"file": rel, "reason": reason, "category": category, "excerpt": excerpt[:240]})

    @staticmethod
    def bind_override(target: str, tokens: tuple[str, ...]) -> str | None:
        # Reviewed baseline English came from whole source literals and still
        # contains raw `{count}`, `%s`, `$error`, code spans, etc. Rebind those
        # exact values to the masked unit's markers. Manual overrides may
        # already be written in masked form.
        if not MARKER_RE.search(target):
            for index in sorted(range(len(tokens)), key=lambda i: len(tokens[i]), reverse=True):
                token = tokens[index]
                if token and token in target:
                    target = target.replace(token, f"__PH{index}__", 1)
            missing_dynamic = [
                i for i, token in enumerate(tokens)
                if f"__PH{i}__" not in target
                and re.match(r"^(?:\$\{|\$[A-Za-z_]|\{[A-Za-z0-9_]|%(?:\d+\$)?)", token)
            ]
            target_slots = list(re.finditer(
                r"\{[A-Za-z_][A-Za-z0-9_]*\}|%(?:\d+\$)?[-+#0 ]*\d*(?:\.\d+)?[a-zA-Z%]",
                target,
            ))
            # Legacy whole-literal overrides may use `{count}`/`%s` where the
            # current source uses `$messageCount`/`$normalizedMinimum`. With
            # exactly one dynamic value on both sides the mapping is unambiguous.
            if len(missing_dynamic) == 1 and len(target_slots) == 1:
                slot = target_slots[0]
                target = target[:slot.start()] + f"__PH{missing_dynamic[0]}__" + target[slot.end():]
        found = sorted((int(value) for value in MARKER_RE.findall(target)))
        if found != list(range(len(tokens))) or HAN_RE.search(target):
            return None
        return target

    def add(self, rel: str, start: int, end: int, original: str, *, prose: str | None = None,
            category: str, wrapper: str, escape: str = "none", quote: str = "", raw: bool = False,
            language: str = "", markdown: bool = False) -> None:
        source = original if prose is None else prose
        if not HAN_RE.search(source):
            return
        if "__PH" in source:
            self.skip(rel, "preexisting-placeholder", source, category)
            return
        try:
            masked = mask_text(source, code=wrapper == "code", markdown=markdown)
        except ValueError as exc:
            self.skip(rel, f"mask-error:{exc}", source, category)
            return
        if not HAN_RE.search(masked.text):
            self.skip(rel, "han-only-in-protected-token", source, category)
            return
        if len(masked.text) > 2400:
            self.skip(rel, "unit-too-long", source, category)
            return
        uid = hashlib.sha256(masked.text.encode()).hexdigest()[:24]
        override = self.overrides.get(masked.text)
        if override is not None:
            override = self.bind_override(override, tuple(masked.tokens))
            if override is None:
                self.skip(rel, "override-placeholder-mismatch", source, category)
        unit = self.units.setdefault(uid, {
            "id": uid, "source": masked.text, "tokens": list(masked.tokens),
            "occurrences": 0, "override": override,
        })
        if unit["override"] is None and override is not None:
            unit["override"] = override
        if unit["tokens"] != list(masked.tokens):
            # The masked prose is identical, so marker count must be identical;
            # token values intentionally belong to each occurrence.
            if len(unit["tokens"]) != len(masked.tokens):
                raise AssertionError(f"marker collision for {uid}")
        unit["occurrences"] += 1
        self.edits.append({
            "file": rel, "start": start, "end": end, "original": original,
            "unit": uid, "category": category, "tokens": list(masked.tokens),
            "escape": escape, "quote": quote, "raw": raw, "language": language,
        })


def byte_to_char_map(data: bytes) -> list[int]:
    result = [0] * (len(data) + 1)
    char_index = 0
    i = 0
    while i < len(data):
        byte = data[i]
        size = 1 if byte < 0x80 else 2 if byte < 0xE0 else 3 if byte < 0xF0 else 4
        for j in range(i, min(i + size, len(data))):
            result[j] = char_index
        i += size
        char_index += 1
        result[i] = char_index
    return result


def call_name_near(node, src: bytes) -> str:
    def name_before(position: int) -> str:
        prefix = src[max(0, position - 400):position].decode("utf-8", "replace")
        match = re.search(r"([A-Za-z_][A-Za-z0-9_]*)\s*(?:<[^<>]*>)?\s*$", prefix)
        return match.group(1) if match else ""

    current = node.parent
    trailing_lambda = None
    for _ in range(8):
        if current is None:
            return ""
        if current.type in {"lambda_literal", "annotated_lambda", "lambda_expression"} and trailing_lambda is None:
            trailing_lambda = current
        # Kotlin's grammar may span an entire fluent chain in one
        # call_expression, while value_arguments still starts at the actual
        # call's '('. Reading immediately before that delimiter returns
        # `replace` in `take(...).replace(Regex(...), value)` rather than
        # `take` (or the nested `Regex`). The same rule covers Dart arguments.
        if current.type in {"value_arguments", "arguments"}:
            name = name_before(current.start_byte)
            if name:
                return name
        if current.type in {"call_expression", "method_invocation", "function_expression_invocation"}:
            if trailing_lambda is not None:
                # In require(value.startsWith(...)) { message }, the message
                # belongs to require, not startsWith. The argument list ending
                # immediately before the lambda identifies its actual owner.
                candidates = []
                stack = [current]
                while stack:
                    candidate = stack.pop()
                    if candidate.start_byte >= trailing_lambda.start_byte:
                        continue
                    if candidate.type == "value_arguments" and candidate.end_byte <= trailing_lambda.start_byte:
                        candidates.append(candidate)
                    stack.extend(candidate.children)
                if candidates:
                    owner = max(candidates, key=lambda item: item.end_byte)
                    return name_before(owner.start_byte)
                return name_before(trailing_lambda.start_byte)
            prefix = src[current.start_byte:node.start_byte].decode("utf-8", "replace")
            names = re.findall(r"([A-Za-z_][A-Za-z0-9_]*)\s*(?:\(|$)", prefix)
            if names:
                return names[0]
            names = re.findall(r"\.\s*([A-Za-z_][A-Za-z0-9_]*)", prefix)
            return names[-1] if names else ""
        current = current.parent
    return ""


def literal_exclusion(node, src: bytes, language: str, rel: str) -> str | None:
    chain = []
    current = node.parent
    while current is not None and len(chain) < 10:
        chain.append(current)
        current = current.parent
    parent = node.parent
    if parent is None:
        return None
    if parent.type in {"import_or_export", "import_directive", "export_directive", "part_directive", "annotation", "annotation_entry"}:
        return "directive-or-annotation"
    if language == "dart" and parent.type == "pair" and parent.named_children and parent.named_children[0] == node:
        return "map-key"
    if language == "kotlin" and parent.type == "infix_expression":
        text = src[parent.start_byte:parent.end_byte]
        if parent.named_children and parent.named_children[0] == node and re.search(r"\bto\b", text.decode("utf-8", "replace")):
            return "map-key"
    if parent.type in {"equality_expression", "binary_expression"}:
        text = src[parent.start_byte:parent.end_byte].decode("utf-8", "replace")
        if any(op in text for op in ("==", "!=")):
            return "selector-or-comparison"
    for ancestor in chain[:5]:
        if ancestor.type in {"index_expression", "indexing_suffix", "subscript_expression", "array_access"}:
            return "index-key"
        if ancestor.type in {"switch_expression_case", "switch_case", "when_entry"}:
            # Only the compared/selected value is a classifier. The body of a
            # switch/when branch can still contain user-facing text.
            segment = src[ancestor.start_byte:ancestor.end_byte].decode("utf-8", "replace")
            arrow = segment.find("->")
            fat_arrow = segment.find("=>")
            body_at = min(x for x in (arrow, fat_arrow, len(segment)) if x >= 0)
            relative = node.start_byte - ancestor.start_byte
            if ancestor.type == "equality_expression" or relative <= body_at:
                return "selector-or-comparison"
    call = call_name_near(node, src)
    if call in POLICY["classifier_calls"]:
        return f"classifier-call:{call}"
    prefix = src[max(0, node.start_byte - 500):node.start_byte].decode("utf-8", "replace")
    named = re.findall(
        r"(patterns|aliases|dropContains|keywords|keyAliases|metadataKeys)\s*:\s*(?:const\s*)?\[[^\]]*$",
        prefix, re.S,
    )
    if named:
        return f"functional-list:{named[-1]}"
    for ancestor in chain[:4]:
        if ancestor.type in {"variable_declaration", "property_declaration", "initialized_variable_definition", "local_variable_declaration"}:
            text = src[ancestor.start_byte:node.start_byte].decode("utf-8", "replace")
            if re.search(r"\b\w*(?:regex|pattern|matcher)\w*\s*(?::|=)", text, re.I):
                return "regex-or-pattern"
            break
    return None


def dangerous_payload(raw: str, *, raw_string: bool) -> str | None:
    stripped = raw.strip()
    if re.match(r"^(?:#!|data:|event:|id:|retry:|adb\s|am\s|pm\s|sh\s|bash\s|SELECT\s|CREATE\s+TABLE)", stripped, re.I | re.S):
        return "path-uri-or-command"
    if re.match(r"^(?:/\S+|[A-Za-z]:\\\S*|[a-z][a-z0-9+.-]*://\S+)$", stripped, re.I):
        return "path-uri-or-command"
    if re.match(r"^[\[{]\s*[\"'{__PH]", stripped) and ('"' in stripped or "'" in stripped) and (":" in stripped or "{" in stripped):
        return "structured-payload"
    if stripped.startswith("<?xml") or (stripped.startswith("<") and re.search(r"</?[A-Za-z][^>]*>", stripped)):
        return "markup-payload"
    # Regex-heavy literals are not prose even outside a direct RegExp call.
    # Do not confuse log tags such as [ImagePrewarmCache] or prose such as
    # choices[0] with a character class: require a range, negation, or escape.
    regex_class = r"\[[^\]\r\n]*(?:\^|[A-Za-z0-9]-[A-Za-z0-9]|\\[dDsSwWpP])[^\]\r\n]*\]"
    if re.search(r"\\[dDsSwWbBAZz]|\\p\{|" + regex_class, raw) or (raw_string and re.search(r"[|^$*+?]\S*[|^$*+?]", raw)):
        return "regex-payload"
    if ("\\n" in raw or "\n" in raw) and re.search(r"(?:\\?[\"']\s*:\s*|<\w+[ >]|^\s*(?:const|val|var|fun|if|for)\b)", raw, re.M):
        return "embedded-source-or-payload"
    return None


def split_literal(token: str, language: str) -> tuple[str, str, str, bool] | None:
    if language == "dart":
        m = re.match(r"(r?)('''|\"\"\"|'|\")", token)
        if not m or not token.endswith(m.group(2)):
            return None
        raw = bool(m.group(1)); quote = m.group(2); prefix = m.group(0)
    else:
        if token.startswith('"""') and token.endswith('"""'):
            raw = True; quote = '"""'; prefix = '"""'
        elif token.startswith('"') and token.endswith('"'):
            raw = False; quote = '"'; prefix = '"'
        else:
            return None
    return prefix, quote, token[len(prefix):len(token) - len(quote)], raw


def add_comment(builder: PlanBuilder, rel: str, text: str, base: int, category: str = "comment") -> None:
    lines = text.splitlines(keepends=True)
    offset = 0
    for line in lines:
        content = line.rstrip("\r\n")
        if content.lstrip().startswith("//"):
            lead = len(content) - len(content.lstrip())
            start = lead + 2
        elif content.lstrip().startswith("<!--"):
            lead = len(content) - len(content.lstrip())
            start = lead + 4
        else:
            m = re.match(r"\s*(?:/\*+|\*/|\*)?\s?", content)
            start = m.end() if m else 0
        while start < len(content) and content[start].isspace():
            start += 1
        end = len(content)
        if content[start:end].endswith("*/"):
            end -= 2
        elif content[start:end].endswith("-->"):
            end -= 3
        while end > start and content[end - 1].isspace():
            end -= 1
        segment = content[start:end]
        if HAN_RE.search(segment):
            builder.add(rel, base + offset + start, base + offset + end, segment,
                        category=category, wrapper="comment", markdown=True)
        offset += len(line)


def collect_tree_sitter(builder: PlanBuilder, rel: str, text: str, *, include_tests: bool) -> None:
    from tree_sitter import Language, Parser
    import tree_sitter_dart
    import tree_sitter_kotlin
    path = Path(rel)
    language = "dart" if path.suffix == ".dart" else "kotlin"
    module = tree_sitter_dart if language == "dart" else tree_sitter_kotlin
    src = text.encode()
    tree = Parser(Language(module.language())).parse(src)
    if tree.root_node.has_error:
        # Error recovery can turn large regions into string_content and pair
        # unrelated quotes. Never silently collect from or ignore such a file;
        # require exact reviewed edits and a grammar-regression check instead.
        excerpt = next((line.strip() for line in text.splitlines() if HAN_RE.search(line)), text[:240])
        builder.skip(rel, "tree-sitter-error-requires-review", excerpt)
        return
    offsets = byte_to_char_map(src)
    stack = [tree.root_node]
    while stack:
        node = stack.pop()
        stack.extend(reversed(node.children))
        a, b = offsets[node.start_byte], offsets[node.end_byte]
        token = text[a:b]
        if node.type in COMMENT_TYPES:
            if HAN_RE.search(token):
                add_comment(builder, rel, token, a)
            continue
        if node.type not in STRING_TYPES or not HAN_RE.search(token):
            continue
        nested_han = False
        descendants = list(node.children)
        while descendants:
            child = descendants.pop()
            if child.type in STRING_TYPES and HAN_RE.search(src[child.start_byte:child.end_byte].decode("utf-8", "replace")):
                nested_han = True
                break
            descendants.extend(child.children)
        if nested_han:
            # Translate innermost literals first. On the next collection pass
            # this outer interpolation is a single non-overlapping edit.
            builder.skip(rel, "nested-interpolation-deferred", token)
            continue
        if is_test(rel) and not include_tests:
            builder.skip(rel, "tests-deferred", token)
            continue
        parsed = split_literal(token, language)
        if not parsed:
            builder.skip(rel, "unsupported-literal", token)
            continue
        prefix, quote, inner, raw_string = parsed
        exclusion = literal_exclusion(node, src, language, rel)
        if exclusion:
            builder.skip(rel, exclusion, token)
            continue
        payload = dangerous_payload(inner, raw_string=raw_string)
        if payload:
            builder.skip(rel, payload, token)
            continue
        inner_start = a + len(prefix)
        if len(quote) == 3:
            lines = inner.splitlines(keepends=True)
            line_offset = 0
            for line in lines:
                plain = line.rstrip("\r\n")
                left = len(plain) - len(plain.lstrip())
                right = len(plain.rstrip())
                segment = plain[left:right]
                if HAN_RE.search(segment):
                    if "${" in inner and inner.count("${") != inner.count("}"):
                        builder.skip(rel, "multiline-interpolation", segment)
                    else:
                        builder.add(rel, inner_start + line_offset + left, inner_start + line_offset + right,
                                    segment, category="string", wrapper="code", escape="code",
                                    quote=quote[0], raw=False, language=language)
                line_offset += len(line)
        else:
            builder.add(rel, inner_start, inner_start + len(inner), inner,
                        category="string", wrapper="code", escape="code", quote=quote,
                        raw=raw_string, language=language)


MD_BLOCK = re.compile(r"^(\s*)(?:#{1,6}\s+|>\s?|[-+*]\s+|\d+[.)]\s+)")


def collect_markdown(builder: PlanBuilder, rel: str, text: str, *, include_tests: bool) -> None:
    lines = text.splitlines(keepends=True)
    offsets = [0]
    for line in lines:
        offsets.append(offsets[-1] + len(line))
    fence: str | None = None
    i = 0
    frontmatter = lines and lines[0].strip() == "---"
    while i < len(lines):
        stripped = lines[i].strip()
        if frontmatter:
            if i > 0 and stripped == "---":
                frontmatter = False
            i += 1; continue
        fm = re.match(r"^\s*(`{3,}|~{3,})", lines[i])
        if fm:
            marker = fm.group(1)[0] * 3
            if fence is None:
                fence = marker
            elif marker == fence:
                fence = None
            if HAN_RE.search(lines[i]):
                builder.skip(rel, "markdown-fence-info", lines[i], "markdown-code")
            i += 1; continue
        if fence is not None:
            if HAN_RE.search(lines[i]):
                builder.skip(rel, "fenced-code", lines[i], "markdown-code")
            i += 1; continue
        if "<!--" in lines[i]:
            block = lines[i]
            j = i
            while "-->" not in block and j + 1 < len(lines):
                j += 1; block += lines[j]
            add_comment(builder, rel, block, offsets[i], "markdown-comment")
            i = j + 1; continue
        if not stripped or stripped == "---" or re.match(r"^\s*\|?\s*:?-{3,}", lines[i]):
            i += 1; continue
        if re.match(r"^(?:    |\t)", lines[i]) and not MD_BLOCK.match(lines[i]):
            if HAN_RE.search(lines[i]):
                builder.skip(rel, "indented-code", lines[i], "markdown-code")
            i += 1; continue
        # Tables are edited cell-by-cell, preserving delimiters and alignment.
        if "|" in lines[i] and lines[i].lstrip().startswith("|"):
            base = offsets[i]
            for m in re.finditer(r"[^|]+", lines[i].rstrip("\r\n")):
                seg = m.group(0)
                if re.match(r"^\s*:?-{3,}:?\s*$", seg) or not HAN_RE.search(seg):
                    continue
                left = len(seg) - len(seg.lstrip()); right = len(seg.rstrip())
                builder.add(rel, base + m.start() + left, base + m.start() + right,
                            seg[left:right], category="markdown-table", wrapper="markdown", markdown=True)
            i += 1; continue
        if MD_BLOCK.match(lines[i]) or lines[i].lstrip().startswith(("<", "[")):
            line = lines[i].rstrip("\r\n")
            prefix_match = MD_BLOCK.match(line)
            start = prefix_match.end() if prefix_match else len(line) - len(line.lstrip())
            # HTML tag lines often have prose after/between tags; mask the tags.
            end = len(line.rstrip())
            segment = line[start:end]
            if HAN_RE.search(segment):
                builder.add(rel, offsets[i] + start, offsets[i] + end, segment,
                            category="markdown-block", wrapper="markdown", markdown=True)
            i += 1; continue
        # Join a prose paragraph so the model sees complete sentences.
        j = i
        while j < len(lines):
            s = lines[j].strip()
            if not s or re.match(r"^\s*(`{3,}|~{3,})", lines[j]) or (j > i and MD_BLOCK.match(lines[j])):
                break
            if re.match(r"^(?:    |\t)", lines[j]) or (lines[j].lstrip().startswith("|") and j > i):
                break
            j += 1
        start = len(lines[i]) - len(lines[i].lstrip())
        end = len(lines[j - 1].rstrip("\r\n").rstrip())
        raw = text[offsets[i] + start:offsets[j - 1] + end]
        if HAN_RE.search(raw):
            prose = re.sub(r"\s*\n\s*", " ", raw)
            builder.add(rel, offsets[i] + start, offsets[j - 1] + end, raw, prose=prose,
                        category="markdown-paragraph", wrapper="markdown", markdown=True)
        i = max(j, i + 1)


def collect_python(builder: PlanBuilder, rel: str, text: str, *, include_tests: bool) -> None:
    lines = text.splitlines(keepends=True)
    starts = [0]
    for line in lines:
        starts.append(starts[-1] + len(line))
    def pos(p):
        row, col = p
        return starts[row - 1] + col
    try:
        tokens = list(tokenize.generate_tokens(io.StringIO(text).readline))
    except (tokenize.TokenError, IndentationError) as exc:
        builder.skip(rel, f"python-tokenize:{type(exc).__name__}", text[:200], "file")
        return
    for token in tokens:
        if token.type == tokenize.COMMENT and HAN_RE.search(token.string):
            add_comment(builder, rel, "#" + token.string[1:], pos(token.start), "python-comment")
        elif token.type == tokenize.STRING and HAN_RE.search(token.string):
            if is_test(rel) and not include_tests:
                builder.skip(rel, "tests-deferred", token.string); continue
            m = re.match(r"(?i)([rubf]*)('''|\"\"\"|'|\")", token.string)
            if not m:
                builder.skip(rel, "python-unsupported-literal", token.string); continue
            prefix, quote = m.group(1), m.group(2)
            if "f" in prefix.lower() or "b" in prefix.lower():
                builder.skip(rel, "python-f-or-bytes-literal", token.string); continue
            inner = token.string[len(prefix) + len(quote):-len(quote)]
            payload = dangerous_payload(inner, raw_string="r" in prefix.lower())
            if payload:
                builder.skip(rel, payload, token.string); continue
            if len(quote) == 3:
                add_comment(builder, rel, inner, pos(token.start) + len(prefix) + len(quote), "python-docstring")
            else:
                start = pos(token.start) + len(prefix) + len(quote)
                builder.add(rel, start, start + len(inner), inner, category="python-string",
                            wrapper="code", escape="code", quote=quote,
                            raw="r" in prefix.lower(), language="python")


class JsonCollector:
    def __init__(self, builder: PlanBuilder, rel: str, text: str) -> None:
        self.b, self.rel, self.s, self.i = builder, rel, text, 0

    def ws(self):
        while self.i < len(self.s) and self.s[self.i] in " \t\r\n":
            self.i += 1

    def string(self) -> tuple[int, int, str]:
        assert self.s[self.i] == '"'
        start = self.i + 1
        self.i += 1
        while self.i < len(self.s):
            if self.s[self.i] == "\\":
                self.i += 2; continue
            if self.s[self.i] == '"':
                end = self.i; self.i += 1
                return start, end, self.s[start:end]
            self.i += 1
        raise ValueError("unterminated JSON string")

    def value(self, key: str | None, path: str):
        self.ws()
        if self.i >= len(self.s):
            raise ValueError("unexpected EOF")
        c = self.s[self.i]
        if c == '"':
            a, b, raw = self.string()
            if HAN_RE.search(raw):
                allowed = key in POLICY["json_value_keys"]
                if allowed:
                    self.b.add(self.rel, a, b, raw, category="json-value", wrapper="json",
                               escape="json", markdown=True)
                else:
                    self.b.skip(self.rel, f"json-key-not-allowlisted:{key}", raw, "json-value")
            return
        if c == "{":
            self.i += 1; self.ws()
            while self.i < len(self.s) and self.s[self.i] != "}":
                _, _, key = self.string(); self.ws()
                assert self.s[self.i] == ":"; self.i += 1
                self.value(key, f"{path}.{key}"); self.ws()
                if self.i < len(self.s) and self.s[self.i] == ",":
                    self.i += 1; self.ws(); continue
                break
            assert self.s[self.i] == "}"; self.i += 1; return
        if c == "[":
            self.i += 1; self.ws(); index = 0
            while self.i < len(self.s) and self.s[self.i] != "]":
                self.value(key, f"{path}[{index}]"); index += 1; self.ws()
                if self.i < len(self.s) and self.s[self.i] == ",":
                    self.i += 1; self.ws(); continue
                break
            assert self.s[self.i] == "]"; self.i += 1; return
        m = re.match(r"(?:true|false|null|-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)", self.s[self.i:])
        if not m:
            raise ValueError(f"invalid JSON at {self.i}")
        self.i += m.end()

    def run(self):
        self.value(None, "$")
        self.ws()
        if self.i != len(self.s):
            raise ValueError("trailing JSON data")


def collect_xml(builder: PlanBuilder, rel: str, text: str) -> None:
    for m in re.finditer(r"<!--[\s\S]*?-->", text):
        if HAN_RE.search(m.group(0)):
            add_comment(builder, rel, m.group(0), m.start(), "xml-comment")
    masked = re.sub(r"<!--[\s\S]*?-->", lambda m: " " * len(m.group(0)), text)
    allowed = set(POLICY["xml_attributes"])
    for tag in re.finditer(r"<[^>]+>", masked):
        if tag.group(0).startswith(("<?", "<!")):
            continue
        for attr in re.finditer(r"([:\w.-]+)\s*=\s*([\"'])(.*?)\2", tag.group(0), re.S):
            local = attr.group(1).split(":")[-1]
            value = attr.group(3)
            if local not in allowed or not HAN_RE.search(value):
                continue
            start = tag.start() + attr.start(3)
            builder.add(rel, start, start + len(value), value, category="xml-attribute",
                        wrapper="xml", escape="xml_attr", markdown=True)
    cursor = 0
    for tag in re.finditer(r"<[^>]+>", masked):
        raw = masked[cursor:tag.start()]
        if HAN_RE.search(raw):
            left = len(raw) - len(raw.lstrip()); right = len(raw.rstrip())
            value = raw[left:right]
            if value and not value.startswith("<![CDATA["):
                builder.add(rel, cursor + left, cursor + right, value, category="xml-text",
                            wrapper="xml", escape="xml_text", markdown=True)
        cursor = tag.end()
    tail = masked[cursor:]
    if HAN_RE.search(tail.strip()):
        builder.skip(rel, "xml-tail-text", tail, "xml-text")


def iter_files(root: Path):
    for path in sorted(root.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(root).as_posix()
        if SKIP_DIRS.intersection(path.relative_to(root).parts):
            continue
        if path.suffix in SUPPORTED_EXTS or path.name == "LICENSE":
            yield rel, path


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", type=Path, default=ROOT)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--include-tests", action="store_true")
    parser.add_argument("--only", action="append", default=[], help="fnmatch path filter; repeatable")
    args = parser.parse_args()
    builder = PlanBuilder()
    seen_files = 0
    for rel, path in iter_files(args.root):
        if args.only and not any(fnmatch.fnmatch(rel, pat) for pat in args.only):
            continue
        try:
            text = path.read_text()
        except UnicodeDecodeError:
            continue
        if not HAN_RE.search(text):
            continue
        seen_files += 1
        reason = protected_reason(rel)
        if reason:
            builder.skip(rel, reason, text[:300], "file")
            continue
        suffix = path.suffix
        if suffix in CODE_EXTS:
            collect_tree_sitter(builder, rel, text, include_tests=args.include_tests)
        elif suffix == ".md" or path.name == "LICENSE":
            if is_test(rel) and not args.include_tests:
                builder.skip(rel, "tests-deferred", text[:240], "file")
            else:
                collect_markdown(builder, rel, text, include_tests=args.include_tests)
        elif suffix == ".json":
            if is_test(rel) and not args.include_tests:
                builder.skip(rel, "tests-deferred", text[:240], "file")
            else:
                JsonCollector(builder, rel, text).run()
        elif suffix == ".xml":
            collect_xml(builder, rel, text)
        elif suffix == ".py":
            collect_python(builder, rel, text, include_tests=args.include_tests)
    plan = {
        "version": 1,
        "root": str(args.root.resolve()),
        "units": sorted(builder.units.values(), key=lambda x: x["id"]),
        "edits": builder.edits,
        "skipped": builder.skipped,
    }
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(plan, ensure_ascii=False, indent=2) + "\n")
    reasons: dict[str, int] = {}
    for item in builder.skipped:
        reasons[item["reason"]] = reasons.get(item["reason"], 0) + 1
    print(json.dumps({
        "han_files": seen_files, "units": len(builder.units), "edits": len(builder.edits),
        "overrides": sum(1 for u in builder.units.values() if u["override"]),
        "skipped": len(builder.skipped), "skip_reasons": dict(sorted(reasons.items())),
        "output": str(args.output),
    }, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
