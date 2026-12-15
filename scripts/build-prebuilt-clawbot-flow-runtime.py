#!/usr/bin/env python3
"""Build and verify the provenance-preserving ClawBotFlow runtime component.

Pinned mode reads blobs directly from the commits declared in runtime.properties.
The original upstream hashes remain provenance metadata; adapted files receive a
separate per-file manifest and canonical package-tree SHA-256. Device-recognition
strings (Chinese overlay labels, search terms, and UI snapshots) are never
translated. Only explicitly reviewed catalog metadata receives English overrides.
"""
from __future__ import annotations

import argparse
import base64
import csv
from dataclasses import dataclass
import hashlib
from io import BytesIO, StringIO
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
from typing import Iterable
from urllib.parse import urljoin, urlparse
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ADAPTATION_VERSION = "clawbot-flow-namespace-en-v1"
PROVENANCE_SCHEMA = "clawbot_flow.runtime-provenance.v1"
PROVENANCE_PATH = "scripts/runtime/clawbot-flow.provenance.json"
FLOW_ARCHIVE_PREFIX = "scripts/runtime/python/clawbot_flow/"
PYTHON_ARCHIVE_PREFIX = "scripts/runtime/python/"
OT_ARCHIVE_PREFIX = "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/"
VENDOR_ARCHIVE_PREFIX = "vendor/site-packages/"
ZIP_TIMESTAMP = (1980, 1, 1, 0, 0, 0)
TREE_DIGEST_ALGORITHM = "sha256(path-utf8 + NUL + lowercase-file-sha256-ascii + LF), paths sorted by UTF-8"
HAN_RE = re.compile(r"[\u3400-\u9fff\uf900-\ufaff]+")
HEX_64_RE = re.compile(r"^[a-f0-9]{64}$")
URL_RE = re.compile(r'''(?x)(?:https?|wss?|git)://[^\s<>"'`)\]}]+|git@[A-Za-z0-9.-]+:[^\s<>"'`)\]}]+''')
SENTINEL_RE = re.compile(r"\x00(\d+)\x00")
EXTERNAL_TERMS = ("OmniTransfer", "omnitransfer", "OMNITRANSFER")
FLOW_REPLACEMENTS = (
    ("OmniFlow", "ClawBotFlow"),
    ("omniFlow", "clawbotFlow"),
    ("OMNIFLOW", "CLAWBOT_FLOW"),
    ("omniflow-", "clawbot-flow-"),
    ("omniflow", "clawbot_flow"),
)
TEXT_SUFFIXES = {".py", ".json", ".md", ".txt"}

# Exact metadata-only translations. Action arguments and UI snapshots are excluded.
CATALOG_PROSE_REPLACEMENTS: dict[str, tuple[tuple[str, str], ...]] = {
    "2026.08.06.1": (
        ("order me a beverage / 帮我点一杯饮品", "Order a beverage"),
        (
            "Exact beverage to search, for example 拿铁、美式 or matcha latte.",
            "Exact beverage name to search for, such as latte, Americano, or matcha latte.",
        ),
    ),
    "2026.08.06.2": (
        ("order me a beverage / 帮我点一杯饮品", "Order a beverage"),
        (
            "Exact beverage to search, for example 拿铁、美式 or matcha latte.",
            "Exact beverage name to search for, such as latte, Americano, or matcha latte.",
        ),
        ("手动录制：美式到提交订单页", "Manually recorded: Americano to order review"),
        (
            "真机手动录制的美式咖啡流程；只导航到提交订单页，不提交、不支付。",
            "Real-device manually recorded Americano flow; navigates only to the order review page without submitting or paying.",
        ),
    ),
}
CATALOG_INPUT_TEXT = {
    "2026.08.06.1": {"order_beverage_meituan": ["拿铁", "拿铁"]},
    "2026.08.06.2": {
        "order_beverage_meituan": ["拿铁", "拿铁"],
        "manual_americano_checkout_20260806": ["美式", "美式", "1"],
    },
}


@dataclass
class BuildResult:
    files: dict[str, bytes]
    targets: dict[Path, bytes]
    properties: dict[str, str]
    provenance: dict[str, object]
    archive_bytes: bytes

    @property
    def archive_sha256(self) -> str:
        return sha256(self.archive_bytes)


def sha256(payload: bytes) -> str:
    return hashlib.sha256(payload).hexdigest()


def read_properties(contents: str | bytes) -> dict[str, str]:
    if isinstance(contents, bytes):
        contents = contents.decode("utf-8")
    values: dict[str, str] = {}
    for raw_line in contents.splitlines():
        line = raw_line.strip()
        if line and not line.startswith(("#", "!")) and "=" in line:
            key, value = line.split("=", 1)
            values[key.strip()] = value.strip()
    return values


def canonical_tree_sha256(files: dict[str, bytes]) -> str:
    """Hash relative paths and file digests in a specified, portable format."""
    digest = hashlib.sha256()
    for relative in sorted(files, key=lambda value: value.encode("utf-8")):
        digest.update(relative.encode("utf-8"))
        digest.update(b"\0")
        digest.update(sha256(files[relative]).encode("ascii"))
        digest.update(b"\n")
    return digest.hexdigest()


def adapt_text(text: str) -> str:
    """Apply only the ClawBotFlow namespace map, preserving URLs and OmniTransfer."""
    protected: list[str] = []

    def protect(value: str) -> str:
        protected.append(value)
        return f"\x00{len(protected) - 1}\x00"

    text = URL_RE.sub(lambda match: protect(match.group(0)), text)
    for term in EXTERNAL_TERMS:
        text = re.sub(re.escape(term), lambda match: protect(match.group(0)), text)
    for old, new in FLOW_REPLACEMENTS:
        text = text.replace(old, new)
    # Preserve the upstream author's Projects/<workspace>/OmniTransfer fallback
    # semantics while moving the workspace to the ClawBot name.
    text = re.sub(r"(?<![A-Za-z0-9])Omni(?![A-Za-z0-9])", "ClawBot", text)
    while SENTINEL_RE.search(text):
        text = SENTINEL_RE.sub(lambda match: protected[int(match.group(1))], text)
    return text


def adapt_name(name: str) -> str:
    protected: list[str] = []
    for term in EXTERNAL_TERMS:
        name = re.sub(
            re.escape(term),
            lambda match: (protected.append(match.group(0)) or f"\x00{len(protected) - 1}\x00"),
            name,
        )
    for old, new in FLOW_REPLACEMENTS:
        name = name.replace(old, new)
    for index, value in enumerate(protected):
        name = name.replace(f"\x00{index}\x00", value)
    return name


def build_archive_bytes(files: dict[str, bytes]) -> bytes:
    """Create a deterministic ZIP with fixed metadata and sorted file entries."""
    output = BytesIO()
    with ZipFile(output, "w", compression=ZIP_DEFLATED, compresslevel=9) as archive:
        for name in sorted(files, key=lambda value: value.encode("utf-8")):
            if name.startswith("/") or ".." in name.split("/") or name.endswith("/"):
                raise ValueError(f"unsafe archive path: {name}")
            info = ZipInfo(name, date_time=ZIP_TIMESTAMP)
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            info.compress_type = ZIP_DEFLATED
            archive.writestr(info, files[name], compress_type=ZIP_DEFLATED, compresslevel=9)
    return output.getvalue()


def verify_vendor_record(files: dict[str, bytes], version: str) -> str:
    """Verify the bundled pure-Python wheel extraction against its own RECORD."""
    record_name = f"{VENDOR_ARCHIVE_PREFIX}json_repair-{version}.dist-info/RECORD"
    if record_name not in files:
        raise ValueError(f"missing vendor RECORD: {record_name}")
    rows = csv.reader(StringIO(files[record_name].decode("utf-8")))
    recorded: set[str] = set()
    for row in rows:
        if not row:
            continue
        if len(row) != 3:
            raise ValueError(f"invalid vendor RECORD row: {row!r}")
        relative, encoded_digest, expected_size = row
        archive_name = VENDOR_ARCHIVE_PREFIX + relative
        recorded.add(archive_name)
        if not encoded_digest and not expected_size:
            continue  # RECORD itself
        payload = files.get(archive_name)
        if payload is None:
            raise ValueError(f"vendor RECORD entry missing: {archive_name}")
        algorithm, separator, expected_digest = encoded_digest.partition("=")
        if algorithm != "sha256" or not separator:
            raise ValueError(f"unsupported vendor digest: {encoded_digest}")
        actual_digest = base64.urlsafe_b64encode(hashlib.sha256(payload).digest()).decode("ascii").rstrip("=")
        if actual_digest != expected_digest or str(len(payload)) != expected_size:
            raise ValueError(f"vendor RECORD mismatch: {archive_name}")
    actual_vendor = {name for name in files if name.startswith(VENDOR_ARCHIVE_PREFIX)}
    if actual_vendor != recorded:
        raise ValueError(f"unrecorded or missing vendor files: {sorted(actual_vendor ^ recorded)}")
    return canonical_tree_sha256({name: files[name] for name in sorted(actual_vendor)})


def _git(repository: Path, *arguments: str) -> str:
    try:
        return subprocess.check_output(
            ("git", "-C", str(repository), *arguments),
            stderr=subprocess.PIPE,
            text=True,
        ).strip()
    except (OSError, subprocess.CalledProcessError) as error:
        detail = getattr(error, "stderr", "") or str(error)
        raise ValueError(f"git failed for {repository}: {' '.join(arguments)}\n{detail.strip()}") from error


def _git_blob(repository: Path, revision: str, relative: str) -> bytes:
    try:
        return subprocess.check_output(
            ("git", "-C", str(repository), "show", f"{revision}:{relative}"),
            stderr=subprocess.PIPE,
        )
    except subprocess.CalledProcessError as error:
        raise ValueError(
            f"missing pinned source {relative} at {revision} in {repository}: "
            f"{error.stderr.decode('utf-8', errors='replace').strip()}"
        ) from error


def _validate_commit(commit: str, label: str, allow_dirty: bool) -> None:
    valid = re.fullmatch(r"[a-f0-9]{40}", commit) or (
        allow_dirty and re.fullmatch(r"[a-f0-9]{40}-dirty", commit)
    )
    if not valid:
        raise ValueError(f"invalid {label} commit: {commit}")


def _load_flow_sources(
    repository: Path,
    pinned_commit: str,
    allow_dirty: bool,
) -> tuple[str, dict[str, bytes], str, str]:
    """Return commit, source blobs, source package name, and source mode."""
    if not repository.is_dir():
        raise ValueError(f"ClawBotFlow source checkout not found: {repository}")
    if not allow_dirty:
        _validate_commit(pinned_commit, "ClawBotFlow", False)
        relatives = _git(
            repository,
            "ls-tree",
            "-r",
            "--name-only",
            pinned_commit,
            "--",
            "omniflow",
            "config/paper_androidworld.json",
        ).splitlines()
        if not relatives or "config/paper_androidworld.json" not in relatives:
            raise ValueError("pinned ClawBotFlow tree lacks omniflow/ or paper_androidworld.json")
        return (
            pinned_commit,
            {relative: _git_blob(repository, pinned_commit, relative) for relative in relatives},
            "omniflow",
            "pinned-git-blobs",
        )

    head = _git(repository, "rev-parse", "HEAD").lower()
    _validate_commit(head, "ClawBotFlow worktree", False)
    package = "clawbot_flow" if (repository / "clawbot_flow").is_dir() else "omniflow"
    if not (repository / package).is_dir():
        raise ValueError(f"neither clawbot_flow/ nor omniflow/ exists in {repository}")
    selected = [path for path in (repository / package).rglob("*") if path.is_file()]
    selected = [
        path
        for path in selected
        if "__pycache__" not in path.parts and path.suffix not in {".pyc", ".pyo"}
    ]
    config = repository / "config/paper_androidworld.json"
    if not config.is_file():
        raise ValueError(f"missing {config}")
    selected.append(config)
    status = _git(repository, "status", "--porcelain", "--", package, "config/paper_androidworld.json")
    commit = head + ("-dirty" if status else "")
    return (
        commit,
        {path.relative_to(repository).as_posix(): path.read_bytes() for path in selected},
        package,
        "explicit-local-worktree",
    )


def _load_omnitransfer_sources(
    repository: Path,
    pinned_commit: str,
    archive_names: Iterable[str],
    allow_dirty: bool,
) -> tuple[str, dict[str, bytes], str]:
    if not repository.is_dir():
        raise ValueError(f"OmniTransfer source checkout not found: {repository}")
    expected_relatives = sorted(
        "src/omnitransfer/" + name.removeprefix(OT_ARCHIVE_PREFIX)
        for name in archive_names
    )
    if not expected_relatives:
        raise ValueError("baseline archive contains no OmniTransfer sources")
    if not allow_dirty:
        _validate_commit(pinned_commit, "OmniTransfer", False)
        return (
            pinned_commit,
            {relative: _git_blob(repository, pinned_commit, relative) for relative in expected_relatives},
            "pinned-git-blobs",
        )
    head = _git(repository, "rev-parse", "HEAD").lower()
    _validate_commit(head, "OmniTransfer worktree", False)
    missing = [relative for relative in expected_relatives if not (repository / relative).is_file()]
    if missing:
        raise ValueError(f"local OmniTransfer worktree is missing: {missing}")
    status = _git(repository, "status", "--porcelain", "--", *expected_relatives)
    commit = head + ("-dirty" if status else "")
    return (
        commit,
        {relative: (repository / relative).read_bytes() for relative in expected_relatives},
        "explicit-local-worktree",
    )


def _json_string(value: str) -> str:
    return json.dumps(value, ensure_ascii=False)


def _localize_catalog_metadata(release: str, text: str) -> tuple[str, list[dict[str, str]]]:
    replacements: list[dict[str, str]] = []
    for source, translated in CATALOG_PROSE_REPLACEMENTS.get(release, ()):
        needle = _json_string(source)
        if text.count(needle) != 1:
            raise ValueError(f"catalog {release} metadata source is missing or ambiguous: {source!r}")
        text = text.replace(needle, _json_string(translated), 1)
        replacements.append({"source": source, "english": translated})
    payload = json.loads(text)
    functions = payload.get("functions")
    if not isinstance(functions, dict):
        raise ValueError(f"catalog {release} has no functions object")
    expected_input = CATALOG_INPUT_TEXT.get(release, {})
    if set(functions) != set(expected_input):
        raise ValueError(f"catalog {release} function set changed; review localization boundaries")
    for function_id, function in functions.items():
        actual_input = [
            step["action"]["args"]["text"]
            for step in function["steps"]
            if step.get("action", {}).get("tool") == "input_text"
        ]
        if actual_input != expected_input[function_id]:
            raise ValueError(f"catalog {release}/{function_id} persisted input text changed")
        for key in ("name", "description"):
            if HAN_RE.search(str(function.get(key, ""))):
                raise ValueError(f"unlocalized catalog metadata: {release}/{function_id}/{key}")
        for prop in (function.get("input_schema", {}).get("properties", {}) or {}).values():
            if HAN_RE.search(str(prop.get("description", ""))):
                raise ValueError(f"unlocalized parameter description in {release}/{function_id}")
    # Every remaining Han span must be an exact persisted search argument.
    remaining_han = HAN_RE.findall(text)
    expected_han = [
        value
        for values in expected_input.values()
        for value in values
        if HAN_RE.fullmatch(value)
    ]
    if sorted(remaining_han) != sorted(expected_han):
        raise ValueError(f"unexpected Han text outside catalog search arguments in {release}: {remaining_han}")
    return text, replacements


def _validate_schema_overlays(schema_files: dict[str, bytes]) -> None:
    identifiers: dict[str, str] = {}
    documents: dict[str, dict[str, object]] = {}
    for name, payload in schema_files.items():
        if not name.endswith(".json"):
            continue
        document = json.loads(payload)
        documents[name] = document
        schema_id = document.get("$id")
        if schema_id:
            expected = f"https://clawbot.local/schemas/oob/{name}"
            if schema_id != expected:
                raise ValueError(f"schema $id does not match canonical filename: {name}: {schema_id}")
            identifiers[schema_id] = name

    def check_refs(value: object, base: str) -> None:
        if isinstance(value, dict):
            reference = value.get("$ref")
            if isinstance(reference, str) and not reference.startswith("#"):
                resolved = urljoin(base, reference)
                if resolved not in identifiers:
                    raise ValueError(f"unresolved schema $ref {reference} from {base}")
            for nested in value.values():
                check_refs(nested, base)
        elif isinstance(value, list):
            for nested in value:
                check_refs(nested, base)

    for name, document in documents.items():
        base = str(document.get("$id") or f"https://clawbot.local/schemas/oob/{name}")
        check_refs(document, base)
    checker = documents.get("clawbot_flow_checker_rule.v2.json")
    if not checker or checker.get("required") != ["source_state_id", "action"]:
        raise ValueError("checker overlay must match the pinned v2 runtime contract")
    if "clawbot_flow_checker_rule.v1.json" in documents:
        raise ValueError("obsolete checker v1 overlay must not be packaged")


def _ordered_properties(base: dict[str, str], updated: dict[str, str]) -> bytes:
    values = dict(base)
    for key in list(values):
        if key.startswith("schema.") and key.endswith(".sha256"):
            del values[key]
        if key.startswith("clawbot_flow.provenance.") or key == "clawbot_flow.adapted.sha256":
            del values[key]
    values.update(updated)
    prefix = [
        "runtime.version",
        "runtime.protocol",
        "runtime.capabilities",
        "runtime.python",
        "runtime.platform",
        "bridge.contract.sha256",
        "clawbot_flow.repository",
        "clawbot_flow.commit",
        "clawbot_flow.source.sha256",
        "clawbot_flow.adapted.sha256",
        "clawbot_flow.provenance.path",
        "clawbot_flow.provenance.sha256",
        "omnitransfer.repository",
        "omnitransfer.commit",
        "omnitransfer.source.sha256",
        "omnitransfer.checkpoint",
        "omnitransfer.checkpoint.sha256",
        "numpy.version",
        "json_repair.version",
    ]
    suffix = ["clawbot_flow.catalog.manifest.sha256", "clawbot_flow.catalog.release"]
    schema_keys = sorted(key for key in values if key.startswith("schema."))
    ordered = [*prefix, *schema_keys, *suffix]
    extras = sorted(key for key in values if key not in ordered)
    lines = [f"{key}={values[key]}" for key in [*ordered, *extras] if key in values]
    return ("\n".join(lines) + "\n").encode("utf-8")


def build_bundle(
    repository_root: Path,
    clawbot_flow_root: Path,
    omnitransfer_root: Path,
    *,
    allow_dirty: bool = False,
    component_archive_url: str | None = None,
) -> BuildResult:
    repository_root = repository_root.resolve()
    component_root = repository_root / "plugins/clawbot-flow"
    skill_root = component_root / "runtime-skill/clawbot-flow-gui-runtime"
    properties_path = skill_root / "scripts/runtime/runtime.properties"
    provenance_path = skill_root / PROVENANCE_PATH
    catalog_path = repository_root / "plugins/catalog.v1.json"
    component = json.loads((component_root / "component.json").read_text(encoding="utf-8"))
    version = str(component["version"])
    archive_path = repository_root / f"artifacts/clawbot-flow-gui-runtime-{version}.zip"
    if not archive_path.is_file():
        raise ValueError(f"baseline archive is required for pinned vendor bytes: {archive_path}")

    base_properties = read_properties(properties_path.read_bytes())
    with ZipFile(archive_path) as baseline:
        vendor_files = {
            name: baseline.read(name)
            for name in baseline.namelist()
            if name.startswith(VENDOR_ARCHIVE_PREFIX) and not name.endswith("/")
        }
        ot_archive_names = [
            name
            for name in baseline.namelist()
            if name.startswith(OT_ARCHIVE_PREFIX) and not name.endswith("/")
        ]
    if not vendor_files:
        raise ValueError("baseline archive contains no vendor files")

    pinned_flow_commit = base_properties["clawbot_flow.commit"].removesuffix("-dirty")
    flow_commit, flow_sources, source_package, flow_mode = _load_flow_sources(
        clawbot_flow_root, pinned_flow_commit, allow_dirty
    )
    ot_commit, ot_sources, ot_mode = _load_omnitransfer_sources(
        omnitransfer_root,
        base_properties["omnitransfer.commit"].removesuffix("-dirty"),
        ot_archive_names,
        allow_dirty,
    )

    files: dict[str, bytes] = {}
    flow_records: list[dict[str, object]] = []
    catalog_localizations: dict[str, object] = {}
    manifest_indexes: list[tuple[int, str, dict[str, object]]] = []
    for source_relative in sorted(flow_sources):
        source_payload = flow_sources[source_relative]
        if source_relative == "config/paper_androidworld.json":
            packaged_name = PYTHON_ARCHIVE_PREFIX + source_relative
        elif source_relative.startswith(source_package + "/"):
            suffix = source_relative.removeprefix(source_package + "/")
            packaged_name = FLOW_ARCHIVE_PREFIX + adapt_name(suffix)
        else:
            raise ValueError(f"unexpected ClawBotFlow source path: {source_relative}")
        suffix = Path(source_relative).suffix
        transform = "byte-pinned"
        packaged_payload = source_payload
        if suffix in TEXT_SUFFIXES:
            text = source_payload.decode("utf-8")
            if source_relative.endswith(".b64"):
                raise ValueError("base64 state payloads must use the byte-pinned path")
            adapted = adapt_text(text)
            if adapted != text:
                transform = ADAPTATION_VERSION
            packaged_payload = adapted.encode("utf-8")
        if source_relative.endswith("/function_store.json"):
            release = source_relative.split("/")[-2]
            localized, replacements = _localize_catalog_metadata(
                release, packaged_payload.decode("utf-8")
            )
            packaged_payload = localized.encode("utf-8")
            transform = f"{ADAPTATION_VERSION}+catalog-metadata-en-v1"
            catalog_localizations[release] = replacements
        elif source_relative.endswith("/manifest.json") and "/catalog/releases/" in source_relative:
            release = source_relative.split("/")[-2]
            manifest_indexes.append((len(flow_records), release, json.loads(packaged_payload)))
        elif source_relative.endswith(".b64"):
            if packaged_payload != source_payload:
                raise ValueError(f"recognition state payload changed: {source_relative}")
        # Namespace adaptation is ASCII-only: every Han recognition span is preserved.
        if not source_relative.endswith("/function_store.json"):
            if HAN_RE.findall(source_payload.decode("utf-8")) != HAN_RE.findall(
                packaged_payload.decode("utf-8")
            ):
                raise ValueError(f"recognition vocabulary changed: {source_relative}")
        files[packaged_name] = packaged_payload
        flow_records.append(
            {
                "source": source_relative,
                "packaged": packaged_name,
                "source_sha256": sha256(source_payload),
                "packaged_sha256": sha256(packaged_payload),
                "transform": transform,
            }
        )

    # Catalog manifests authenticate the adapted Function stores and unchanged states.
    for record_index, release, manifest in manifest_indexes:
        file_hashes = manifest.get("files")
        if not isinstance(file_hashes, dict):
            raise ValueError(f"catalog manifest lacks file hashes: {release}")
        for child_name in sorted(file_hashes):
            child_archive = f"{FLOW_ARCHIVE_PREFIX}catalog/releases/{release}/{child_name}"
            if child_archive not in files:
                raise ValueError(f"catalog manifest child missing: {child_archive}")
            file_hashes[child_name] = sha256(files[child_archive])
        record = flow_records[record_index]
        packaged_name = str(record["packaged"])
        encoded = (json.dumps(manifest, ensure_ascii=False, indent=2) + "\n").encode("utf-8")
        files[packaged_name] = encoded
        record["packaged_sha256"] = sha256(encoded)
        record["transform"] = f"{ADAPTATION_VERSION}+catalog-digest-v1"

    default_catalog = json.loads(files[FLOW_ARCHIVE_PREFIX + "catalog/default.json"])
    active_release = str(default_catalog["release_id"])
    if active_release != base_properties["clawbot_flow.catalog.release"]:
        raise ValueError("runtime.properties and catalog/default.json select different releases")
    active_manifest_name = f"{FLOW_ARCHIVE_PREFIX}catalog/releases/{active_release}/manifest.json"
    if active_manifest_name not in files:
        raise ValueError(f"active catalog manifest missing: {active_manifest_name}")

    # Recognition vocabulary in execution.py and all action arguments is explicitly pinned.
    execution_record = next(
        record for record in flow_records if record["source"] == f"{source_package}/runtime/execution.py"
    )
    if HAN_RE.findall(flow_sources[str(execution_record["source"])].decode("utf-8")) != HAN_RE.findall(
        files[str(execution_record["packaged"])].decode("utf-8")
    ):
        raise ValueError("overlay recognition vocabulary changed in execution.py")

    ot_records: list[dict[str, str]] = []
    for source_relative in sorted(ot_sources):
        payload = ot_sources[source_relative]
        packaged_name = OT_ARCHIVE_PREFIX + source_relative.removeprefix("src/omnitransfer/")
        files[packaged_name] = payload
        ot_records.append(
            {
                "source": source_relative,
                "packaged": packaged_name,
                "source_sha256": sha256(payload),
                "packaged_sha256": sha256(payload),
                "transform": "byte-pinned",
            }
        )

    schema_files = {
        path.name: path.read_bytes()
        for path in sorted((component_root / "schemas/oob").iterdir())
        if path.is_file()
    }
    _validate_schema_overlays(schema_files)
    schema_records: list[dict[str, str]] = []
    for name, payload in schema_files.items():
        packaged_name = f"scripts/runtime/python/schemas/oob/{name}"
        files[packaged_name] = payload
        schema_records.append(
            {
                "source": f"plugins/clawbot-flow/schemas/oob/{name}",
                "packaged": packaged_name,
                "sha256": sha256(payload),
                "owner": "clawbot-repository-overlay",
            }
        )

    root_overlays = {
        "INSTALL_DIR.json": component_root / "INSTALL_DIR.json",
        "README.md": component_root / "README.md",
        "SKILL.md": skill_root / "SKILL.md",
        "component.json": component_root / "component.json",
    }
    overlay_records: list[dict[str, str]] = []
    for packaged_name, source_path in root_overlays.items():
        payload = source_path.read_bytes()
        files[packaged_name] = payload
        overlay_records.append(
            {
                "source": source_path.relative_to(repository_root).as_posix(),
                "packaged": packaged_name,
                "sha256": sha256(payload),
                "owner": "clawbot-repository-overlay",
            }
        )
    files.update(vendor_files)
    vendor_tree_hash = verify_vendor_record(files, base_properties["json_repair.version"])

    flow_package_files = {
        name.removeprefix(FLOW_ARCHIVE_PREFIX): payload
        for name, payload in files.items()
        if name.startswith(FLOW_ARCHIVE_PREFIX)
    }
    adapted_tree_hash = canonical_tree_sha256(flow_package_files)
    source_package_files = {
        relative.removeprefix(source_package + "/"): payload
        for relative, payload in flow_sources.items()
        if relative.startswith(source_package + "/")
    }
    actual_source_tree_hash = canonical_tree_sha256(source_package_files)
    if allow_dirty:
        flow_source_hash = actual_source_tree_hash
        ot_source_hash = canonical_tree_sha256(ot_sources)
        runtime_version = f"local.{flow_commit}.{adapted_tree_hash[:12]}"
    else:
        # This is the upstream release's declared digest. Exact pinned blobs and
        # per-file source hashes above provide the independently reproducible check.
        flow_source_hash = base_properties["clawbot_flow.source.sha256"].lower()
        ot_source_hash = base_properties["omnitransfer.source.sha256"].lower()
        runtime_version = base_properties["runtime.version"]
    for label, value in (
        ("clawbot_flow.source.sha256", flow_source_hash),
        ("clawbot_flow.adapted.sha256", adapted_tree_hash),
        ("omnitransfer.source.sha256", ot_source_hash),
    ):
        if not HEX_64_RE.fullmatch(value):
            raise ValueError(f"invalid {label}: {value}")
    checkpoint_property = base_properties["omnitransfer.checkpoint"]
    checkpoint_archive = OT_ARCHIVE_PREFIX + checkpoint_property
    if checkpoint_archive not in files:
        raise ValueError(f"configured OmniTransfer checkpoint missing: {checkpoint_archive}")

    provenance: dict[str, object] = {
        "schema_version": PROVENANCE_SCHEMA,
        "adaptation_version": ADAPTATION_VERSION,
        "tree_digest_algorithm": TREE_DIGEST_ALGORITHM,
        "archive": {
            "format": "zip-deflate-level-9",
            "timestamp_utc": "1980-01-01T00:00:00Z",
            "entry_order": "utf-8-path-sort",
            "unix_mode": "100644",
        },
        "clawbot_flow": {
            "repository": base_properties["clawbot_flow.repository"],
            "commit": flow_commit,
            "source_mode": flow_mode,
            "upstream_declared_sha256": flow_source_hash,
            "source_package_tree_sha256": actual_source_tree_hash,
            "source_tree_algorithm": TREE_DIGEST_ALGORITHM,
            "adapted_package_tree_sha256": adapted_tree_hash,
            "recognition_policy": "Preserve Han overlay vocabulary, action search arguments, and UI snapshots; localize only exact reviewed catalog metadata fields.",
            "catalog_metadata_localization": catalog_localizations,
            "files": flow_records,
        },
        "omnitransfer": {
            "repository": base_properties["omnitransfer.repository"],
            "commit": ot_commit,
            "source_mode": ot_mode,
            "upstream_declared_sha256": ot_source_hash,
            "checkpoint": checkpoint_property,
            "checkpoint_sha256": sha256(files[checkpoint_archive]),
            "files": ot_records,
        },
        "vendor": {
            "distribution": "json_repair",
            "version": base_properties["json_repair.version"],
            "verification": "wheel-RECORD-sha256-and-size",
            "tree_sha256": vendor_tree_hash,
            "files": [
                {"packaged": name, "sha256": sha256(payload)}
                for name, payload in sorted(vendor_files.items())
            ],
        },
        "schema_overlays": schema_records,
        "component_overlays": overlay_records,
    }
    provenance_bytes = (json.dumps(provenance, ensure_ascii=False, indent=2) + "\n").encode("utf-8")
    files[PROVENANCE_PATH] = provenance_bytes

    schema_updates = {
        f"schema.{name}.sha256": sha256(payload) for name, payload in schema_files.items()
    }
    properties_bytes = _ordered_properties(
        base_properties,
        {
            "runtime.version": runtime_version,
            "bridge.contract.sha256": sha256(
                files["scripts/runtime/python/schemas/oob/clawbot_flow_android_bridge.v2.json"]
            ),
            "clawbot_flow.commit": flow_commit,
            "clawbot_flow.source.sha256": flow_source_hash,
            "clawbot_flow.adapted.sha256": adapted_tree_hash,
            "clawbot_flow.provenance.path": PROVENANCE_PATH,
            "clawbot_flow.provenance.sha256": sha256(provenance_bytes),
            "omnitransfer.commit": ot_commit,
            "omnitransfer.source.sha256": ot_source_hash,
            "omnitransfer.checkpoint.sha256": sha256(files[checkpoint_archive]),
            "clawbot_flow.catalog.manifest.sha256": sha256(files[active_manifest_name]),
            **schema_updates,
        },
    )
    files["scripts/runtime/runtime.properties"] = properties_bytes

    # Compile all Python before creating any output artifact.
    for name, payload in files.items():
        if name.endswith(".py"):
            compile(payload.decode("utf-8"), name, "exec")
        if name.startswith(FLOW_ARCHIVE_PREFIX) and name.endswith((".py", ".json")):
            without_urls = URL_RE.sub("", payload.decode("utf-8"))
            for term in EXTERNAL_TERMS:
                without_urls = without_urls.replace(term, "")
            if re.search(r"omniflow|OmniFlow|OMNIFLOW", without_urls):
                raise ValueError(f"unmigrated ClawBotFlow namespace token in {name}")

    archive_bytes = build_archive_bytes(files)
    archive_digest = sha256(archive_bytes)
    catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
    plugin = next(item for item in catalog["plugins"] if item["id"] == component["id"])
    runtime_skill = plugin["runtimeSkill"]
    plugin["downloadSizeBytes"] = len(archive_bytes)
    runtime_skill["packagedArchivePath"] = f"runtime-components/{archive_path.name}"
    runtime_skill["packagedArchiveSha256"] = archive_digest
    runtime_skill["prebuiltRuntimeSha256"] = archive_digest
    if component_archive_url:
        parsed = urlparse(component_archive_url)
        if parsed.scheme != "https" or not parsed.netloc or not component_archive_url.endswith(
            f"-{version}.zip"
        ):
            raise ValueError("component archive URL must be HTTPS and match the component version")
        runtime_skill["componentArchiveUrl"] = component_archive_url
        runtime_skill["componentArchiveSha256"] = archive_digest
    else:
        # Do not point OTA installs at bytes that have not been published.
        runtime_skill.pop("componentArchiveUrl", None)
        runtime_skill.pop("componentArchiveSha256", None)
    catalog_bytes = (json.dumps(catalog, ensure_ascii=False, indent=2) + "\n").encode("utf-8")

    return BuildResult(
        files=files,
        targets={
            provenance_path: provenance_bytes,
            properties_path: properties_bytes,
            archive_path: archive_bytes,
            catalog_path: catalog_bytes,
        },
        properties=read_properties(properties_bytes),
        provenance=provenance,
        archive_bytes=archive_bytes,
    )


def _write_targets_atomically(targets: dict[Path, bytes]) -> None:
    """Stage and fsync every output; publish the catalog last, with rollback on error."""
    staged: dict[Path, Path] = {}
    previous: dict[Path, bytes | None] = {}
    replaced: list[Path] = []
    try:
        for destination, payload in targets.items():
            destination.parent.mkdir(parents=True, exist_ok=True)
            previous[destination] = destination.read_bytes() if destination.exists() else None
            fd, temporary_name = tempfile.mkstemp(
                prefix=f".{destination.name}.", suffix=".tmp", dir=destination.parent
            )
            temporary = Path(temporary_name)
            staged[destination] = temporary
            with os.fdopen(fd, "wb") as stream:
                stream.write(payload)
                stream.flush()
                os.fsync(stream.fileno())
            os.chmod(temporary, 0o755 if destination.suffix == ".py" else 0o644)
        ordered = sorted(targets, key=lambda path: path.name == "catalog.v1.json")
        for destination in ordered:
            os.replace(staged[destination], destination)
            replaced.append(destination)
    except BaseException:
        for destination in reversed(replaced):
            old = previous[destination]
            if old is None:
                destination.unlink(missing_ok=True)
            else:
                destination.write_bytes(old)
        raise
    finally:
        for temporary in staged.values():
            temporary.unlink(missing_ok=True)


def _default_flow_root(repository_root: Path) -> Path | None:
    for candidate in (
        repository_root.parent / "omniflow-exp",
        repository_root.parent / "ClawBotFlow-exp",
    ):
        if candidate.is_dir():
            return candidate
    return None


def main(argv: list[str] | None = None) -> int:
    default_repository = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repository-root", type=Path, default=default_repository)
    parser.add_argument("--clawbot-flow-root", type=Path)
    parser.add_argument("--omnitransfer-root", type=Path)
    parser.add_argument("--check", action="store_true", help="verify checked-in outputs without writing")
    parser.add_argument(
        "--allow-dirty",
        action="store_true",
        default=os.environ.get("OOB_ALLOW_DIRTY_RUNTIME_SOURCES", "").lower()
        in {"1", "true", "yes", "on"},
        help="package explicit local worktrees and mark dirty commits (development only)",
    )
    parser.add_argument(
        "--component-archive-url",
        help="optional published HTTPS asset URL; omitted for packaged-only APK distribution",
    )
    arguments = parser.parse_args(argv)
    repository_root = arguments.repository_root.resolve()
    flow_root = arguments.clawbot_flow_root or (
        Path(os.environ["CLAWBOT_FLOW_UPSTREAM_ROOT"])
        if os.environ.get("CLAWBOT_FLOW_UPSTREAM_ROOT")
        else _default_flow_root(repository_root)
    )
    transfer_root = arguments.omnitransfer_root or (
        Path(os.environ["OMNITRANSFER_UPSTREAM_ROOT"])
        if os.environ.get("OMNITRANSFER_UPSTREAM_ROOT")
        else repository_root.parent / "OmniTransfer"
    )
    if flow_root is None:
        parser.error("pass --clawbot-flow-root or set CLAWBOT_FLOW_UPSTREAM_ROOT")
    try:
        result = build_bundle(
            repository_root,
            flow_root,
            transfer_root,
            allow_dirty=arguments.allow_dirty,
            component_archive_url=arguments.component_archive_url,
        )
        mismatches = [
            path.relative_to(repository_root).as_posix()
            for path, expected in result.targets.items()
            if not path.is_file() or path.read_bytes() != expected
        ]
        if arguments.check:
            if mismatches:
                print("RUNTIME_BUNDLE_CHECK=FAIL", file=sys.stderr)
                for name in mismatches:
                    print(f"- stale: {name}", file=sys.stderr)
                return 1
        elif mismatches:
            _write_targets_atomically(
                {
                    path: payload
                    for path, payload in result.targets.items()
                    if not path.is_file() or path.read_bytes() != payload
                }
            )
        archive_path = next(path for path in result.targets if path.suffix == ".zip")
        print("RUNTIME_BUNDLE_CHECK=PASS")
        print(f"- archive={archive_path.relative_to(repository_root)}")
        print(f"- entries={len(result.files)} bytes={len(result.archive_bytes)}")
        print(f"- sha256={result.archive_sha256}")
        print(f"- clawbot_flow_commit={result.properties['clawbot_flow.commit']}")
        print(f"- adapted_tree_sha256={result.properties['clawbot_flow.adapted.sha256']}")
        print(f"- changed={len(mismatches)} mode={'check' if arguments.check else 'write'}")
        return 0
    except (OSError, ValueError, KeyError, json.JSONDecodeError) as error:
        print(f"RUNTIME_BUNDLE_CHECK=FAIL\n- {error}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
