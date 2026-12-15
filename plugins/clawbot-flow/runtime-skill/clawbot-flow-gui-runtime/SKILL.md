---
name: clawbot-flow-gui-runtime
description: Install the pinned ClawBotFlow GUI runtime used by the ClawBot VLM plugin.
compatibility: Android arm64-v8a with the ClawBot Alpine runtime
metadata:
  owner: clawbot
  runtime: clawbot_flow
---

# ClawBotFlow GUI Runtime

This Skill is managed by the ClawBotFlow plugin. ClawBot's built-in
Streamable HTTP MCP endpoint exposes the Runtime to any standard MCP host. No
Agent-specific installer, Python MCP SDK, branch, or private protocol is
required on the phone.

The Skill owns usage guidance. The versioned component archive owns the
runtime implementation: pinned ClawBotFlow, canonical OmniTransfer v9, checkpoint,
and the small bundled pure-Python dependency. ClawBot owns Android
permissions, observations, actions, model access, RunLogs, the process bridge,
and the standard MCP endpoint. There is no nested runtime ZIP, virtual
environment, dependency resolver, or private dependency installer.

Use `run_gui` for a new task, `run_function` for a registered Function,
`list_functions` for discovery, and `register_function` to register a successful
`run_gui` RunLog. Observation, action, model, RunLog persistence, and destructive
management operations remain internal to ClawBot.
