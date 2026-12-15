# Kimi Dispatch Responses

Errors `KIMI_MODEL_* channel does not support the OpenAI Responses wire API` from OOB. buildKimiCodeEnvironment Pre-assertion. It only indicates that the environment variable entry does not support the enumeration, does not mean that Kimi Harness does not support Responses, and is not network disconnection.

Official basis: MoonshotAI/kimi-code's `packages/agent-core/src/config/env-model.ts` limit environment variable provider type is kimi, anthropic, openai; `docs/en/configuration/providers.md`, `session/provider-manager.ts` support openai_responses in the configuration file. Official CLI has been removed from --config/--config-file and configured to read from KIMI_CODE_HOME/config.toml.

Fixing the existing Kimi configuration adapter and ACP launchConfigWrites / Web managedFiles:Responses use the official config.toml, and Chat Completions preserves the original environment variable entry. The two entry-shap generated logic, using the existing OOB-specific /root/.kimi-code/clawbot, does not change the user ~/.kimi-code home directory and ACP life cycle. Configuration is limited to 0600 according to the existing file writing mechanism; with Provider credentials, the content should not be output to the diagnostic log.

Verification:

- AgentConfigAdaptersTest 39, AgentWebRuntimeTest 21 passes, overwriting the Responses configuration, endpoint normalization, quotes, headers, web thinking intensity, and cut back to Chat Completions.
- True Android emulator-5556 installed in Kimi: official initialize successful, session/new successful, session/prompt does request local analog endpoint /v1/responses, carry the specified model and fictitious API key; the simulation service deliberately returns 401, and the official prompt returns an error and ends. Prove that the protocol/model mapping is executable, not a proof that the online model is successful.
- Repeatable command: `node scripts/verify-kimi-responses-wire.mjs emulator-5556`. The tool uses a stand-alone temporary Kimi home that does not overwrite the user model configuration and does not call the online model. Android must first have Ubuntu, Kimi and application ACP filesystem preload.
- APK is successfully built, log /tmp/oob-kimi-responses-build.log.
- Fix APK has been overwritten with installation emulator-5556, ADB returns Success; the persistent script then passes on the same device, outputting `initialized=true`, `sessionCreated=true`, `wireReached=true`, `exitCode=0`. The verification is still local 401 fixture, not an online provider response to acceptance.

Not yet accepted: the user's mobile phone update installation and real provider reply; currently ADB only two emulators are connected. Ubuntu tar Hard link error is another independent problem, see install-script-audit-2026-09-06.md; the local APK has included a corresponding PRoot decompression fix, and it cannot be claimed that the user's phone has been updated.
