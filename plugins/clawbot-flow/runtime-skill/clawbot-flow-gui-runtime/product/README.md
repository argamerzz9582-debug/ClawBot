# ClawBotFlow MCP Runtime

This runtime exposes ClawBotFlow through the official Model Context Protocol SDK. Any MCP host uses
the same `run_gui`, `run_function`, Function-management, and RunLog tools. A configured device MCP
endpoint exposes only `device_*` primitives; ClawBotFlow owns planning, replay, checker, OmniTransfer,
and VLM behavior.

The runtime ZIP intentionally does not contain the Python MCP SDK. The host installer maintains one
versioned SDK environment outside the runtime, so an ClawBotFlow hot update replaces only ClawBotFlow
source and assets instead of reinstalling a large dependency graph.

Required local configuration:

- `CLAWBOT_FLOW_DEVICE_MCP_URL`, the configured Streamable HTTP device MCP endpoint.
- `CLAWBOT_FLOW_DEVICE_MCP_TOKEN`, copied from ClawBot's MCP settings.
- `CLAWBOT_FLOW_STORE_PATH`, optional local Function store path.

Payment confirmation remains a user-controlled action. The packaged coffee demo stops before order
submission or payment.
