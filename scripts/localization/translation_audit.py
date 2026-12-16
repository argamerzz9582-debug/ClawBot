#!/usr/bin/env python3
"""Structural and mixed-prose acceptance gates for localized units."""
from __future__ import annotations

from collections import Counter
import re

from text_mask import HAN_RE, MARKER_RE, MaskedText, normalize_english, validate_translation

FULLWIDTH_RE = re.compile(r"[。！？，；：（）【】、＀-￯]")
CJK_NON_HAN_RE = re.compile(r"[぀-ヿ가-힯]")
LINK_RE = re.compile(r"!?\[[^\]\n]*\]\(__PH\d+__\)")
ASSIGNMENT_RE = re.compile(r"(?<![A-Za-z0-9_])([A-Za-z_][A-Za-z0-9_.-]*)=")
CAMEL_RE = re.compile(r"(?<![A-Za-z0-9_])(?:[a-z][A-Za-z0-9_]*[A-Z][A-Za-z0-9_]*|[A-Z]{2,}[A-Za-z0-9]*[a-z][A-Za-z0-9_]*)(?![A-Za-z0-9_])")
DOTTED_RE = re.compile(r"(?<![A-Za-z0-9_])([A-Za-z_][A-Za-z0-9_]*(?:\.[A-Za-z0-9_]+)+)(?![A-Za-z0-9_])")
HTML_TOKEN_RE = re.compile(r"^</?([A-Za-z][A-Za-z0-9-]*)\b[^>]*>$")


def _without_markers(text: str) -> str:
    return MARKER_RE.sub("", text)


def _restore(text: str, tokens: tuple[str, ...]) -> str:
    return MARKER_RE.sub(lambda match: tokens[int(match.group(1))], text)


def _bold_errors(source: str, target: str) -> list[str]:
    errors: list[str] = []
    if source.count("**") != target.count("**"):
        return ["markdown-bold-count"]
    source_parts = source.split("**")
    target_parts = target.split("**")
    if len(source_parts) % 2 == 1:
        if len(target_parts) % 2 == 0:
            return ["markdown-bold-unbalanced"]
        for index in range(1, len(target_parts), 2):
            value = target_parts[index]
            if not value or value != value.strip():
                errors.append("markdown-bold-whitespace")
                break
        source_has_terminal_punctuation = any(
            re.search(r"[.!?,;:。！？，；：]$", source_parts[index])
            for index in range(1, len(source_parts), 2)
        )
        if not source_has_terminal_punctuation and any(
            re.search(r"[.!?,;:]$", target_parts[index].rstrip())
            for index in range(1, len(target_parts), 2)
        ):
            errors.append("markdown-bold-pulled-punctuation")
    return errors


def _html_errors(source: str, target: str, tokens: tuple[str, ...]) -> list[str]:
    def tag_events(text: str) -> list[tuple[bool, str, bool]]:
        events: list[tuple[bool, str, bool]] = []
        for match in MARKER_RE.finditer(text):
            token = tokens[int(match.group(1))]
            html = HTML_TOKEN_RE.match(token)
            if html:
                events.append((token.startswith("</"), html.group(1).lower(), token.rstrip().endswith("/>")))
        return events

    expected = tag_events(source)
    if not expected:
        return []
    # Markdown collection can place an opening <Note> and its closing </Note>
    # in different units, and Dart generics such as <String, dynamic> use the
    # same masked-token path. The source is trusted; require the exact tag event
    # order rather than demanding that each isolated unit form its own tree.
    return [] if tag_events(target) == expected else ["html-tag-order"]


def audit_unit(unit: dict, target: str, *, origin: str = "") -> list[str]:
    """Return deterministic failure codes; an empty list means safe to render."""
    source: str = unit["source"]
    tokens = tuple(unit["tokens"])
    errors: list[str] = []
    try:
        normalized = normalize_english(validate_translation(MaskedText(source, tokens), target))
    except ValueError:
        return ["placeholder-or-han"]

    if FULLWIDTH_RE.search(target):
        errors.append("fullwidth-punctuation")
    if CJK_NON_HAN_RE.search(target) or "�" in target:
        errors.append("unexpected-cjk-or-replacement")
    plain = _without_markers(target)
    if re.search(r"__PH|PH__|_PH\d", plain, re.IGNORECASE):
        errors.append("mutated-placeholder-text")
    if re.search(r"[A-Za-z]_{3,}|_{3,}[A-Za-z]", plain) and not re.search(r"_{3,}", _without_markers(source)):
        errors.append("suspicious-underscore-run")
    residue_probe = re.sub(r"__[^_\n]+__", "", plain)
    if re.search(r"[A-Za-z]{4,}__|\b[a-z]{3,}ww\b", residue_probe):
        errors.append("placeholder-residue")

    errors.extend(_bold_errors(source, normalized))
    if len(LINK_RE.findall(source)) != len(LINK_RE.findall(normalized)):
        errors.append("markdown-link-count")
    if re.search(r"\]\s+\(\s*(?:__PH\d+__|https?://|#|/|\./)", normalized):
        errors.append("markdown-link-spacing")

    source_ticks = [tokens[int(m.group(1))] for m in MARKER_RE.finditer(source) if re.fullmatch(r"`+", tokens[int(m.group(1))])]
    target_ticks = [tokens[int(m.group(1))] for m in MARKER_RE.finditer(normalized) if re.fullmatch(r"`+", tokens[int(m.group(1))])]
    if source_ticks != target_ticks:
        errors.append("code-span-delimiters")

    errors.extend(_html_errors(source, normalized, tokens))

    rendered_source = _restore(source, tokens)
    rendered_target = _restore(normalized, tokens)
    for index, token in enumerate(tokens):
        if re.fullmatch(r"\$[A-Za-z_][A-Za-z0-9_]*", token):
            # In Dart/Kotlin `$countitems` addresses a different variable than
            # `$count` + `items`. Braced `${...}` interpolations do not need it.
            for marker in re.finditer(rf"__PH{index}__(?=[A-Za-z0-9_])", normalized):
                errors.append("interpolated-identifier-gluing")
                break
    for match in re.finditer(r"[A-Za-z_][A-Za-z0-9_.-]*=\s*__PH(\d+)__", source):
        marker = f"=__PH{match.group(1)}__"
        if re.search(re.escape(marker) + r"[A-Za-z0-9_]", normalized):
            errors.append("assignment-value-gluing")
    for match in ASSIGNMENT_RE.finditer(rendered_source):
        key = match.group(1)
        exact = f"{key}="
        if rendered_target.count(exact) < rendered_source.count(exact):
            errors.append(f"assignment:{key}")
            break
        # `route= $x` is not the same assignment syntax as `route=$x`.
        if match.end() < len(rendered_source) and not rendered_source[match.end()].isspace():
            for target_match in re.finditer(re.escape(exact), rendered_target):
                end = target_match.end()
                if end < len(rendered_target) and rendered_target[end].isspace():
                    errors.append(f"assignment-space:{key}")
                    break

    # Protect identifiers that were not already masked by the collector.
    source_identifiers = Counter(CAMEL_RE.findall(_without_markers(source)) + DOTTED_RE.findall(_without_markers(source)))
    target_identifiers = Counter(CAMEL_RE.findall(_without_markers(normalized)) + DOTTED_RE.findall(_without_markers(normalized)))
    if any(target_identifiers[name] < count for name, count in source_identifiers.items()):
        errors.append("identifier-mutation")

    if origin != "reviewed-override":
        han_count = len(HAN_RE.findall(source))
        letter_count = len(re.findall(r"[A-Za-z]", plain))
        if han_count and letter_count < max(1, int(han_count * 0.75)):
            errors.append("suspicious-truncation")
        source_ascii_letters = len(re.findall(r"[A-Za-z]", _without_markers(source)))
        if source_ascii_letters > max(48, han_count * 4):
            # Mostly-English operational prompts only need their small Chinese
            # spans translated; existing English prose must survive verbatim.
            expected_words = Counter(
                word.lower() for word in re.findall(r"[A-Za-z][A-Za-z0-9'-]{3,}", _without_markers(source))
            )
            actual_words = Counter(
                word.lower() for word in re.findall(r"[A-Za-z][A-Za-z0-9'-]{3,}", _without_markers(normalized))
            )
            if any(actual_words[word] < count for word, count in expected_words.items()):
                errors.append("mixed-english-mutation")

    if source.count("\n") != normalized.count("\n"):
        errors.append("newline-count")
    if any(line.lstrip().startswith("|") for line in source.splitlines()):
        if source.count("|") != normalized.count("|"):
            errors.append("markdown-table-pipes")

    return sorted(set(errors))


def regeneration_reasons(unit: dict, entry: dict) -> list[str]:
    """Select old translations whose generation strategy was unsafe."""
    if unit.get("override"):
        return []
    reasons = audit_unit(unit, entry.get("target", ""), origin=entry.get("origin", ""))
    origin = entry.get("origin", "")
    if "html-marker-fallback" in origin:
        reasons.append("legacy-html-fallback")
    # Bold/link contents were not structurally protected in generation v1.
    # Segmented v2/v3 already protect and validate these spans.
    if "segmented-v" not in origin and ("**" in unit["source"] or LINK_RE.search(unit["source"])):
        reasons.append("legacy-markdown-exposure")
    return sorted(set(reasons))
