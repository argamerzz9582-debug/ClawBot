from __future__ import annotations

import json
from pathlib import Path
import unittest


COMPONENT_ROOT = Path(__file__).resolve().parents[1]


class ClawBotFlowComponentBundleTest(unittest.TestCase):
    MCP_TOOLS = {
        "run_gui",
        "run_function",
        "list_functions",
        "register_function",
    }

    def test_component_contract_matches_current_runtime_layout(self) -> None:
        component = json.loads(
            (COMPONENT_ROOT / "component.json").read_text(encoding="utf-8")
        )
        self.assertEqual(component["schemaVersion"], 1)
        self.assertEqual(component["id"], "com.clawbot.ai.flow")
        self.assertRegex(component["version"], r"^\d+\.\d+\.\d+$")
        self.assertEqual(component["kind"], "runtime_component")
        self.assertEqual(component["androidAdapter"], "clawbot_flow_android_gui")
        self.assertEqual(component["skill"]["id"], "clawbot-flow-gui-runtime")
        self.assertEqual(
            component["install"],
            {
                "manager": "bundled",
                "sitePackages": "vendor/site-packages",
            },
        )
        self.assertFalse(
            (COMPONENT_ROOT / "runtime-skill/clawbot-flow-gui-runtime/uv.lock").exists()
        )
        self.assertTrue((COMPONENT_ROOT / "schemas/oob").is_dir())

        catalog = json.loads(
            (COMPONENT_ROOT.parent / "catalog.v1.json").read_text(encoding="utf-8")
        )["plugins"][0]
        self.assertEqual(
            catalog["runtimeSkill"]["packagedArchivePath"],
            f"runtime-components/clawbot-flow-gui-runtime-{component['version']}.zip",
        )

        mcp = component["mcp"]
        self.assertEqual(mcp["providedBy"], "clawbot")
        self.assertEqual(mcp["transports"], ["streamable-http"])
        self.assertNotIn("deviceEndpoint", mcp)
        self.assertEqual(set(mcp["tools"]), self.MCP_TOOLS)

if __name__ == "__main__":
    unittest.main()
