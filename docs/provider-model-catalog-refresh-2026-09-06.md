# Provider Model Directory Refresh: Verified Results and Unfinished Items

## Uniform Responsibilities

Provider is the source of the accessible model directory; agentConfigAdapterRegistry maps the same directory to the official configuration of each program; localAcpRuntime reads, sets models, and processes the configuration, sets up, and processes the configuration through the negotiated ACP session capability. The interface follows a model and parameter card. Ordinary start and send no new network directory requests, click on the model to refresh in real time; the success directory is used by existing storage for the next start-up, without storing the results instead of explicit refresh.

## Kimi has been verified

- Reason: The ACP startup configuration is injected with only a single KIMI_MODEL_NAME, and the Responses configuration has only one entry. The model card reads the official configOptions, which can only be seen. The explicit refresh is only processed by the ClawBot branch, and Kimi returns the existing snapshot.
- Fix: ACP Unified use of Kimi official config.toml multi-model directory, retaining the original model ID, name and available metadata; explicitly refresh the Provider directory and update the configuration; with the same session/load read the updated option, suppress historical playback into the real-time stream.
- The directory is written to multiplex the existing Provider storage contract, and the problem is that the original read end is still there, and the result is successfully found but not written. The evidence does not enter the catalogue; the old result of the Provider modification is isolated by version/endpoint check.
- Official CLI testing: Anthropic, Chat Completions, and Responses interfaces all complete the first request, switch between the second model, refresh the third model, restart the process, and resume the same session. The model for each inspection four times is true HTTP for the requested model ID; interface replies are local deterministic fixtures, not online inference.
- True machine b49f281b: Provider returns and saves 95 directory items. Select DeepSeek-V3-250324, the actual reply `KIMI_MODEL_SWITCH_OK`(5.7 seconds); switch DeepSeek-V3.1 with the token that answers the previous one, and the actual answer is right (5.2 seconds). The app is reopened after the explicit force-stop, and the model is still DeepSeek-V3.1, and the message is reserved.
- Installed Kimi Repair APK:`/tmp/oob-kimi-model-catalog-final-20260906.apk`. This does not include the following subsequent public-level changes.
- Evidence: `verification/kimi-model-catalog-20260906/` screenshot; `scripts/verify-kimi-model-catalog.mjs`.

## Public-layer changes (completed full equipment acceptance)

- Expertimally refreshed by shared Provider + configAdapterId capability assignment, no longer according to the Kimi ID special judgment; clawBot reuses the same Provider to get the function to avoid repeating network requests.
- LocalAcpRuntime handles configuration refreshes according to loadSession negotiation power, reuses existing playback suppression and session registration, and does not increase the reopening of the session or retry protocol.
- availableModels of Claude Code to access the Provider directory and retain other fields of settings.json; the official Provider patch of DSH supports multiple models. Codex/OpenCode uses the existing directory to write the adapter.
- Passive model/list project the same successfully discovered directory, no longer fixedly return only the current Dispatch model.
- Android Unit inspection: AgentConfigAdaptersTest, AgentAdapterCatalogTest, AgentRuntimeManagerConfigTest, AgentWebRuntimeTest, ModelProviderConfigStoreTest Adopted.

## Failure cannot be passed.

`scripts/verify-harness-model-catalog.mjs` consumption Android test generated initial/refresh two configurations, using real-installing programs and local HTTP fixtures.

- Claude Code, Codex, OpenCode: access to two Provider models and switch requests successfully at start-up; after writing to the third model, the same session/load still returns the old option. After an additional 2 seconds, Codex/OpenCode the result is the same. This failure cannot be masked by modifying the interface option.
- Claude Code 0.74.0's getOrCreateSession Returns directly to existing when the session parameter fingerprint is the same configOptions.Codex 1.10.0 and the current OpenCode also retain the runtime directory.
- DSH: Multi-model request path can be executed, but the official ACP does not implement session/load; it must be handled according to the outcome of the initialize consultation and this capability must not be falsified.
- The official Codex app-server generates only cursor/includeHidden/limit of the ModelListParams schema, with no mandatory refresh parameters; it is not possible to create a refresh parameter.

The complete acceptance of the new model in operation, the restart recovery of all assistants, and the switching of multiple assistants has not yet passed. Public layer changes have not been installed on the phone, and should not be used to declare that all assistants have been repaired.

The repository prohibits the addition of the renew/reopen path. Users have been asked if they are allowed to reuse existing reconnected processes, reload the assistant and restore the original conversation while idle, or keep running without overloading, and the new model takes effect next time. Automatic overloading is not introduced before the selection is received.
