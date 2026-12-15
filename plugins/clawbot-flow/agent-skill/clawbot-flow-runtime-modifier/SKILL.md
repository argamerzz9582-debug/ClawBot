---
name: clawbot-flow-runtime-modifier
description: Safely inspect, edit, validate, hot reload, and recover the ClawBotFlow Python runtime inside ClawBot. Use when changing the VLM planner, prompts, GUI execution policy, replay, retry, checker, Function, or RunLog behavior through the official ClawBotFlow developer override tools.
---

# Modify ClawBotFlow Runtime

Treat the packaged runtime as immutable. Make focused Python edits through the Android-managed
developer override.

## Workflow

1. Call `get_clawbot_flow_python_override` without a path and record the runtime version and modified
   files.
2. Call it again with the exact `clawbot_flow/**/*.py` path to read current source and SHA-256.
3. Change one owning file with the smallest coherent edit.
4. Call `apply_clawbot_flow_python_override` with the path and complete file content. It validates Python
   syntax, restarts the worker, checks the runtime contract, and rolls back on failure.
5. Exercise the affected operation. Use `reload_clawbot_flow_python_override` only when a clean worker
   restart is needed without another edit.
6. If the override is unhealthy, call `clear_clawbot_flow_python_override` with `confirm=true` to restore
   the pinned runtime.

## Ownership

- Modify planner and prompts under `clawbot_flow/vlm/`.
- Modify retry, checker, replay, and execution policy under `clawbot_flow/runtime/`.
- Modify Function and RunLog behavior in their ClawBotFlow packages.
- Do not modify, replace, or emulate OmniTransfer. Failed target mappings must use the normal VLM
  fallback and must never replay source-device coordinates silently.
- Do not weaken payment confirmation or other user-consent boundaries.

Apply whole-file content only. Never write directly into the pinned runtime installation directory.
