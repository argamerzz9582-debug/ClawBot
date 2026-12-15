"""Lossless placeholder masking and target rendering for offline prose NMT."""
from __future__ import annotations
from dataclasses import dataclass
import re

HAN_RE = re.compile(r"[\u3400-\u9fff\uf900-\ufaff]")
MARKER_RE = re.compile(r"__PH(\d+)__")


@dataclass(frozen=True)
class MaskedText:
    text: str
    tokens: tuple[str, ...]


def _interpolation_end(text: str, start: int) -> int:
    """Return the end of a ${...} expression, respecting nested strings/braces."""
    depth = 1
    i = start + 2
    quote: str | None = None
    while i < len(text):
        c = text[i]
        if quote:
            if c == "\\":
                i += 2
                continue
            if c == quote:
                quote = None
        elif c in "'\"`":
            quote = c
        elif c == "{":
            depth += 1
        elif c == "}":
            depth -= 1
            if depth == 0:
                return i + 1
        i += 1
    return -1


def mask_text(text: str, *, code: bool = False, markdown: bool = False) -> MaskedText:
    """Mask syntax/identifiers that Bergamot must copy verbatim.

    Only __PHn__ markers cross the NMT boundary. Raw JSON/XML/SSE/shell strings
    must be rejected by the collector before calling this function.
    """
    tokens: list[str] = []
    out: list[str] = []
    i = 0
    patterns: list[tuple[str, re.Pattern[str]]] = [
        ("md_link", re.compile(r"(?<=\]\()\s*[^)\s]+(?:\s+['\"][^'\"]*['\"])?(?=\))")),
        ("url", re.compile(r"(?:https?|wss?|ftp|content|file|clawbot|omnibot)://[^\s<>\])\"'，。；]+")),
        ("html", re.compile(r"<!--[\s\S]*?-->|</?[A-Za-z][^>\n]*>")),
        ("printf", re.compile(r"%(?:\d+\$)?[-+#0 ]*\d*(?:\.\d+)?(?:hh|h|ll|l|L)?[a-zA-Z%]")),
        ("dollar_ident", re.compile(r"\$[A-Za-z_][A-Za-z0-9_]*")),
        ("brace_arg", re.compile(r"\{(?:[A-Za-z_][A-Za-z0-9_]*|\d+)(?::[^{}]+)?\}")),
        ("escape", re.compile(r"\\(?:u\{[0-9A-Fa-f]+\}|u[0-9A-Fa-f]{4}|x[0-9A-Fa-f]{2}|.)")),
        ("path", re.compile(r"(?<![\w/])(?:~?/|\.{1,2}/)[A-Za-z0-9_${}@.+/*?=-]+|(?<![\w/])[A-Za-z0-9_.-]+/[A-Za-z0-9_${}@.+/*?=-]+(?:/[A-Za-z0-9_${}@.+/*?=-]+)*")),
        ("filename", re.compile(r"\b[A-Za-z0-9_-]+\.(?:dart|kt|kts|java|py|mjs|cjs|js|ts|tsx|json|xml|md|sh|apk|zip|aar|so|yaml|yml|toml|gradle|arb|html|css|svg|png|jpg)\b")),
        ("snake", re.compile(r"\b[a-zA-Z][a-zA-Z0-9]*_[a-zA-Z0-9_]+\b")),
        ("sha", re.compile(r"\b[0-9a-f]{7,64}\b")),
        ("cli", re.compile(r"(?<!\w)--?[A-Za-z][A-Za-z0-9-]*")),
        ("ref", re.compile(r"(?<!\w)#\d+\b")),
        ("brand", re.compile(r"\b(?:ClawBot(?:Flow|Link)?|OmniTransfer|OpenCode|Claude Code|Codex|Kimi|ACP|API|GUI|VLM|RunLog|Mobilerun|Android|Flutter|Kotlin|Dart|Alpine|Ubuntu)\b")),
    ]
    if markdown:
        patterns.insert(0, ("code_span", re.compile(r"`+[^`\n]*`+")))
    while i < len(text):
        if text.startswith("${", i):
            end = _interpolation_end(text, i)
            if end < 0:
                raise ValueError("unbalanced interpolation")
            end_i = end
            token = text[i:end_i]
        elif markdown and text[i] == "`":
            m = re.match(r"`+", text[i:])
            assert m
            ticks = m.group(0)
            end = text.find(ticks, i + len(ticks))
            if end < 0:
                out.append(text[i]); i += 1; continue
            inner = text[i + len(ticks):end]
            if HAN_RE.search(inner):
                placeholder_path = re.fullmatch(r"[A-Za-z0-9_./-]*<[\u3400-\u9fff]+>", inner)
                if not placeholder_path and re.search(r"[\\/;{}|$=]|\b(?:adb|pm|am|sh|bash|curl|git|python|node|cd|ls|echo|cat|grep)\b", inner):
                    # A command/path containing Chinese is a functional example,
                    # not a short UI label such as `<name>` or `Chat`.
                    token = text[i:end + len(ticks)]
                    end_i = end + len(ticks)
                else:
                    # Keep balanced delimiters and inner technical tokens as
                    # independent placeholders while translating the label.
                    open_index = len(tokens)
                    tokens.append(ticks)
                    out.append(f"__PH{open_index}__")
                    sub = mask_text(inner, code=code, markdown=False)
                    base = len(tokens)
                    tokens.extend(sub.tokens)
                    out.append(MARKER_RE.sub(lambda m: f"__PH{int(m.group(1)) + base}__", sub.text))
                    close_index = len(tokens)
                    tokens.append(ticks)
                    out.append(f"__PH{close_index}__")
                    i = end + len(ticks)
                    continue
            else:
                end_i = end + len(ticks)
                token = text[i:end_i]
        else:
            best = None
            for name, pattern in patterns:
                if name == "code_span":
                    continue
                m = pattern.match(text, i)
                if m and m.end() > i:
                    best = m
                    break
            if not best:
                out.append(text[i]); i += 1; continue
            end_i = best.end()
            token = best.group(0)
            if token.startswith(("http://", "https://", "wss://", "ws://")):
                # Trailing sentence punctuation belongs to the prose.
                while token and token[-1] in ".,;:!?":
                    token = token[:-1]; end_i -= 1
        index = len(tokens)
        tokens.append(token)
        out.append(f"__PH{index}__")
        i = end_i
    # Adjacent syntax tokens (for example an opening backtick immediately
    # followed by a path) must cross NMT as one opaque token, never as
    # __PH0____PH1__, which a seq2seq model can merge or reorder.
    combined_text = "".join(out)
    compact_tokens: list[str] = []
    compact_out: list[str] = []
    cursor = 0
    previous_end = -1
    for match in MARKER_RE.finditer(combined_text):
        separator = combined_text[cursor:match.start()]
        token = tokens[int(match.group(1))]
        if match.start() == previous_end and compact_tokens:
            assert separator == ""
            compact_tokens[-1] += token
            # compact_out[-1] is already this composite token's marker.
        else:
            compact_out.append(separator)
            compact_tokens.append(token)
            compact_out.append(f"__PH{len(compact_tokens) - 1}__")
        cursor = match.end()
        previous_end = match.end()
    compact_out.append(combined_text[cursor:])
    return MaskedText("".join(compact_out), tuple(compact_tokens))


def validate_translation(masked: MaskedText, target: str) -> str:
    target = target.strip()
    found = MARKER_RE.findall(target)
    expected = [str(i) for i in range(len(masked.tokens))]
    if sorted(found, key=int) != expected:
        raise ValueError(f"placeholder mismatch: expected {expected}, got {found}: {target!r}")
    if HAN_RE.search(target):
        raise ValueError(f"residual Han in translation: {target!r}")
    return target


PUNCTUATION = str.maketrans({
    "，": ",", "。": ".", "：": ":", "；": ";", "！": "!", "？": "?",
    "（": "(", "）": ")", "【": "[", "】": "]", "、": ",",
    "“": '"', "”": '"', "‘": "'", "’": "'", "…": "…",
    "／": "/", "～": "~", "％": "%", "＃": "#", "＠": "@", "＋": "+", "＝": "=", "｜": "|", "　": " ",
})


def normalize_english(target: str) -> str:
    target = target.translate(PUNCTUATION)
    target = re.sub(r"[ \t]+", " ", target)
    target = re.sub(r"\s+([,.;:!?])", r"\1", target)
    target = re.sub(r"\(\s+", "(", target)
    target = re.sub(r"\s+\)", ")", target)
    # NMT frequently inserts a word boundary between a Markdown link label
    # and its masked destination, which changes the link into plain text.
    target = re.sub(r"\]\s+\((?=\s*__PH\d+__\s*\))", "](", target)
    return target.strip()


def escape_code(text: str, *, quote: str, raw: bool, language: str) -> str:
    if raw:
        if quote in text or "\n" in text or "\r" in text:
            raise ValueError("translation cannot be represented in this raw literal")
        return text
    text = text.replace("\\", "\\\\")
    if quote == "'":
        text = text.replace("'", "\\'")
    elif quote == '"':
        text = text.replace('"', '\\"')
    else:
        raise ValueError(f"unsupported quote {quote!r}")
    if language in {"dart", "kotlin"}:
        text = text.replace("$", "\\$")
    text = text.replace("\r", "\\r").replace("\n", "\\n")
    return text


def render_target(masked: MaskedText, target: str, *, escape: str = "none", quote: str = "", raw: bool = False, language: str = "") -> str:
    target = normalize_english(validate_translation(masked, target))
    if escape == "code":
        target = escape_code(target, quote=quote, raw=raw, language=language)
    elif escape == "json":
        target = target.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")
    elif escape == "xml_text":
        target = target.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    elif escape == "xml_attr":
        target = target.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace('"', "&quot;").replace("'", "&apos;")
    elif escape != "none":
        raise ValueError(f"unknown escape {escape}")
    # Restore original syntax only after escaping generated English.
    pieces = MARKER_RE.split(target)
    out: list[str] = []
    for i, piece in enumerate(pieces):
        if i % 2 == 0:
            out.append(piece)
        else:
            out.append(masked.tokens[int(piece)])
    return "".join(out)
