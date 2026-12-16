#!/usr/bin/env python3
"""Install and verify the pinned offline Chinese->English Bergamot model."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import subprocess

MODEL_PACKAGE = "@langle/mt-zh-en@2026.1207.0"
ENGINE_PACKAGE = "@browsermt/bergamot-translator@0.4.9"


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--dir", type=Path, default=Path("/tmp/clawbot-nmt"))
    args = parser.parse_args()
    root = args.dir.resolve()
    root.mkdir(parents=True, exist_ok=True)
    package_json = root / "package.json"
    if not package_json.exists():
        package_json.write_text(json.dumps({"name": "clawbot-offline-nmt", "private": True, "type": "commonjs"}) + "\n")
    subprocess.run(
        ["npm", "install", "--no-audit", "--no-fund", "--save-exact", MODEL_PACKAGE, ENGINE_PACKAGE],
        cwd=root, check=True,
    )
    # Bergamot's worker uses CommonJS globals while translator.js is ESM.
    worker_package = root / "node_modules/@browsermt/bergamot-translator/worker/package.json"
    worker_package.write_text('{"type":"commonjs"}\n')

    package = root / "node_modules/@langle/mt-zh-en"
    manifest = json.loads((package / "manifest.json").read_text())
    output = root / "model"
    output.mkdir(exist_ok=True)
    filenames = {
        "model": "model.zhen.intgemm.alphas.bin",
        "lex": "lex.50.50.zhen.s2t.bin",
        "vocab": "vocab.zhen.spm",
    }
    for key, filename in filenames.items():
        spec = manifest["files"][key]
        chunks: list[bytes] = []
        for part in spec["parts"]:
            blob = (package / part["path"]).read_bytes()
            if len(blob) != part["size"] or hashlib.sha256(blob).hexdigest() != part["sha256"]:
                raise ValueError(f"corrupt model part: {part['path']}")
            chunks.append(blob)
        data = b"".join(chunks)
        digest = hashlib.sha256(data).hexdigest()
        if len(data) != spec["size"] or digest != spec["sha256"]:
            raise ValueError(f"corrupt assembled model file: {key}")
        (output / filename).write_bytes(data)
        print(f"NMT_MODEL file={key} bytes={len(data)} sha256={digest}")
    print(f"NMT_READY dir={root} provenance={MODEL_PACKAGE}+{ENGINE_PACKAGE}")


if __name__ == "__main__":
    main()
