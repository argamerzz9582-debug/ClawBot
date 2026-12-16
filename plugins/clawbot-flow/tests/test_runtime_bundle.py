from __future__ import annotations

import hashlib
import importlib.util
from io import BytesIO
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
from urllib.parse import urljoin
from zipfile import ZIP_DEFLATED, ZipFile


COMPONENT_ROOT = Path(__file__).resolve().parents[1]
REPOSITORY_ROOT = COMPONENT_ROOT.parents[1]
CATALOG_PATH = REPOSITORY_ROOT / "plugins/catalog.v1.json"
DEFAULT_ARCHIVE_PATH = REPOSITORY_ROOT / "artifacts/clawbot-flow-gui-runtime-2.1.8.zip"
ARCHIVE_PATH = Path(
    os.environ.get("CLAWBOT_FLOW_COMPONENT_TEST_ARCHIVE", str(DEFAULT_ARCHIVE_PATH))
)
BUILDER_PATH = REPOSITORY_ROOT / "scripts/build-prebuilt-clawbot-flow-runtime.py"
OOB_GENERATOR_PATH = REPOSITORY_ROOT / "scripts/generate-oob-action-schema.py"
OOB_SCHEMA_PATH = COMPONENT_ROOT / "schemas/oob/oob_canonical_actions.v1.json"
OOB_KOTLIN_PATH = REPOSITORY_ROOT / "baselib/src/main/java/com/clawbot/ai/baselib/runlog/OobActionSchema.kt"
SPEC = importlib.util.spec_from_file_location("clawbot_flow_bundle_builder", BUILDER_PATH)
assert SPEC and SPEC.loader
builder = importlib.util.module_from_spec(SPEC)
sys.modules[SPEC.name] = builder
SPEC.loader.exec_module(builder)


def _source_root(environment_name: str, names: tuple[str, ...]) -> Path | None:
    configured = os.environ.get(environment_name)
    if configured:
        return Path(configured)
    for name in names:
        candidate = REPOSITORY_ROOT.parent / name
        if (candidate / ".git").exists():
            return candidate
    return None


class OobSchemaGenerationTest(unittest.TestCase):
    def test_english_mirror_and_kotlin_generation_are_deterministic(self) -> None:
        document = json.loads(OOB_SCHEMA_PATH.read_text(encoding="utf-8"))

        def verify_localized(value: object) -> None:
            if isinstance(value, dict):
                if set(value) == {"zh_cn", "en_us"}:
                    self.assertIsInstance(value["en_us"], str)
                    self.assertEqual(value["zh_cn"], value["en_us"])
                    self.assertIsNone(builder.HAN_RE.search(value["en_us"]))
                else:
                    for child in value.values():
                        verify_localized(child)
            elif isinstance(value, list):
                for child in value:
                    verify_localized(child)

        verify_localized(document)
        kotlin = OOB_KOTLIN_PATH.read_text(encoding="utf-8")
        self.assertIsNone(builder.HAN_RE.search(kotlin))
        subprocess.run(
            [sys.executable, str(OOB_GENERATOR_PATH), "--check"],
            cwd=REPOSITORY_ROOT,
            check=True,
            capture_output=True,
            text=True,
        )
        with tempfile.TemporaryDirectory() as temporary:
            reproduced = Path(temporary) / "OobActionSchema.kt"
            subprocess.run(
                [
                    sys.executable,
                    str(OOB_GENERATOR_PATH),
                    "--output",
                    str(reproduced),
                ],
                cwd=REPOSITORY_ROOT,
                check=True,
                capture_output=True,
                text=True,
            )
            self.assertEqual(reproduced.read_bytes(), OOB_KOTLIN_PATH.read_bytes())


class RuntimeBundleTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.archive_path = ARCHIVE_PATH
        cls.archive_bytes = cls.archive_path.read_bytes()
        with ZipFile(cls.archive_path) as archive:
            cls.infos = archive.infolist()
            cls.names = [info.filename for info in cls.infos]
            cls.files = {name: archive.read(name) for name in cls.names}
        cls.properties = builder.read_properties(
            cls.files["scripts/runtime/runtime.properties"]
        )
        cls.provenance_path = cls.properties["clawbot_flow.provenance.path"]
        cls.provenance = json.loads(cls.files[cls.provenance_path])

    def test_release_asset_matches_catalog(self) -> None:
        if os.environ.get("CLAWBOT_FLOW_COMPONENT_TEST_ARCHIVE"):
            self.skipTest("working-tree component is not a catalog release asset")
        catalog = json.loads(CATALOG_PATH.read_text(encoding="utf-8"))["plugins"][0]
        runtime_skill = catalog["runtimeSkill"]
        archive_digest = hashlib.sha256(self.archive_bytes).hexdigest()
        self.assertEqual(self.archive_path.stat().st_size, catalog["downloadSizeBytes"])
        self.assertEqual(archive_digest, runtime_skill["packagedArchiveSha256"])
        self.assertEqual(archive_digest, runtime_skill["prebuiltRuntimeSha256"])
        self.assertEqual(
            f"runtime-components/{self.archive_path.name}",
            runtime_skill["packagedArchivePath"],
        )
        remote_url = runtime_skill.get("componentArchiveUrl")
        remote_sha = runtime_skill.get("componentArchiveSha256")
        self.assertEqual(bool(remote_url), bool(remote_sha))
        if remote_url:
            self.assertTrue(remote_url.startswith("https://"))
            self.assertTrue(remote_url.endswith(f"-{catalog['version']}.zip"))
            self.assertEqual(archive_digest, remote_sha)

    def test_release_is_self_contained_mobile_component(self) -> None:
        required = {
            "component.json",
            "README.md",
            "INSTALL_DIR.json",
            "SKILL.md",
            "scripts/runtime/python/clawbot_flow/bridge.py",
            "scripts/runtime/python/config/paper_androidworld.json",
            "vendor/site-packages/json_repair/__init__.py",
            "scripts/runtime/python/schemas/oob/clawbot_flow_android_bridge.v2.json",
            "scripts/runtime/python/schemas/oob/clawbot_flow_checker_rule.v2.json",
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/runtime.py",
            self.provenance_path,
        }
        self.assertTrue(required <= set(self.names))
        self.assertIn(
            "scripts/runtime/python/clawbot_flow/catalog/releases/2026.08.06.2/function_store.json",
            self.names,
        )
        self.assertIn(
            "scripts/runtime/python/clawbot_flow/catalog/releases/2026.08.06.2/states.json.xz.b64",
            self.names,
        )
        self.assertEqual(len(self.names), len(set(self.names)))
        self.assertFalse(any(name.endswith((".zip", ".whl")) for name in self.names))
        self.assertFalse(any("omniflow" in name for name in self.names))
        self.assertNotIn("pyproject.toml", self.names)
        self.assertNotIn("uv.lock", self.names)
        self.assertFalse(
            any(name.startswith("scripts/runtime/python/clawbot_flow_mcp/") for name in self.names)
        )
        self.assertFalse(any("/.venv/" in f"/{name}" for name in self.names))
        self.assertFalse(any(name.startswith(".venv/") for name in self.names))

    def test_provenance_manifest_authenticates_every_source_layer(self) -> None:
        provenance = self.provenance
        self.assertEqual(provenance["schema_version"], builder.PROVENANCE_SCHEMA)
        self.assertEqual(provenance["adaptation_version"], builder.ADAPTATION_VERSION)
        self.assertEqual(
            hashlib.sha256(self.files[self.provenance_path]).hexdigest(),
            self.properties["clawbot_flow.provenance.sha256"],
        )
        working_manifest = (
            COMPONENT_ROOT
            / "runtime-skill/clawbot-flow-gui-runtime"
            / self.provenance_path
        )
        self.assertEqual(working_manifest.read_bytes(), self.files[self.provenance_path])

        flow = provenance["clawbot_flow"]
        self.assertEqual(flow["commit"], self.properties["clawbot_flow.commit"])
        self.assertRegex(flow["commit"], r"^[a-f0-9]{40}$")
        self.assertEqual(
            flow["upstream_declared_sha256"],
            self.properties["clawbot_flow.source.sha256"],
        )
        self.assertEqual(
            flow["adapted_package_tree_sha256"],
            self.properties["clawbot_flow.adapted.sha256"],
        )
        flow_records = flow["files"]
        self.assertEqual(len(flow_records), 36)
        self.assertEqual(
            len({record["packaged"] for record in flow_records}), len(flow_records)
        )
        package_files: dict[str, bytes] = {}
        for record in flow_records:
            packaged = record["packaged"]
            payload = self.files[packaged]
            self.assertEqual(hashlib.sha256(payload).hexdigest(), record["packaged_sha256"])
            self.assertRegex(record["source_sha256"], r"^[a-f0-9]{64}$")
            if packaged.startswith(builder.FLOW_ARCHIVE_PREFIX):
                package_files[packaged.removeprefix(builder.FLOW_ARCHIVE_PREFIX)] = payload
        self.assertEqual(
            builder.canonical_tree_sha256(package_files),
            self.properties["clawbot_flow.adapted.sha256"],
        )

        transfer = provenance["omnitransfer"]
        self.assertEqual(transfer["commit"], self.properties["omnitransfer.commit"])
        self.assertRegex(transfer["commit"], r"^[a-f0-9]{40}$")
        transfer_names = {
            name for name in self.names if name.startswith(builder.OT_ARCHIVE_PREFIX)
        }
        self.assertEqual(
            transfer_names, {record["packaged"] for record in transfer["files"]}
        )
        for record in transfer["files"]:
            payload = self.files[record["packaged"]]
            self.assertEqual(record["transform"], "byte-pinned")
            self.assertEqual(hashlib.sha256(payload).hexdigest(), record["source_sha256"])
            self.assertEqual(record["source_sha256"], record["packaged_sha256"])

        vendor = provenance["vendor"]
        vendor_tree = builder.verify_vendor_record(self.files, vendor["version"])
        self.assertEqual(vendor_tree, vendor["tree_sha256"])
        for record in vendor["files"]:
            self.assertEqual(
                hashlib.sha256(self.files[record["packaged"]]).hexdigest(),
                record["sha256"],
            )
        for section in ("schema_overlays", "component_overlays"):
            for record in provenance[section]:
                source = REPOSITORY_ROOT / record["source"]
                self.assertEqual(source.read_bytes(), self.files[record["packaged"]])
                self.assertEqual(
                    hashlib.sha256(self.files[record["packaged"]]).hexdigest(),
                    record["sha256"],
                )

    def test_manifest_hashes_cover_schemas_bridge_catalog_and_checkpoint(self) -> None:
        schema_prefix = "scripts/runtime/python/schemas/oob/"
        declared_schemas = {
            key.removeprefix("schema.").removesuffix(".sha256"): value
            for key, value in self.properties.items()
            if key.startswith("schema.") and key.endswith(".sha256")
        }
        actual_schemas = {
            name.removeprefix(schema_prefix): hashlib.sha256(payload).hexdigest()
            for name, payload in self.files.items()
            if name.startswith(schema_prefix)
        }
        self.assertEqual(declared_schemas, actual_schemas)
        self.assertIn("clawbot_flow_checker_rule.v2.json", declared_schemas)
        self.assertNotIn("clawbot_flow_checker_rule.v1.json", declared_schemas)
        self.assertEqual(
            self.properties["bridge.contract.sha256"],
            declared_schemas["clawbot_flow_android_bridge.v2.json"],
        )
        release = self.properties["clawbot_flow.catalog.release"]
        manifest_name = (
            f"{builder.FLOW_ARCHIVE_PREFIX}catalog/releases/{release}/manifest.json"
        )
        self.assertEqual(
            self.properties["clawbot_flow.catalog.manifest.sha256"],
            hashlib.sha256(self.files[manifest_name]).hexdigest(),
        )
        checkpoint = builder.OT_ARCHIVE_PREFIX + self.properties["omnitransfer.checkpoint"]
        self.assertEqual(
            self.properties["omnitransfer.checkpoint.sha256"],
            hashlib.sha256(self.files[checkpoint]).hexdigest(),
        )
        for name, payload in self.files.items():
            if "/catalog/releases/" not in name or not name.endswith("/manifest.json"):
                continue
            manifest = json.loads(payload)
            for child, expected in manifest["files"].items():
                child_name = name.rsplit("/", 1)[0] + "/" + child
                self.assertEqual(
                    expected, hashlib.sha256(self.files[child_name]).hexdigest()
                )

    def test_schema_ids_and_relative_references_resolve(self) -> None:
        prefix = "scripts/runtime/python/schemas/oob/"
        documents = {
            name.removeprefix(prefix): json.loads(payload)
            for name, payload in self.files.items()
            if name.startswith(prefix) and name.endswith(".json")
        }
        identifiers = {
            document["$id"]: name
            for name, document in documents.items()
            if "$id" in document
        }
        for schema_id, name in identifiers.items():
            self.assertEqual(f"https://clawbot.local/schemas/oob/{name}", schema_id)

        def visit(value: object, base: str) -> None:
            if isinstance(value, dict):
                reference = value.get("$ref")
                if isinstance(reference, str) and not reference.startswith("#"):
                    self.assertIn(urljoin(base, reference), identifiers)
                for child in value.values():
                    visit(child, base)
            elif isinstance(value, list):
                for child in value:
                    visit(child, base)

        for name, document in documents.items():
            visit(document, str(document.get("$id") or f"https://clawbot.local/{name}"))
        checker = documents["clawbot_flow_checker_rule.v2.json"]
        self.assertEqual(checker["required"], ["source_state_id", "action"])
        self.assertEqual(
            documents["clawbot_flow_function.v2.json"]["properties"]["checker_rules"]["items"]["$ref"],
            "clawbot_flow_checker_rule.v2.json",
        )

    def test_archive_is_deterministic_and_python_namespace_is_canonical(self) -> None:
        self.assertEqual(self.names, sorted(self.names, key=lambda value: value.encode("utf-8")))
        for info in self.infos:
            self.assertFalse(info.is_dir())
            self.assertEqual(info.date_time, builder.ZIP_TIMESTAMP)
            self.assertEqual(info.create_system, 3)
            self.assertEqual(info.external_attr >> 16, 0o100644)
            self.assertEqual(info.compress_type, ZIP_DEFLATED)
        self.assertEqual(builder.build_archive_bytes(self.files), self.archive_bytes)
        for name, payload in self.files.items():
            if name.endswith(".py"):
                compile(payload.decode("utf-8"), name, "exec")
            if name.startswith(builder.FLOW_ARCHIVE_PREFIX) and name.endswith((".py", ".json")):
                text = builder.URL_RE.sub("", payload.decode("utf-8"))
                for term in builder.EXTERNAL_TERMS:
                    text = text.replace(term, "")
                self.assertIsNone(re.search(r"omniflow|OmniFlow|OMNIFLOW", text), name)
        self.assertIn("clawbot_flow_source_sha256", self.files[builder.FLOW_ARCHIVE_PREFIX + "bridge.py"].decode("utf-8"))
        self.assertIn("clawbot_flow/runtime", self.files[builder.FLOW_ARCHIVE_PREFIX + "bridge.py"].decode("utf-8"))

    def test_english_catalog_metadata_preserves_device_recognition_data(self) -> None:
        execution = self.files[builder.FLOW_ARCHIVE_PREFIX + "runtime/execution.py"].decode("utf-8")
        self.assertEqual(
            builder.HAN_RE.findall(execution),
            ["关闭", "跳过", "稍后", "以后再说", "暂不", "广告", "推广", "开屏"],
        )
        for release, expected in builder.CATALOG_INPUT_TEXT.items():
            store_name = f"{builder.FLOW_ARCHIVE_PREFIX}catalog/releases/{release}/function_store.json"
            store = json.loads(self.files[store_name])
            self.assertEqual(set(store["functions"]), set(expected))
            for function_id, function in store["functions"].items():
                self.assertIsNone(builder.HAN_RE.search(function["name"]))
                self.assertIsNone(builder.HAN_RE.search(function["description"]))
                actual_input = [
                    step["action"]["args"]["text"]
                    for step in function["steps"]
                    if step["action"]["tool"] == "input_text"
                ]
                self.assertEqual(actual_input, expected[function_id])
            expected_han = sorted(
                value
                for values in expected.values()
                for value in values
                if builder.HAN_RE.fullmatch(value)
            )
            self.assertEqual(sorted(builder.HAN_RE.findall(self.files[store_name].decode("utf-8"))), expected_han)
            state_record = next(
                record
                for record in self.provenance["clawbot_flow"]["files"]
                if record["packaged"].endswith(f"/{release}/states.json.xz.b64")
            )
            self.assertEqual(state_record["transform"], "byte-pinned")
            self.assertEqual(state_record["source_sha256"], state_record["packaged_sha256"])

    def test_release_pins_canonical_omnitransfer_v9(self) -> None:
        prefix = builder.OT_ARCHIVE_PREFIX
        checkpoint = prefix + self.properties["omnitransfer.checkpoint"]
        self.assertIn(checkpoint, self.names)
        with ZipFile(BytesIO(self.files[checkpoint])) as weights:
            weight_names = set(weights.namelist())
            checkpoint_config = weights.read("__config_json__.npy")
        self.assertIn(b'"visual_encoder":"deterministic_icon_v1"', checkpoint_config)
        self.assertFalse(any(name.startswith("visual_encoder.") for name in weight_names))
        self.assertIn("missing_visual.npy", weight_names)
        runtime = self.files[prefix + "runtime.py"].decode("utf-8")
        self.assertIn("min_probability=0.0", runtime)
        self.assertIn("min_margin=0.0", runtime)
        self.assertNotIn("coordinate_stretch_fallback", runtime)
        execution = self.files[builder.FLOW_ARCHIVE_PREFIX + "runtime/execution.py"].decode("utf-8")
        self.assertTrue(
            "_ALIGNMENT_MIN_PROBABILITY = 0.0" in execution
            or "_ALIGNMENT_MIN_PROBABILITY = MINIMUM_CONTEXTUAL_MAPPING_CONFIDENCE" in execution
        )

    def test_extracted_python_runtime_loads_both_catalogs(self) -> None:
        if importlib.util.find_spec("numpy") is None:
            self.skipTest("NumPy 2.2.6 is required for the Python runtime integration smoke")
        with tempfile.TemporaryDirectory(prefix="clawbot-flow-bundle-test-") as temporary:
            ZipFile(self.archive_path).extractall(temporary)
            code = """
import json, sys
from pathlib import Path
root = Path(sys.argv[1])
sys.path.insert(0, str(root / 'scripts/runtime/python'))
sys.path.insert(0, str(root / 'vendor/site-packages'))
import clawbot_flow
import clawbot_flow.core.schemas as schemas
from clawbot_flow.catalog import load_catalog, load_default_catalog
assert schemas.load_canonical_action_schema()['schema_version'] == 'oob.canonical_actions.v1'
assert schemas.load_clawbot_flow_run_log_schema()['$id'].endswith('/clawbot_flow_run_log.v1.json')
assert schemas.load_checker_rule_schema()['$id'].endswith('/clawbot_flow_checker_rule.v2.json')
default = load_default_catalog()
older = load_catalog(default.root.parent / '2026.08.06.1')
assert clawbot_flow.ClawBotFlow.__name__ == 'ClawBotFlow'
assert (len(older.states), len(default.states)) == (13, 24)
assert sorted(default.functions) == ['manual_americano_checkout_20260806', 'order_beverage_meituan']
print('ok')
"""
            completed = subprocess.run(
                (sys.executable, "-c", code, temporary),
                text=True,
                capture_output=True,
                check=False,
            )
            self.assertEqual(completed.returncode, 0, completed.stderr)
            self.assertEqual(completed.stdout.strip(), "ok")

    def test_exact_pinned_checkouts_reproduce_all_release_outputs(self) -> None:
        if os.environ.get("CLAWBOT_FLOW_COMPONENT_TEST_ARCHIVE"):
            self.skipTest("custom archive is not the repository release output")
        flow_root = _source_root(
            "CLAWBOT_FLOW_UPSTREAM_ROOT", ("omniflow-exp", "ClawBotFlow-exp")
        )
        transfer_root = _source_root("OMNITRANSFER_UPSTREAM_ROOT", ("OmniTransfer",))
        if flow_root is None or transfer_root is None:
            self.skipTest(
                "set CLAWBOT_FLOW_UPSTREAM_ROOT and OMNITRANSFER_UPSTREAM_ROOT "
                "to reproduce pinned source blobs"
            )
        rebuilt = builder.build_bundle(REPOSITORY_ROOT, flow_root, transfer_root)
        self.assertEqual(rebuilt.archive_bytes, self.archive_bytes)
        for destination, expected in rebuilt.targets.items():
            self.assertEqual(destination.read_bytes(), expected, str(destination))


if __name__ == "__main__":
    unittest.main()
