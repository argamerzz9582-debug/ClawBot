# ACP Runtime Custom logic and configuration commedial audit

> **Historical Archive (2026-09-05)**: Below is the audit snapshot before the modification, where the problems and recommendations do not represent that the current code is still the same. Reservation of the original for traceability; the current implementation and regression records are shown in [Latest Review Records](acp-runtime-minimal-refactoring-conclusions.md), and the scope of delivery of this branch is [0.6.1 PR summary](pr-0.6.1-acp-ux.md).

> Date of audit: 2026-09-04
>
> Audit scope: `app/`, `ui/`, `baselib/` in the Agent/ACP/Harness/Provider/ tool/session configuration related implementation
>
> Nature of audit: read-only audit documents; this round does not delete, does not rewrite, does not move business code.
>
> Current work tree: `codex/release-0.6.1`, the working tree has not submitted changes; this document does not consider these changes to be completed.

## 1. Conclusions of the audit

The current version has completed a part of the important convergence: model wheel number, complete token limit, context recovery wheel number, tool result truncation configuration, file tool default limit, etc., no longer as `AgentRuntimeSettings` unified injection agent main loop; harness also has an asset directory and a configuration converter for each Harness.

But the "custom logic" is not clean. The remaining content is not mainly one configuration, but five types of implementations of different natures are mixed together:

1. ACP Required host life cycle and identity attribution logic.
2. The Provider/Model protocol is compatible with logic.
3. Harness installation, probing, configuration file conversion logic.
4. Our own product strategy, resource cap, display compression, retry, and security strategy.
5. There is already a separate remote Codex, web entry, old events, and UI special judgment chains.

Therefore, it is not possible to simply synthesize all the configuration into a JSON, nor can all the Kotlin code be deleted. The correct direction is:

> Split according to the life cycle attribution, and then unify the configuration under the same attribution; official ACP is responsible for the agent lifecycle, Provider is responsible for the model request contract, Harness is responsible for its own installation and configuration conversion, and the product tool is responsible for its own domain status.

The most important priority at present is not to move a constant, but to:

- Delete or isolate the second set of life cycles of remote Codex.
- Delete or isolate private `acp/presentation` presentation protocol and UI retry inference.
- Eliminates the duplication of the Harness installation/exploration/path between `EnvironmentSetupLogic`, `AgentRuntimeManager`, the Harness constant, and JSON.
- Compression of session history, truncation of tool results, browser risk control, sub-agent whitelist and other product policies from ACP Stripped in the main chain.
- Form a version, type, verification, audited Agent configuration model; but do not put providers, task scheduling, browsers, memories, media and other different fields into it.

## 2. top to bottom judgment model

The long-term rule states that all agent work must start with the following single life cycle:

```text
Conversation
  └── ACP Session
        └── Turn
              └── Item
                    ├── assistant message
                    ├── tool call / tool result
                    ├── approval / input request
                    └── official update / terminal result
```

Each code answers four questions first:

| The Problem | Judgement criteria |
|---|---|
| What identity does it belong to? | `conversationId`, `sessionId`, `turnId`, `messageId`, `toolCallId` must be clear. |
| What life cycle does it belong to? | Only the existing owner can be extended, and no other `turn/*`, callback bus, Reducer or retry state machine can be built. |
| Is it a protocol requirement, transmission necessary, or a product strategy? | The protocol/transmission is reserved; the product strategy cannot be disguised as ACP status. |
| Who owns its configuration? | Catalog, Provider, Harness, Conversation, Tool domain, and Task domain are each responsible for not building a universal configuration bucket. |

### 2.1 Allows the thinnest custom boundaries to be retained

- The official ACP payload is compatible with the unified model internally.
- The official profile converter for each Harness.
- Provider wire API requests/responses are appropriate.
- Host implementation details such as Android processes, permissions, file systems, and Room.
- The old data migrates once and immediately enters the same canonical reducer.

### 2.2 The logic that should be deleted or sunken by default

- Locally decide when the agent will complete, fail, try again, or continue.
- Number of local model rounds, number of tool calls, number of context recovery.
- Use time silence to infer that the agent turn is complete.
- Use UI snapshot, text change, delay, or coordinate to guess attribution of turn.
- Modify the content of the ACP durable item in order to "show good".
- Repeat installation, probing, path, and Provider fallback at multiple levels.
- Think of a remote Codex or a particular event of a vendor as a generic ACP life cycle.

## 3. full list: session and ACP life cycle

### 3.1 canonical owner to be retained

| Location | The existing logic | Nature | Conclusions |
|---|---|---|---|
| `app/src/main/java/com/clawbot/ai/agent/runtime/LocalAcpRuntime.kt` | Maintenance `sessionId`, host prompt reservation, turn attribution, session/update association, cancellation/closure, and process lifecycle | ACP Host-essential logic | retained. It is not a second agent life cycle, but rather a avoids the attribution competition when parallel requests and no wire `turnId`. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/AgentRuntimeManager.kt` | Select conversation/session/selected agent, register activity turn, handle session/prompt, session/load/resume/list/close/delete, etc. | canonical runtime owner | Keep and continue to lose weight. You must not let UI, remote branch, or Harness do the same state transfer yourself. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/AgentSessionBindingRepository.kt` | `conversationId ↔ thread/session` persistent binding to prevent the session from being mistakenly transferred to another conversation | Identity and persistence | retained. It belongs to the Conversation/Session relationship, not the business strategy. |
| `ui/lib/services/agent_event_reducer.dart` | Unique event sorting, merging, deweighting, stale event isolation, historical projection | canonical projection | retained. Any new event can only enter here. |
| `ui/lib/services/chat_conversation_runtime_coordinator.dart` | conversation Switching, Activity session/turn Select, Run Snapshot Synchronization | UI runtime coordinator | Reservation, but may not continue to join the provider or vendor special judgment. |
| `app/src/main/java/com/clawbot/ai/agent/AgentConversationHistoryRepository.kt` | Room Historical writing, paging and compatible mode queries | durable history owner | Reservation; the paging implementation details cannot be deleted by mistake as "agent restriction." |

These components are implemented together with `Conversation → ACP Session → Turn → Item`, not the model's "wheel limit". Deleting them causes duplicate messages, late event writing to an error conversation, unmisalable, and history loss.

### 3.2 must be retained but can only remain in the logic of the compatible boundary

| Location | The existing logic | The Problem | Processing recommendations |
|---|---|---|---|
| `app/src/main/java/com/clawbot/ai/agent/runtime/AcpLegacyCompatibilityAdapter.kt` | Old requests such as `thread/start`, `thread/resume`, `thread/read`, `thread/list`, `thread/archive`, `turn/start` and other old requests mapped to canonical ACP | Old clients may still be called | Reserved as a unique legacy boundary; new businesses are prohibited from calling old interfaces directly. |
| `ui/lib/services/agent_event_reducer.dart` in `AcpLegacyEventAdapter` | Old `AgentStreamEvent`, dotted event name, and old fields mapped to ACP update | It is a compatibility layer, not a new protocol. | Retention of the relocation period; source of record; no new legacy event types are allowed. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/AcpPromptInputCompatibilityAdapter.kt` | Old prompt/input Shapes one to the official `session/prompt` | Input Compatibility | The final output must immediately enter the same prompt owner. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/AcpSessionCompatibility.kt` | Old session form, ClawBot alias, historical mode | Data migration | One-time migration should be retained and new acts should not continue. |
| `baselib/.../AgentConversationHistoryRepository.kt` in the `agent/codex/normal/acp/coding` mode candidate | Historical data compatible queries | Old data reading | Reservation to migration completed; the new conversation is written only in canonical mode. |

### 3.3 Second life cycle should be deleted or replaced

| Location | The existing logic | Why the problem | Recommendations |
|---|---|---|---|
| `ui/lib/features/home/pages/chat/chat_page_remote_codex.dart` | Cyclic `Timer` calls `thread/read`, inferring whether the remote turn is still running based on content changes, trace period, and active hint | By snapshot and time guess lifecycle; formation of activity determinations other than ACP | P0.Remote Codex either implements as true ACP transport/session or the entire function is deleted; can't continue by UI guess. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/RemoteCodexAppServerSession.kt` | Remote Codex app-server independent workspace, initialization, prompt, cancellation, and request timeout | Forming a second runtime with Local ACP | P0.If the product no longer requires remote Codex, the entire group is deleted; if retained, the isolation is clear `RemoteCodexTransportAdapter` and cannot be entered into the generic Manager. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/RemoteCodexBridgeConnection.kt` | bridge websocket/HTTP communication, start and cancel | Independent transmission chain | Ibid. You can't let UI directly perceive the bridge snapshot. |
| `ui/lib/features/home/pages/chat/adapters/remote_codex_*` | Remote thread, snapshot, content, history, turn identity parsing | Remote private data model and reducer | The same remote function is grouped and not repaired separately. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/AgentRuntimeManager.kt` | `DEFAULT_CODEX_THREAD_SOURCE_KINDS`, Codex envelope, thread item, general resolution of remote status | The vendor agreement leaked to the general runtime | Move to the remote Codex adapter; the remote function is deleted when deleted. |
| `ui/lib/features/home/pages/chat/chat_page_user_message_actions.dart`、`chat_page_conversation_flow.dart` | UI Manual retry, continue, `agentRetrying` metadata and re-issue path | Possible Repeating A logical turn or Repeat Side Effects Tool | P0/P1.Retry can only be performed by a transport owner before the visible output. The user must manually retry to create a new clear turn, not disguised as the internal recovery of the same turn. |

### 3.4 Private display protocol and reducer extension

| Location | The existing logic | Nature | Recommendations |
|---|---|---|---|
| `ui/lib/services/acp_extension_registry.dart` | `comclawbotaiagent`, `clawbotagent`, `acppresentation` namespace, and usage/reasoning/tool/artifact/compaction/retry/media alias | Private presentation | P0/P1.The official ACP `_meta` or MCP/plugin capability can be expressed, and the official field is changed; what cannot be expressed is placed in a clear provider adapter, which is prohibited from becoming a general-purpose life-scap. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/ClawBotAcpConnection.kt` | Custom display events such as `acpPresentationMeta`, retry/reasoning/card and so on | Vendor/built-in Agent specialization | Retain the official ACP item/update projection; delete the path that says "Second event for UI convenience". |
| `ui/lib/services/agent_event_reducer.dart` | Private presentation fields such as `agentRetryCount`, `agentMaxRetries`, `agentRetryDelayMs`, `agentRetryReason`, etc. | Expose the product strategy to the ACP status | Delete or only convert within the adapter; UI only shows the official update/error/cancel status. |

## 4. Full list: Model request and provider logic

### 4.1 can be retained, but must be owned by the Provider

| Location | The existing logic | Conclusions |
|---|---|---|
| `baselib/src/main/java/com/clawbot/ai/baselib/llm/ModelProviderConfigStore.kt` | Provider profile, base URL, wire API, headers, revision, Official profile seed, Old configuration migration | Retain a provider metadata owner; you cannot mix with the ACP Agent profile as an object. |
| `baselib/.../ModelProviderSecretStore.kt` | API key/custom header Keystore encrypted storage | Reservation; all tokens must be in the encrypted secret store and must not fall back to the normal SharedPreferences/MMKV. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/AgentDispatchConfiguration.kt` | `scene.dispatch.model` Provider/profile/model resolution | Reserved as Provider Resolution Owner; the agent manager is prohibited from copying another model fallback. |
| `app/src/main/java/com/clawbot/ai/agent/AgentProviderRequestPolicy.kt` | Wire API, tool choice, reasoning, image input and other request contracts are compatible | Reservation, but naming and boundaries should be explicitly provider request adapter, not interpreted as ACP session policy. |
| `app/src/main/java/com/clawbot/ai/agent/AgentLlmClient.kt` | OpenAI/Anthropic/Responses and other wire requests, stream resolution, 401 platform token refresh, transmission retry before output | Retain the necessary Provider transport logic; try your owner here. |

### 4.2 is still our strategy and cannot continue to be hidden in the Provider general layer.

| Location | The existing logic | Conclusions |
|---|---|---|
| `AgentLlmClient.kt` | Provider to change parameters after rejecting thinking, removing images after rejecting image, switching candidate models when the model is not supported, reasoning leaks, and replace variant | These are compatibility strategies, not ACP; each fallback should have a provider capability basis. If the official SDK/Provider is responsible, the local fallback should be removed. |
| `AgentLlmClient.kt`、`AgentTurnTimingPolicy.kt` | `PROVIDER_STREAM_IDLE_TIMEOUT_MS = 90_000` and idle watchdog | It's not Agent turn that completes the decision, but it's still a host watchdog. Should sink to the Provider transport or set to a clear transport capability; it cannot be called ACP timeout. |
| `AgentLlmStreamAccumulator.kt` | `<think>` Tag recognition, reasoning leak detection, first segment buffer 900 characters/6 chunks, log preview 500 | Supplier output compatibility and display optimization; it is not a general ACP. You should split the Provider adapter by deleting the judgment that has been repeated with the official stream. |
| `AgentConversationContextCompactor.kt` | ClawBot internal context compression and user explicit `/compact` | 2026-09-06 According to the user's requirements of local recovery capacity judgment, reserved margin and automatic compression of each round. It belongs to the contextual management of ClawBot's existing prompt, does not create ACP turn, does not replay the request; external Harness still manages its own context. |
| `AgentOrchestrator.kt` | Provider overflow ends the current prompt directly; truncated tool call Return error | No longer recognize overflows after replacing history or retry, and there is no longer any progress without fingerprints. Reserved tool-call pairings must not replay side effects. |

### 4.3Currently clearly present risk

1. Provider fallback changes the content of the request, but UI may see only the same logical turn. This must be maintained in the transport detail, without triggering the user's visible turn/retry again.
2. `AgentOrchestrator` still recognizes `length` and automatically appends context/continuation messages; this is not a "16-round cap," but it is still the logic of the host's decision of model behavior that needs to be reviewed separately.
3. `AgentRuntimeErrorSupport.kt` Unify some errors into retryable; it must be confirmed that the same side effect turn will not be re-inscited by UI.

## 5. Full list: Harmons, installation, probing and converters

### 5.1 The right direction: Catalog + one converter for each Harness

| Location | The existing logic | Conclusions |
|---|---|---|
| `app/src/main/assets/acp/agents.json` | Agent id/name/command/arguments, discovery command, npm package, installation command, health command, configuration adapter id, capability declaration, preparation revision | Reserved as a declarative catalog; this is the basis for removing the Kotlin vendor branch. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/AcpAgentCatalog.kt` | Read, Version Validation, Repeat ID Check, and Resolve Runtime Descriptor | Reserved as a catalog interpreter; don't join the lifecycle branch here. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/AcpHarnessConfigAdapters.kt` | Configuration read and write conversion of DeepSeek/Codex/Claude/Kimi/OpenCode | retained. The user has confirmed that "each Harness set of configuration converters"; the converter itself cannot be removed. |
| `app/src/main/java/com/clawbot/ai/agent/runtime/AcpHarnessAdapters.kt` | Each Harness of capability seam, `forConfigAdapterId` | Reservation; eventually, all callers should parse according to the catalog descriptor and no longer look up by hard-coded agent id. |

### 5.2 Repeated implementation, priority merger

| Location | Repeated content | Processing |
|---|---|---|
| `com/ai/assistance/operit/terminal/setup/EnvironmentSetupLogic.kt` | packageDefinitions,NPM agent package ids,DeepSeek check/version/health Command, installation dependency classification | P0.Retain only the general terminal package management; harness content is all generated by the runtime descriptor of `agents.json`. |
| `AgentRuntimeManager.kt` | Codex/Claude/OpenCode id, configuration file path, markers, managed probe/install timeout, config file size | P0.The path/command/preparation information comes from the catalog; the Manager only calls the unified preparation service. |
| `AcpAgentProfileStore.kt` | ClawBot/Codex/Kimi/DeepSeek id, DeepSeek Cordis path, Default Agent id | P1.The default id, alias, and path are read from catalog/migration map. Only keep the old alias migration. |
| `KimiCodeRuntime.kt` | Kimi Packages, home, commands, health checks, and environmental variables | P1.Install the information and release the catalog; the Provider environment map is left in the Kimi converter. |
| `AcpHarnessAdapters.kt` | DeepSeek config home, settings path, ACP fs compat script, reasoning/permission mode Collection | P1.Paths and scripts can be provided by catalog asset; reasoning/permission can only come from the official capability negotiation. |
| `plugin/official/agentweb/AgentWebRuntimeModels.kt` | Kimi/DeepSeek Web command、session id、readiness timeout、DeepSeek private patch path | P1.If the Web surface has been removed by a long-term rule, the entire group is removed. If you still want to support it, as a separate capability plugin, you cannot enter the ACP Agent lifecycle. |

### 5.3 Harness The hardcoded directory still exists

- DeepSeek：`/root/.dsh/clawbot-acp`、`dsh-acp-android`、Cordis plugin bundle、node-pty/build prerequisites、filesystem compatibility script。
- Kimi：Node >= 22.19、`KIMI_CODE_NO_AUTO_UPDATE`、`KIMI_DISABLE_TELEMETRY`、Kimi provider host/reasoning values。
- Claude: `claude-agent-acp`, Anthropic adapter package, and settings path.
- Codex:`codex-acp`, Codex config/auth/model catalog file and fixed catalog metadata.
- OpenCode:`opencode acp`, Linux ARM64 musl fallback, symlink installation process.

These things do not have to be "turned into user configuration". The correct classification is:

- Installation/discovery/path/official package: catalog.
- Official profile format: The Harness converter.
- Provider endpoint/model/key：Provider store + provider adapter。
- Session/turn: canonical ACP runtime.

## 6. Full list: Agent main loop, tools, and resource strategies

### 6.1 The policy that has been deleted, confirming that it should not be restored

The following policy comes from `2f197281f`(2026-08-30), which is then removed from the current working tree:

- 16 wheel stops for `maxModelRounds = 16` and `AgentOrchestrator`.
- The Agent of `maxCompletionTokens = 16384` is injected by default.
- `maxContextOverflowRecoveryRounds`。
- `maxLengthContinuationRounds`。
- `maxMissingToolCallRecoveryRounds`。
- `maxToolResultChars` and the local tool-result compaction parameter.
- `maxVlmSteps`、`maxVlmRejectedRetries`。
- Agent runtime settings such as `fileReadMaxChars`, `fileListMaxDepth`, `browserMaxTabs`, etc.
- Forced injection for 30 seconds when terminal timeout is omitted.
- `AgentToolVisibilitySelector`, skill frontmatter `tool-routing` and its constant tool directory to select paths.
- Direct Agent's `file_read -> read`, `terminal_execute -> bash` and other model tools alias and description rewrite.
- Sub-agent Old unified blacklist and budget is not restored; 2026-09-06 has been restored to the full-time role tool permission view and passes the parent ACP approval entry. Security permissions cannot be removed together as a running budget.
- Model instructions for "active dispatch" in the `subagent_dispatch` schema; distribution now occurs only when the user explicitly requests it.

These are really our own operating strategies, not ACP limitations. The official ACP defines prompt turn, tool call, update, and cancellation, but does not require the host to set 16 rounds, tool character number, or model to complete the token upper limit. See also [Prompt Turn](https://agentclientprotocol.com/protocol/v1/prompt-turn), [Tool Calls](https://agentclientprotocol.com/protocol/v1/tool-calls), [Request Cancellation](https://agentclientprotocol.com/rfds/request-cancellation).

### 6.2 The main loop strategy that still exists

| Location | Logic | Nature | Recommendations |
|---|---|---|---|
| `AgentOrchestrator.kt` | Provider context overflow | Official/Provider Final State Error | No longer automatic compact or retry; retain the original history and end the current prompt. |
| `AgentOrchestrator.kt` | Automatically add a continuation message after `length` | Local Behavioral Strategy | Need to delete or change to Provider/ACP explicit continuation; at least there can be no hidden wheel count. |
| `AgentOrchestrator.kt` | Truncated tool call does not execute, write tool error and re-issend to the model | Protocol Consistency + Local Recovery | If the official ACP/Provider has been given a complete/incomplete state, give priority to the official results; when retaining, it must be proved that there are no replay side effects. |
| `AgentOrchestrator.kt` | The skill completion pending requires the completion tool again | Product-Level Skill Strategy | It is not ACP; it is recommended to move into the skill runtime and let the skill explicitly declare the completion contract. |
| `AgentToolConcurrencyPolicy.kt` | The file/query/memory/skills read-only tool is parallel; terminal/permissions/write operation serial; browser only get_text/screenshot can be parallelized | Our own concomitant strategy. | All tools should not be determined by static whitelist; change to the `concurrency`/side-effect declaration of tool capability, or managed by the official MCP/tool server. |
| `SubagentToolHandler.kt`、`SubagentDispatcher.kt` | An explicit concurrency or this task number; semaphore | Execution of request parameters | The default 2 and 1–6 limits have been removed. The parallelity is equal to the number of tasks at the time of omiting; reject only non-positive parameters. |
| `SubagentProfile.kt` | Optional task prompt for general/explorer/memory-curator/planner | Product tips | 2026-09-06 fix: Universal role inherits the parent directory; full-time roles implement permissions through the parent directory view of the existing parameter check entry and do not restore the round/Token budget. |
| `AgentConversationModePolicy.kt` | `normal`,`agent`,`subagent`,`chat_only`;Only chat_only is an empty tool directory | The product model selected by the user | Agent-capable mode is no longer a filter tool by the mode name. The ability is expressed entirely by the active harness catalog. |

### 6.3 The default value/upper limit that still exists in the schema input

`app/src/main/java/com/clawbot/ai/agent/AgentToolDefinitions.kt` still needs to clean up the following model-visible policies separately:

- `context_apps_query`'s `limit` is an optional hint; when omitted, the runtime returns the full query result without a static host limit.
- Up to 3 tabs in the browser tool description.
- The `maxDepth` and `limit` of the file list are optional prompts. There is no host static depth or entry limit when omitted.
- The skills list defaults to 50, range 1–200.
- subagent concurrency is an optional request parameter. Use this task number when omitted, without a host limit.
- Image generation Defaults `gpt-image-2`, png/webp/jpeg enumation, and default quality/size.

Even if the Kotlin runtime no longer reads the old `AgentRuntimeSettings`, the schema default still affects the model decision. If the goal is "not for us to specify Agent policies," these values must be changed to optional, determined by the execution environment or the official tool server; real IPCs, heaps, file systems, and network security boundaries cannot be simply removed.

## 7. Full list: history, presentation, storage and compression

### 7.1 Session history compression is the largest hidden policy package at present

`app/src/main/java/com/clawbot/ai/agent/AgentConversationHistorySupport.kt` The current set definition:

- tool summary 240 characters, preview 800, terminal 1200.
- display inline 600、tool JSON 2 KiB、terminal/thinking 8 KiB、card JSON 64 KiB。
- The display list is 8.
- storage entry payload 32 KiB、summary 2 KiB、tool JSON 4 KiB、tool terminal 8 KiB、message text 24 KiB。
- Inject JSON, reasoning, tool event, card, and attachment for trim, head/tail compact, and `_omittedItems`.

This is not ACP Officially limited, it's our own "history can be displayed/storeable" strategy. It changes the content of the durable history, which may cause:

- Agent Recovery does not result in a complete tool.
- The history seen by the user is not equal to the ACP item.
- The same payload is truncated several times in the runtime, history, and UI.
- Large tool output is not re-acquired after being treated as a summary.

The final model of the proposal:

```text
Original ACP item / artifact
        ├── durable storage: retain the full reference or complete content
        ├── UI projection: paginate/collapse as needed for the screen
        └── Agent prompt: select content by Provider context capability
```

Therefore, `AgentConversationHistorySupport` should not continue to bear the three sets of display, storage, and prompt strategies. It should be broken down into history codec, artifact reference, and UI projection. If the underlying Room/IPC really needs to be limited, it should be clearly responsible for the bottom transport/storage, and the original text cannot be silently lost.

### 7.2 Other history/results tuncated

| Location | Logic | Conclusions |
|---|---|---|
| `AgentEventAdapter.kt` | `compactToolResultContent(maxChars)` head/tail compression | Repeat with history support; delete the generic truncation and change it to artifact/reference. |
| `agent/tool/handlers/SharedHelper.kt` | Universal text and terminal tail truncated, error preview 120 characters | Repeated tactics; merge into the unique projection layer or delete. |
| `BrowserUseEngine.kt` | JS returns text 4,000, array 10/20 items, content 4,000, find elements 60 | Browser tools their own output projection; you should not get into the agent history. The browser server/artifact storage tube. |
| `WorkspaceMemoryService.kt` | memory summary 120/140, embedding input 8,000, error 320, results items 220, etc. | Memory strategy cannot pretend to be ACP. Change the memory service to manage the capability of your own schema/Provider. |
| `SelfImprovingSkillFailureHook.kt` | error field 2,000, guitar 1,200, error entries 80, etc. | skill self-diagnosis log strategy; move out of the ACP runtime, which can be retained in the skill domain. |

## 8. Full list: files, attachments, images and browsers

### 8.1 Documentation and attachments

| Location | Logic | Conclusions |
|---|---|---|
| `AgentWorkspaceAttachmentSupport.kt` | Single file 20 MiB, single-wheel 8, batch 64 MiB, read pre-check size | This is the host heap/IPC/network resource boundary, not the ACP semantics. It cannot be removed directly for the purpose of "no ceiling"; it should sink to the upload/annex transport, using a streaming file reference. |
| `AgentImageAttachmentSupport.kt` | model scale 0.75/quality 92，preview scale 0.35/quality 80 | Image transmission/preview strategy; leave it to Provider/media capability, which cannot be decided in the lifecycle agent. |
| `FileToolHandler.kt` | Now most of maxChars/maxDepth/limit is explicitly provided by the call parameter, and no longer injects the old runtime default when omitted | the right direction; you still need to check whether the tool schema defaults and the underlying output are repeated. |
| `AgentWorkspaceManager.kt` | `/workspace`, `clawbot://`, attachments/offloads/browser/skills/memory and other directories | This is the host workspace contract and should not be removed. The path belongs to the workspace provider, not the agent user configuration. |

### 8.2 Browser Customization

| Location | Logic | Conclusions |
|---|---|---|
| `BrowserUseEngine.kt` | Android WebView tab/session, navigation, click, input, screenshot, download, userscript, desktop UA, viewport, settle delay, output preview | The large self-developed browser runtime. Priority migration to the official browser/MCP tool; do not separate and remove before migration. |
| `BrowserRiskControl.kt` | Google/Bing/DDG/Yahoo/Baidu/Yandex/Ecosia/Brave/Sogou host list; 550/180/260/140/320ms throttle;429/403/Captcha/Cloudflare detection; stop the automatic retry. | It is clear that it is our own anti-abuse/risk-control, not ACP. If the product is not required, P1 is deleted; if required, become a security module independent and not configured as an Agent. |
| `BrowserHostStore.kt` | bookmarks/history/downloads/userscripts/desktop mode, up to 500 pieces in history | State of the browser; move to the Browser Store. 500 is a storage retention policy, not an agent limit. |
| `AgentWebRuntimeModels.kt`/`AgentWebRuntimeManager.kt` | Kimi/DeepSeek Web server launch、snapshot、open browser | Long-term rules have been removed from the standalone external App/WebView launcher/desktop shortcut/window bridge; it is important to confirm that this set of plugins is still a necessary capability. If not, the entire group is deleted; it cannot continue to expand. |

## 9. Full list: memory, skills, scheduling, and domain tools

These are not ACP runtime configurations and cannot be merged with the Agent profile. But there are still custom policies.

| Area | Location | Existing Custom Logic | Processing recommendations |
|---|---|---|---|
| Memory | `WorkspaceMemoryService.kt`、`MemoryToolHandler.kt`、`MemoryIndex.kt`、`PlatformEmbeddingGateway.kt` | embedding/rollup switch; rollup up to 8 candidates at a time; the memory query of `limit` is optional and does not have a host static upper limit when omitted; embedding input 8,000,vector 8,192,response 2 MiB;Automatic night rollup | Retain the memory function but be independent; the configuration is attributed to the provider resolution of typed `MemoryConfig`, and the provider of embedding/rollup to the provider. Do not put it on the ACP agent profile. |
| Skills | `AgentSkillRuntime.kt` | builtin/official/user Three sources; GitHub/CNB Fixed storage; the registry file; retired `hatch-pet`; skill id regex;Installation/Delete Status | The skills directory should be an external/asset catalog; the fixed repository URL should not be scattered Kotlin. The skill life cycle is not equal to ACP turn. |
| Skills from diagnosis | `SelfImprovingSkillFailureHook.kt` | Automatically write `ERRORS.md`, failure summaries, boot, and historical entry limits | If long-term rules allow self-improvement, remain as skill domain. Move out of the agent main loop and don't let it change the ACP completion state. |
| Sub-agent | `SubagentProfile.kt`、`SubagentDispatcher.kt`、`SubagentToolHandler.kt` | Fixed persona/profile; concurrent is determined by the request parameter or the number of tasks | The common role inherits the parent directory, and the full-time role retains the scope of the authority corresponding to the responsibilities; reuse the original tool parameter check and parent ACP approval portal, do not add a business life cycle or operating budget. |
| Planned Missions | `WorkspaceScheduledTaskScheduler.kt` | Native SharedPreferences and FlutterSharedPreferences dual-write/migration; scheduled task mode; time parsing and fallback | Combine into a task scheduler store; do not merge into ACP config. The task is triggered and then canonical conversation/turn is created. |
| Mission life cycle | `TaskRuntimeSettings.kt`、`TaskRuntime.kt` | foreground service lease, wake-up lock, sleep-proof, complete notification, active task count | Android The logic of the life cycle; not as an agent turn; task domain storage can be unified, but not deleted as "Agent limit". |
| alarm clock | `AgentAlarmToolService.kt` | MMKV sound/accurate alarm record; 5 minutes of pre-reminding; snooze defaults to 5 minutes | Area of conduct; move into the Alarm store and cannot be mixed with the ACP profile. |
| Calendar | `AgentCalendarToolService.kt` | List default 50, up to 200 | API pagination strategy; by Calendar service/backend tube. |
| Music | `AgentMusicToolService.kt`、`AgentMusicPlaybackService.kt` | Play status, backend, MediaSession, notification channel/id | Android media lifecycle;Retained and independent. |
| Image generation | `ImageGenerationToolHandler.kt`、`app/build.gradle.kts` | bundled provider, fixed gateway, `gpt-image-2`, 20/32 MiB, prompt 64 KiB, endpoint suffix | Provider/tool Configuration is repeated. Move to Provider catalog + encrypted secret + image capability tool; A fixed gateway should not exist either of the BuildConfig and the handler. |

## 10. configuration in the end can not move together

### 10.1 Part that should be merged: ACP Agent Configuration

It is recommended to form a clear `AcpAgentConfiguration` field, but not a universal JSON:

```text
AcpAgentCatalog (read-only, supplied by app/plugins)
  ├── identity: id/name/aliases/retired
  ├── launch: command/args/discovery
  ├── preparation: packages/install/health/revision
  ├── configAdapterId
  ├── capabilities
  └── embedded/sharedProvider

AcpAgentProfileOverride (user-editable)
  ├── enabled/displayName
  ├── launch overrides (only fields declared by the catalog)
  ├── providerProfileId/model binding
  ├── reasoning/permission selection (must pass capability validation)
  └── schemaVersion/revision/updatedAt

AcpAgentRuntimeState (runtime)
  ├── sessionId
  ├── conversation bindings
  ├── health/probe result
  └── preparation status

AcpAgentConfigAudit (audit)
  ├── revision
  ├── actor/source
  ├── before/after snapshot
  └── timestamp
```

These four parts can be read and written by a `AcpAgentConfigurationRepository`, but the internals still need to distinguish between catalog, user override, runtime state, and audit. Currently `AcpAgentProfileStore` Put the profile, selected id, session binding, conversation binding, and health in a normal one. `SharedPreferences` JSON The bucket, configuration audit is in the second encrypted prefs file; this is where the owner and typed schema need to be unified.

### 10.2 Part that should not be merged

| Configuration/state | Reasons why you can't be merged into the ACP Agent configuration |
|---|---|
| Provider profile/secret | Providers decide that the model requests the contract; the secret must be encrypted independently. |
| Conversation history | durable user-visible source of truth, not profile setting. |
| session/turn runtime state | Short life cycle, concurrent changes, can not be sustained when the user configuration. |
| Browser bookmarks/history/downloads | State of the browser domain. |
| Memory embedding/rollup | Memory and Provider Capability. |
| Task foreground/wake-lock/notification | Android The mission life cycle. |
| Alarm/calendar/music | System API state in their respective fields. |
| Build profile | The package/plug-in selection at the time of build should not be read through the Agent runtime. |
| Plugin catalog | The MCP/plugin capability directory is not equal to the Harness profile. |

### 10.3Recommended storage layer

The goal is not to "turn everything into a database" but to eliminate multiple truths in the same field:

- ACP Agent config: a typed versioned repository. metadata/override is available with DataStore/Room, secret with Android Keystore-backed encrypted store.
- Provider: One metadata repository + One encrypted secret repository; MMKV plaintext legacy key.
- Conversation/ACP item:Room + artifact reference;Do not copy the full item to MMKV/SharedPreferences.
- Task/Browser/Memory/Alarm/Calendar/Media: Each one of the domain owner.
- Flutter: Only call native/domain service, do not read and write directly `FlutterSharedPreferences` as another business truth.

## 11. build profile and BuildConfig

`app/build.gradle.kts` currently maintains at the same time:

- `CLAWBOT_PROFILE=main/investor`。
- `develop/production` flavor。
- `IMAGE_BASE_URL/IMAGE_MODEL/IMAGE_API_KEY`。
- LLMTHU base/model/key。
- plugin catalog filtering。
- packaged ClawBotFlow fallback。

The judgment is as follows:

1. `develop/production` is the Android publishing environment, reserved in Gradle.
2. `main/investor` currently mainly determines the plug-in asset filtering, which can be reserved as build packaging profile.
3. The Image provider's URL/model/API key should not continue to exist simultaneously with Gradle BuildConfig and `ImageGenerationToolHandler`. It should enter the Provider/tool catalog. The API key should not enter BuildConfig.
4. The build profile should not enter `AgentRuntimeManager` or `AgentOrchestrator`, nor should it change the ACP lifecycle.
5. Whether the plugin is available should be determined by the generated plugin catalog/capability, rather than the Agent code writing `if (profile == investor)`.

## 12. recommended deletion order, but this round does not execute

### P0: First deal with the second life cycle and obvious duplication

1. Freeze the new feature of remote Codex; decide to delete the entire group or isolate it into a transport adapter.
2. Delete the logic of UI to infer the activity turn based on snapshot/time.
3. Unify the Harness installation/exploration/path read of `EnvironmentSetupLogic`, `AgentRuntimeManager` to the catalog preparation service.
4. Move the remote Codex envelope/thread parser out of the generic manager.
5. Review the private presentation/retry field and stop adding.

### P1: Remove the hidden agent strategy

1. Split/Remove `AgentConversationHistorySupport`'s storage/display/tool Multiple truncated.
2. Delete the repeated tool result truncation of `AgentEventAdapter`, `SharedHelper`.
3. The context overflow of `AgentOrchestrator` has been removed for automatic recovery. Continue to review whether the remaining tool-call pairing behavior will replay the side effects.
4. Change static `AgentToolConcurrencyPolicy` to capability-driven.
5. Disable subagent concurrency, fixed profiles, and tools with explicit capability/permission; it is not removed directly until the user has confirmed the secure boundary.
6. Change the default limit to optional/environment-owned for the model in AgentToolDefinitions.

### P2: Clean up configuration and domain duplication

1. Create typed/versioned `AcpAgentConfigurationRepository`.
2. Merge the regular prefs of the Agent profile with the owner of the encryption audit/snapshot and retain the secret independent encryption.
3. Delete the plaintext auth token in `CodexRemoteBridgeConfigStore` common SharedPreferences, or delete with the remote function.
4. Unified image provider's BuildConfig/handler/provider store.
5. Combine Flutter/native scheduled task.
6. Establish a clear relationship between the Prompt/SOUL configuration and the Agent profile; remove the product policy that is not ACP in the default SOUL, or mark it as a system prompt configuration that the user can change.

## 13. the acceptance conditions that must be passed before deletion

Each candidate delete item must be verified from the following link, rather than just looking at the compilation:

1. request admission: The request is not entered by the unique runtime owner.
2. session selection: Whether to select the correct `conversationId/sessionId`.
3. prompt reservation: Whether a user sends only one logical `turnId`.
4. Update projection: Whether the official update passes through only one reducer.
5. tool/approval:tool call, permission/input request can still be closed loop.
6. completion/error/cancel: Ends only by the official ACP response/error/cancellation.
7. history commit: User message and ACP item are complete, power and other places write to Room.
8. reconnect/late event: The late event of the old session cannot contaminate the new conversation.
9. conversation switch: You can't write the snapshot of the old turn to the new target after switching.
10. provider fallback: can be retried within the transport owner before output. After the output starts, it cannot be silently changed or replayed.

Any deletion that causes any of the above items to require UI guesswork, text matching, time window, second reducer, or second retry owner to recover, indicating that the deletion is not right, should continue to sink down to the owner correct, rather than restoring the private life cycle.

## 14. The source and history of this document

This audit is cross-checked through the code, Git history and current work tree. Key sources:

| Submitted | Date | Introduction of Content |
|---|---:|---|
| `2f197281f` | 2026-08-30 | Introduces `maxModelRounds=16`, completes the token upper limit, wheel number hard stop, attachments, and Provider request policy extensions. |
| `5517380aa` | 2026-08-13 | Introduce contextual compression, overflow recovery, and self-improvement skill failure processing. |
| `051eb5442` | 2026-09-02 | Introducing the `AgentRuntimeSettings`, MMKV JSON editor, and more runtime policies; the work tree has already begun to be removed. |
| `f0844df43` | 2026-05-09 | Introduces BrowserRiskControl, Challenge Detection, and Browser throttling. |
| `e5962e7c2` | 2026-05-22 | Introduces ClawBot Codex Bridge, local/remote Codex independent chain. |
| `e5ef76d63` | 2026-07-16 | Introduces the Codex file attachment upload chain. |
| `6f15cd552` | 2026-09-03 | Introduce the Kimi/DeepSeek Web plugin runtime. |
| `602e46065` | 2026-08-17 | Unify multiple agents to the official ACP runtime, but still keep several provider/vendor branches. |
| `245b131c8` | 2026-09-04 | Separate the legacy request compatibility into an adaptation layer. |

## 15. Current status

- This round only adds this audit document and does not delete or modify the business code.
- The "Recommended Delete" in the document is not the result of execution.
- After the user reviews and confirms the priority, the next round can be followed by the P0/P1/P2 item-by-item deletion plan and impact.
- The adapter will not be deleted because of the word "custom"; only those parts that violate the canonical ACP lifecycle, repeat the official capacity, or carry an unnecessary product strategy will enter the deletion/sinking candidate.

Security Protection Review Supplement (2026-09-06): The list of deletions above is a history and cannot be used as a basis for continued deletion of permissions, automatic compression, or storage protection. The user explicitly requests that security protection be retained and only active operation restrictions are removed. Specific repair and validation are shown in removal-audit-49b7b5205-2026-09-06.md.
