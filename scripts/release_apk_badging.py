#!/usr/bin/env python3
"""Extract exact fields from the first line of ``aapt2 dump badging``.

aapt2 emits a single ``package:`` header such as::

    package: name='com.clawbot.ai' versionCode='22' versionName='0.7.0.6' \
platformBuildVersionName='17' platformBuildVersionCode='37' \
compileSdkVersion='37' compileSdkVersionCodename='17'

Greedy shell extraction of ``name='...'`` matches the *last* occurrence on the
line and returns ``compileSdkVersionCodename`` (``17``) instead of the
applicationId; ``platformBuildVersionName``/``Code`` similarly shadow the app
version. Parse complete ``key='value'`` tokens instead so suffix keys can never
shadow the package identity fields.
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

_FIELD = re.compile(r"(?:^|[ \t])([A-Za-z0-9_]+)='([^']*)'")
KEYS = ("name", "versionCode", "versionName")


def parse_package_line(text: str) -> dict[str, str]:
    """Return the exact ``key='value'`` fields of the badging ``package:`` line."""
    lines = text.splitlines()
    line = lines[0] if lines else ""
    if not line.startswith("package: "):
        raise ValueError("Unexpected aapt2 badging header; expected a 'package:' line.")
    fields: dict[str, str] = {}
    for key, value in _FIELD.findall(line):
        # aapt2 emits each package field once; keep the first exact key.
        fields.setdefault(key, value)
    return fields


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("badging", type=Path, help="File containing `aapt2 dump badging` output.")
    parser.add_argument("key", choices=KEYS)
    args = parser.parse_args(argv)
    try:
        fields = parse_package_line(args.badging.read_text(encoding="utf-8", errors="replace"))
    except OSError as exc:
        print(f"Unable to read badging output: {exc}", file=sys.stderr)
        return 1
    except ValueError as exc:
        print(str(exc), file=sys.stderr)
        return 1
    value = fields.get(args.key, "")
    if not value:
        print(f"Missing {args.key!r} in aapt2 badging package line.", file=sys.stderr)
        return 1
    print(value)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
