# OOB ACP Harness adaptation boundary

This article records the unified ACP access method of local Harness in ClawBot(OOB). The goal is: each Harness declares only its own external runtime differences, and the main chat, session, provider, streaming events, and plug-in capabilities all follow the same path. The built-in directory is based on `app/src/main/assets/acp/agents.json`.

## General principles

The shared boundaries of OOB are ACP session/runtime:

```text
Flutter Chat
    ↓ ACP event reducer / runtime coordinator
AgentRuntimeManager
    ↓ shared session/new/load/list/prompt/update/cancel
LocalAcpRuntime
    ↓ profile + AcpHarnessAdapter
official ACP Harness process
```

The specific name of Harness can only be used to register the official profile. The runtime should not be written as a manufacturer branch such as `if (codex)` on the main road to repair behavior. The main path is to obtain the capability through the profile:

```kotlin
val adapter = AcpHarnessAdapters.forProfile(profile)
```

The current capacity entrance is located at:

- `app/src/main/java/com/clawbot/ai/agent/runtime/AcpHarnessAdapters.kt`
- `app/src/main/java/com/clawbot/ai/agent/runtime/AcpAgentProfileStore.kt`
- `app/src/main/java/com/clawbot/ai/agent/runtime/AgentRuntimeManager.kt`
- `app/src/main/java/com/clawbot/ai/agent/runtime/LocalAcpRuntime.kt`
- `app/src/main/java/com/clawbot/ai/agent/runtime/AgentRuntimeMcp.kt`

## The request must carry itself.

The runtime no longer saves the "currently selected global agent". `AgentConversationModePolicy` Uniform check request for `agentId`, persistent Conversation owner, and ACP Session owner; existing attributions must not be overwritten by page selection, conflicting with each other Times `agent_owner_conflict`. No new agent request with a known owner must explicitly transmit `agentId`, otherwise it will be reported to `agent_identity_required`.

`normal`, `chat_only` is a clear ClawBot product mode, only the owner is missing can determine the following `clawbot-acp`; you cannot use them to rewrite the existing conversation of another agent. The new built-in SubAgent timed task is explicitly written to `clawbot-acp` by the product entry. History without verifiable attribution can still be viewed and managed, and default agents are not automatically rewritten.

| Host operation | Identity requirements |
| --- | --- |
| `agent/list` | Read-only catalogues; returns `agents`, `retiredAgentIds`, does not return `selectedAgentId` or entry `selected` |
| `status`、`disconnect` | Specify `agentId`, or provide `conversationId` / `sessionId` that can resolve the persistent owner |
| `initialize` | Connect-level handshake, specify `agentId`, do not rely on Conversation or Session hint to switch connections |
| `session/new`, `session/prompt` and other session operations | The new session specifies the agent; already have a session executed along the persistent owner, and the connection is created on demand by the same ACP runtime |
| `agent/select`、`connect` | Removed, not as a forward operation |

The identity of the machine Codex is `codex-acp`, and the identity of the PC Bridge is `codex-remote`. `remoteEnabled` only controls whether the remote connection is available and cannot be redirected to the remote of the local session. Configurations, model lists, and file requests must also address the owner.

The persistence change only removes the old `selected_profile_id` in `acp_agent_profiles`; not reading its value determines the runtime, and does not create an alternative global selection key. Existing Conversation/Session bindings and Room schemas are maintained in the original format. The page draft continues to use the existing Conversation target to save its own `agentId`, which is not the runtime default. Provider analysis, credentials, and long-term memory API/data do not change with this attribution adjustment.

## What must be handled by the Harness adapter?

These are external Harness deployment or protocol differences that should be placed in `AcpHarnessAdapter` or the corresponding official runtime metadata:

1. **MCP Injection method**Supported by Harness ACP `session/new`'s MCP When declaring, use a unified session-level `McpServer.Http`;When not supported, adapter turns the same local MCP endpoint into a startup environment variable. Do not copy a set of plug-ins for this purpose.
2. **Start configuration**: If Harness requires its own configuration file, environment variable, or model field, adapter is responsible for reading, synchronizing, checking, and writing back. Shared Provider is still the only source of credentials.
3. **Model and credential mapping**: Provider's `baseUrl`, API key, model ID may become different official variables or configuration formats, but model selection and Provider binding are still managed by the unified Agent configuration.
4. **ACP Output normalization**: When an official implementation returns ACP JSON without a display field, it is only disindeficient normalization of the adapter; A private event protocol cannot be built on Flutter.
5. **Installation and Health Check**:npm packets, native dependencies, health checks commands, and installation script paths belong to the runtime metadata/adapter, which is not part of the Harness ID branch of the foreground switching process.
6. **Terminal package identification**: Terminal package management reads only `terminalPackageId` of official runtime metadata, and does not guess the Harness name in the Manager.

## What doesn't need to be rewritten by each Harness?

The following is a unified compatibility layer that should not be copied unless the true protocol validation proves that there is a clear difference in a Harness:

- ACP `initialize`,`session/new`,`session/load`/`session/resume`,`session/list`,`session/prompt`,`session/update`,`session/cancel`,`session/close` and `session/delete` Life cycle (in accordance with the consultative capacity).
- Binding and recovery of `conversationId`, `sessionId`, `turnId`, `messageId`, `toolCallId`.
- Provider/model binding, `/models` authoritative parsing, and error semantics when bindings are missing.
- ACP Streaming events enter the rendering path of `AgentEventReducer` and chat UI.
- The startup, port, token, and stop life of the MCP server.
- ClawBotFlow/MCP Plug-in registration, installation, start-up, and Function Store; harness consumes only and does not own a second set of plug-in systems.
- Cancellation, timeout, disconnection, old session compatibility, and uniform error mapping.
- The official v1 semantics of `session/update` is session-scoped. It does not guarantee to carry `turnId`. Hosts can only associate this round with the reserved active prompt, not ask the Harness falsified protocol field, and cannot guess attribution by text snapshot.
- ACP's `user_message_chunk` must first be fully preserved to the shared event projection, and then merged by the Conversation history by `messageId` power; it cannot be discarded directly in the Harness adapter.
- Android The file system ACP hard-link is compatible with preload. It is a unified compatibility layer for all local ACP runtimes, not a protocol branch of some Harness.

## The current configuration matrix

| Harness | Adapter differences that must be retained | The Uniform Reuse Section | Need for independent configuration rewriting? |
| --- | --- | --- | --- |
| ClawBot | Use the built-in ACP connection; no need for an external managed npm package | Provider/Model, Session, Event, MCP/ Plug-in Boundaries | Maintain only your own official ACP boot entrance |
| Codex | Official `config.toml`, `auth.json`, model catalog; responses wire API | session, Provider Binding, Event, Cancellation, and Unification MCP | You need your own official configuration, but you don't need your own session/plug-in mechanism. |
| Claude Code | Official `settings.json`; `ANTHROPIC_*` Environment Variables and Model Mapping | ACP Life cycle, provider, events,MCP Statement | Need their own configuration; the original JSON content goes unified raw-config compatibility |
| OpenCode | Official `opencode.json` provider/model configuration; `OPENAI_*` Category: Environment variables | ACP Life cycle, provider, events,MCP Statement | Need their own configuration; sync only shared Provider/model |

The "need to rewrite" here only means translating the same shared Provider intent into the officially accepted configuration of the Harness, and does not mean re-aliventing the Agent, session, tool, or plug-in system.

## Removed run time

DeepSeek Harness no longer provides installation, upgrade, configuration, or web entry as a built-in agent. The DeepSeek model and API Provider are still supported by the shared Provider layer and are independent of the local Harness support range. The installation and acceptance documents of older versions retain only historical evidence and are not used as a current statement of support or operating guidelines.

The upgrade clears the old boot configuration and installation status, retaining the original Agent attribution and history of Conversation/Session. Retirement ID is rejected at the Unified Request Portal; Flutter and WebChat Display read-only prompts based on `retiredAgentIds` in the directory, and continuing to use other agents requires a new session.

The background cleanup reuse tube uninstall script and install the mutex lock, only handles the known global package in the existing Alpine/Ubuntu environment and the old starter that can be identified as belonging, and does not install the missing environment. `.dsh` Configuration, session, user plug-in, and shared Node/Python tool retention; the unknown or modified launcher is retained and the cleanup is not recorded. The installation cleanup code is used only for older versions of Migration and does not provide an entry point for recovering Harness.

## Review of the checklist

When adding or modifying Harness:

1. Does the main path still only use `AcpHarnessAdapters.forProfile(profile)`?
2. Do you write the difference as capability instead of judging the specific Harness ID in Manager/Flutter?
3. Do you reuse ACP session and `AgentEventReducer` without adding a private event stream?
4. Has the ClawBotFlow/MCP plug-in system been reused and no Harness-specific plug-in installer was created?
5. Does the provider and model still come from the agent's shared bindings instead of silently restoring the old default model?
6. Configure read/write, install, MCP transport and protocol normalization whether there is a single-focus test?
7. After switching Harness, do you verify the first round, the second round, cancels, reconnects, and cuts back to ClawBot?

## Verify the command

```bash
./gradlew --no-daemon --no-parallel \
  :app:testDevelopStandardDebugUnitTest \
  --tests 'com.clawbot.ai.agent.runtime.AgentRuntimeMcpTest' \
  --tests 'com.clawbot.ai.agent.runtime.AgentRuntimeProtocolPayloadTest' \
  --tests 'com.clawbot.ai.agent.runtime.AgentConfigAdaptersTest' \
  --tests 'com.clawbot.ai.agent.ManagedAcpAdapterPreparationTest'

./gradlew --no-daemon --no-parallel \
  :app:assembleDevelopStandardDebug \
  -Ptarget=lib/main_standard.dart
```
