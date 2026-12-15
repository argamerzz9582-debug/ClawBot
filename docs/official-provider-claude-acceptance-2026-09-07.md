# Official Provider and Claude Code: Acceptance not passed

## The confirmed phenomenon

2026-09-07 09:21, real machine Claude Code ACP 0.74.0 successfully initialized, created a session and submitted `session/prompt`, but two times about 0.5 seconds and 0.25 seconds received the official JSON-RPC error. Error from the official gateway: `403 The current login certificate does not have access to the model interface `. The first request ID is `20260907012115169476356nJdZ0PcC`, which can be used for server-side search logs. `first_text` is a false display here and cannot be used as evidence of a successful response.

## The current link

The official Provider address is from `ClawBotAccount.currentAiRequestAccess()` and the default gateway is `https://model-api.omnimind.com.cn`. `AgentDispatchConfiguration` Leave the request credentials for the current official account to the shared configuration map; Claude Code uses `ANTHROPIC_BASE_URL`, `ANTHROPIC_AUTH_TOKEN`, `ANTHROPIC_API_KEY`, and selected models. The inference request for Claude Code uses Anthropic Messages; ACP is a unified application with the agent's session protocol, and does not automatically compatibility with the server-side interface format or permissions.

403 has not been shown to be an interface path permission, a header compatibility, or a model permission. The current repository can't find this server-side error copy, and can't be fixed by modifying the local model name or skipping the authentication.

## Pre-conditions for emulator acceptance

The user requests that the subsequent execution in the simulator. `emulator-5556` has been switched through the actual interface Claude Code, currently only a custom provider, did not log in to the official account; the user is requested to complete the official login. The success of custom LLMTHU cannot replace the acceptance of the official account path.

After logging in, you need to select the official Provider through the interface, select the model in the directory, send the unique test password, and check the gateway results, ACP text/final state, and UI maintext. Perform the switching model and continue the conversation. Only if these complete steps are adopted can this subparagraph be adopted.

The original local log: `/tmp/oob-real-device-runtime.log`. Do not write account credentials to reports or test sets.
