# ACP Runtime Minimum refactoring conclusion

> Historical review history: The facts of various changes and acceptances are preserved below. 2026-10-29 has deleted the global Agent selection and host `connect` entry; the current request identity rule is found in [ACP Harness Adapting the boundary](oob-acp-harness-adapter.md#the-request-must-carry-itself), where the old connection call is not used as the current operating guide.

> Date of review: 2026-09-04
>
> Current branch: `codex/release-0.6.1`
>
> Scope: Agent/ACP/Harness/Provider/ session history-related implementation
>
> Principle: no more limits on the resources of the framework, protocol, state machine, one-time configuration, or application layer; delete only duplicate logic, data truncation, and user-visible fault sources.

## 1. final judgment

### Long-term product requirements (2026-09-05 supplement)

Reduce user costs and let agents maximize the action needed to complete tasks, rather than allowing users to research and manually put together each capability. The application provides access to the available base runtime environment, official ACP session interface, and common tools; specific capabilities are prioritized from the Harness native tool, MCP, plugins, and installable commands, without requiring each capability to be built into APK, nor from adding private processing branches to each Harness/tool. The default path is available as much as possible, and the advanced configuration can be optional, and the "pluggable" cannot be turned into an adaptation work that the user must undertake.

Agents can complement existing execution and tool interfaces within the user's mandate; this is not the same as ACP Client secretly installing software, switching providers, replaying tasks, or adding another set of life cycles when connecting or sending messages. When the user must be provided with the certificate, system permissions or environment does not support, point out the specific missing items, do not apply the self-set list limit instead of the real ability judgment. This paragraph is the acceptance direction, which does not mean that these experiences have been realized.

The original idea was in the correct direction of "unifying to the official ACP, reducing private logic, and archiving history compatibility", but there is no need to build a preparation service, dynamic Harness registration system, plug-in descriptor platform, typed configuration large repository or new artifact framework in order to achieve it.

This refactoring only solves the problem that the user can really perceive:

- Repeat, disappear, or write to an error session;
- The agent has been showing thinking, or has ended but is still showing the run;
- Repeat the execution tool after cancellation and retry;
- Inconsistency in the behavior of the remote and local agents;
- Styling Harness is stuck, automatically installed, or scouts blocking chat;
- The configuration covers each other in multiple locations, resulting in "clearly configured but not used";
- To be compatible with a Harness-increasing UI special judgment.

Can Harness be automatically installed, repaired, and automatically identified as not the main chain target of ACP? A Harness only needs to be satisfied: it can start the official ACP process and connect; failed to start quickly and clearly report failure. Don't add private fallbacks in the chat lifecycle to improve "startup success."

The final boundary is:

```text
Conversation -> ACP Session -> Prompt Turn -> Session Update / PromptResponse
```

The official ACP allows multiple model and tool interactions to occur within a prompt turn and end with `PromptResponse.stopReason`; client does not need to invent another model wheel number, retest wheel number, or completion status. [Prompt Turn](https://agentclientprotocol.com/protocol/v1/prompt-turn)

## 2. Don't do anything.

This round is clearly not new:

- The new ACP facade, agent state machine, or reducer;
- New Harness lifecycle, dynamic plug-in registration platform, or automatic installation framework;
- New unified JSON configuration center or configuration database migration;
- The new retry/recovery/presentation private protocol;
- Add a UI page, event name, or snapshot mapper to each vendor;
- Continue to increase the time window, content signature, or active inference to make the old remote Codex available;
- In order to "unbounded completion" in order to complete the task ACP Client/UI Layers are hidden. continuation/recovery The cycle.

There is a need for a strict distinction between the two types of boundaries:

- Remove product restrictions such as "Max Number/Max byte/Max Character/Max Deep/Max Number of Wheels/Retry Number/Activity Inference Waiting Window" added by the application itself. Tool output, attachments, history, memory, browser results, and terminal results should not be truncated, rejected or silently discarded because of these constants; nor should a larger replacement ceiling be added.
- Only the fact that the protocol and the system cannot be bypassed: the JSON/ACP type is isolated from the required field check, the path permissions and workspaces, the Android/IPC/ process/heap memory actually fails, the context/token limit returned by the Provider or ACP Agent itself, and the user's active cancellation. They are not ClawBot self-defined agent resource quotas.

Therefore, the "hard cap on tool resources" is not a security boundary that should be retained, but rather a custom logic for the clear deletion of this round.

## 3. The true state of the current code

### 3.1 is correct and retained

| Location | Conclusions |
| --- | --- |
| `LocalAcpRuntime.kt` | The official ACP SDK, `ClientSession`, `session/prompt`, `session/update`, `session/cancel`, and `PromptResponse` have been used. Reserved as local ACP owner. |
| `AgentRuntimeManager.kt` | Local and remote requests have been started to converge to `session/*`. Retain routing responsibilities and continue to delete vendor business logic. |
| `AcpLegacyCompatibilityAdapter.kt` | The old `thread/*`/`turn/*` maps to the official `session/*`; `turn/steer` has been rejected. It is reserved as the only migration entrance. |
| `agent_event_reducer.dart` | The official update and old event import share a reducer. Reservation, but no entry for the new vendor branch. |
| Provider stores/secret store | Provider, model, and key should continue to be independent and should not be merged with the ACP session configuration. |
| per-Harness config converter | Only responsible for existing Harness profile formats. Retain at the boundary and no longer expand the life cycle capability. |

### 3.2 The most impactful user experience issues at the moment

#### A. Remote Codex is still guessed by UI

`ui/lib/features/home/pages/chat/chat_page_remote_codex.dart` still:

- Read the remote thread every 2 seconds.
- Inferences to operation based on content changes, trace period, `assumeActive`, and historical state;
- Actively end the task in reducer with snapshot;
- Generate another set of local task ids for remote turn.

This is the main risk of "occasional thinking, occasional early end, disordered state after cutting, flashing news". It is not a history update, but a second set of life cycles.

#### B. Private presentation fields may still affect status

`ClawBotAcpConnection.acpPresentationMeta` and `AcpExtensionRegistry` are still projected:

- retry/recovery；
- compaction；
- completion；
- usage/reasoning；
- Multiple groups of history alias.

`_meta` can be retained as an negligible display prompt, but it cannot determine active, completed, failed, cancelled, and retrying. The life cycle must be based on official updates, tool status, and `PromptResponse.stopReason`.

#### C. When removing the cap, distinguish the agent internal loop from the Client lifecycle

The work tree removes `AgentRuntimeSettings`, fixed model wheel number, and automatic summary retry of context overflow. Currently `AgentOrchestrator.kt` no longer makes additional prompts for these situations:

- `finish_reason=length` continues to be generated;
- End the current prompt after context overflow, preserving the original history;
- skill continuously adds recovery prompts when not calling the completion tool;
- Cut the tool call and let the model regenerate again.

These paths belong to the model/tool execution implementation within the ClawBot ACP Agent, and cannot be deleted as a whole because "ACP Client does not require a number of rounds". Otherwise, the agent loses the ability to complete the tool task. What really needs to be removed is the number of configurations on the host side, the UI retry state, and the second set of life cycles. Agents can be exchanged internally for multiple models/tools before returning `PromptResponse`, but must end with official stop reason, cancellation, real error, or a definite progression-free condition.

#### D. Harness installation and exploration intrusion into normal chat path

`agents.json` has described the boot command and installation information, but `EnvironmentSetupLogic.kt`, `AgentRuntimeManager.kt`, `AcpHarnessAdapters.kt` still maintain packages, paths, health, and installation branches, respectively.

What users really need is to start quickly after the choice, and get a clear error when they fail. Normal switching should not be triggered. npmNode-gyp, long detective or automatic repair; these features, even if retained, can only be triggered explicitly by the user on the settings page, and cannot be blocked by `session/new` or `session/prompt`.

#### E. Resource constraints need to be classified by data semantics, not one size fits all

These limitations are reviewed because some of them are currently in the factual path of ACP item, tool, or session history: once truncated or rejected here, the results seen by Agent, the history seen by the user, and the actual execution results are inconsistent, making it easy to trigger error retrial, miscalculation completion, or message loss. This is the source of the user experience and adaptation of bugs, but not ACP requires "unlimited data."

This round only removes custom restrictions that would break the facts:

- The single attachment of `AgentWorkspaceAttachmentSupport.kt` is 20 MiB, the number of attachments 8, the batch 64 MiB, and the corresponding rejection branch and Base64 length judgment; the attachment is given to the underlying transmission processing of ACP/Provider/ and the true failure is returned as is.
- `AgentConversationHistorySupport.kt` writes canonical history or truncated by the tool result, terminal, and message payload of the agent, only the tail and the upper limit is discarded; you can't let `trimText`, `compactJsonText`, `take(n)`, `_omittedItems` rewrite the facts.
- `FileToolHandler.kt`, `TerminalToolHandler.kt`, `SkillsToolHandler.kt`, `PrivilegedToolHandler.kt`, `BrowserUseEngine.kt` in the host secretly supplemented by the default `maxChars`, `maxDepth`, the number of results and the rejection branch. The optional parameters that the tool caller explicitly enters are still retained and transmitted as they are.
- Agent Client adds the number of rounds, try quota, concurrent quota, and the rule that ends the prompt with "to prevent too much resources."

The following is not automatically deleted due to this section:

- For `maxLines`, `maxWidth`, title abbreviations for UI typography or lightweight previews; they cannot be written back into canonical history, nor can they be returned to agents.
- `AgentConversationHistorySupport` If you just construct an independent display summary, you can keep the summary, but must be clearly marked as preview, can not replace the original ACP item.
- The context or token restrictions returned by the Provider/ACP Agent, protocol paging, transfer cancellation deadline, actual failure of the Android/IPC/ heap memory, and security checks such as decompression protection, path permissions, etc.
- memory/sandbox/ logs such as index summaries or pagination of non-ACP factual data; only when they are used as full agent input do they need to remove the host truncated and change it to true failure or explicit paging semantics.

Therefore, the implementation is not mechanically removed all `MAX_*` or `take(...)` It's along with "canonical." ACP item / Agent Input / User History "Check it out": the factual path must not be silently truncated; the display path can be previewed; the real failure downstream must be returned as it is. No new `ResourcePolicy`, QuotaService, or larger replacement caps are required.

The "Delete Cap" here is only for data and Agent business policies, not for removing all UI layout constraints. Pure type layout attributes such as `maxLines`, `maxWidth` can be retained; the paging parameters specified by the agreement can also be retained, but not as complete data. The network/IPC cancellation and transmission deadline can also be reserved for avoiding permanent interface styjack, but the timeout must end the current request as a real transport error, and cannot be packaged as an Agent to complete, resource over-limit, or automatically retry.

This section is Agent/ACP toolchain and session data path. The limitations of independent safety modules such as application package import, decompression anti-bomb, and permission enhancement are not automatically deleted due to this section; they need to be reviewed separately for a safe review and cannot compromise host security for the sake of "no upper limit."

## 4. minimum code modification

### P0: Eliminate card-dead, repetitive, and wrong sessions first

#### 4.1 Remove remote activity inference for UI

Modify `chat_page_remote_codex.dart`:

1. Delete the 2-second life cycle of `_remoteCodexSessionSyncTimer` polling;
2. Delete `_inferRemoteCodexSnapshotActive`, content signature, trace period, and `assumeActive`;
3. `session/load` only restores history and does not change the current turn of the active/terminal state;
4. The turn that is executing is only driven by the return values of `session/update` and the original `session/prompt`;
5. If the old bridge cannot reattached the running turn, it shows "cannot restore the real-time state", do not guess;
6. If the remote implementation does not provide the official ACP update/PromptResponse, temporarily archive the remote entry.

Result: UI only shows the fact that the runtime is no longer the second owner.

This stage has completed a low-risk function repair: the remote session is only open once `session/load`/historic hydration, stop 2 seconds `thread/read` polling; snapshots no longer actively end the current turn, and no longer guess the life cycle through content changes, trace period, or remote task id. The real-time active/completed/cancelled state continues to be driven by the ACP event and the PromptResponse. Subsequently, decide whether to archive the old snapshot mapper based on the actual remote ACP event coverage.

#### 4.2 Private `_meta` Only display

Modify `ClawBotAcpConnection.kt`, `acp_extension_registry.dart` and `agent_event_reducer.dart`:

- usage using the official `usage_update` or `PromptResponse.usage`;
- reasoning using the official `agent_thought_chunk`;
- plan uses the official `plan` update;
- Use of the tool official `tool_call`/`tool_call_update`;
- completion/cancel/failure only uses official prompt response, error, and cancellation;
- Removes the branch in the reducer by `retry`, `recovery`, `completion` presentation to modify the runtime state;
- Unrecognized `_meta` ass is reserved for diagnosis or direct neglect and is not converted to a new generic field.

You don't have to delete all `_meta` immediately, just remove its life-cycle power.

#### 4.3 Delete the hidden continuation/recovery status on the host side

Modify `AgentOrchestrator.kt`:

- Remove the configuration of `maxModelRounds`, `maxLengthContinuationRounds`, `maxMissingToolCallRecoveryRounds` on the host side, and the UI state; do not count another round at the client;
- Retain the Model/Tools exchange within the Agent to complete a ACP prompt, but all exchanges must belong to the same `session/prompt` and the same turn.
- Agent does not automatically manufacture a continuation/summary prompt due to `length` or context overflow; the end of the current official prompt is terminated by receiving the Provider terminal. Multiple model/tool exchanges after tool call are still hosted by the same official prompt;
- Incomplete tool call does not execute, repeats the same request/same error and ends the current official prompt without progress, and cannot be generated indefinitely;
- context compaction only retains the historical management action for the user's explicit `/compact` and does not participate in the prompt being executed.
- The user actively continues to send the new `session/prompt`, forming a new turn.

This removes the lifecycle state that the Client adds to it, while keeping the internal loops that the agent needs to complete the task. ACP has been defined as stop reason such as `max_tokens`, `max_turn_requests`, `cancelled`, etc. The result returned by the agent should be displayed directly.

#### 4.4 Keep a try owner.

- `AgentLlmClient` is only allowed to retry the network connection before the first visible output;
- Switching providers, models, or transports is prohibited once text, reasoning, or tool call appears.
- The "retry" of UI is a new user operation and a new turn;
- The original `turnId` shall not be reused, nor shall the tool already implemented be replayed.

#### 4.5 Delete the hard upper limit of the application layer that will rewrite the ACP fact

This is a limitation on the path to deletion, not all UI and system resources "infinite":

1. Remove application layer size/quantity/depth/character/resource concomitration limit on attachments, tool result, terminal, file, skill, browser, and canonical history that canonical history; do not cancel the transmission deadline as a resource quota.
2. Remove the non-non-ACP requirement of schema and narrow the actual execution of `default`, `maximum`, `maxLength`, `maxItems`, and the corresponding rejection, truncation, and only tail logic in the handler.
3. When the tool parameters have a value, it is handed over to the tool or downstream ACP Agent; when there is no value, do not make up a "security default limit" without authorization.
4. This real error is displayed when the downstream returns timeout, insufficient context, IPC failure, insufficient memory, or Provider restrictions; it cannot be rewritten as a resource error of ClawBot, nor can it silently lose data.
5. The display summary can exist independently, but must be marked as a preview and cannot overwrite the canonical item. Reserve the checks necessary to prevent ultraseverance and the protocol from being able to resolve: path/permissions, type/required fields, cancellation, transmission deadline, process lifecycle, and actual system errors.

Do not replace these deletions with larger constants, user-configurable quota or fallback branches; it is still the same kind of private logic.

#### 4.5.1 The first stage of implementation: first open the resource fact path

The following changes have been completed at this stage:

- The accessory read is no longer rejected by file size, number of attachments or total batch size; actual allocation failure, file unreadable, and downstream transmission failure are still returned by the corresponding owner.
- The built-in terminal, Termux, and Shizuku sessions no longer save a fixed-length scrolling window at runtime. `session_read` is intercepted only when the caller explicitly passes `maxChars`.
- canonical conversation history Write and read no longer rewrite payload/summary to compact/omitted version; Room or the actual downstream failure is directly exposed.
- ACP tool replay, terminal results, and tool result Keep the full field to avoid losing the fact again when history is restored.
- The Flutter/Native runtime no longer truncates the second character/line number of times for the terminal result.

What remains is not the ClawBot resource quota: the user or the tool explicitly defines the incoming parameters such as `maxChars`, the UI pure display preview, the path/permissions/type verification, and the real failure of the system, IPC, process, heap memory, and Provider/ACP Agent. The old repair/materialize code is reserved only as a path to historical data compatibility and is no longer involved in new writes and normal reads.

### P1: Reduce the wait and configuration conflict of the Harness switch

#### 4.6 Harness Starts directly, fails is reported as an error

No additional installation services. Modify only the existing path:

- `session/new`/executes only command discovery and ACP initialize when connecting;
- Do not run npm install, native build, or long-term health command in a normal switch;
- If the installation/repair button is retained, it can only be executed explicitly from the settings page;
- Start Failed Return: Harness name, command, exit code, and stderr summary;
- Do not automatically switch to another Harness, do not automatically change the provider, and do not fake the online status.

`agents.json` Continues as a built-in list, without upgrading to a dynamic platform. Custom Harness only requires the user to provide command/arguments/environment, and the process implements the official ACP.

#### 4.7 User configuration remains simple and replaceable

"configurable" does not mean the establishment of a univasable configuration center. Retain the existing owner:

- The provider page is responsible for endpoints, models, and keys.
- Agent profiles are responsible for command, arguments, environment;
- Official ACP initialize mode/config options using `session/set_mode`, `session/set_config_option`;
- Special Harness converter handles its own configuration file only;
- Instead of saving a provider fallback at `AgentRuntimeManager`.

When configuring conflicts, it is clear that errors are reported, and you cannot quietly select the first model, fall back on the old key, or override the user selection.

#### 4.8 Only do the necessary existing code cleanup

- Delete duplicate prefs write of `AcpAgentProfileStore.repairConversationBinding`;
- The new call no longer uses `AcpHarnessAdapters.forAgentId`, only get the adapter from the parsed profile.
- Automatic installation branch in `EnvironmentSetupLogic` that is independent of the normal ACP connection moves out of the chat call chain;
- The legacy method is only allowed from `AcpLegacyCompatibilityAdapter`.
- No migration of the database, no new repository layer.

## 5. User experience acceptance conditions

Whether the refactoring is successful only depends on the following results:

1. The user sends once, only one user message and one agent turn appear.
2. After switching sessions, the late event of the old session is not written to the current session.
3. The agent returns to the thinking state immediately and ends, without relying on 2 seconds of polling.
4. The new tool will not continue to be implemented after cancellation, and the implemented tool will not be re-executed by the retry;
5. `max_tokens`, rejection, error, and cancellation are all clearly visible. The agent continues internally to remain the same turn, without generating a hidden UI turn.
6. Harness does not exist or fails to start quickly return a clear error, the chat page will not be stuck for a long time;
7. Set up pages to open and switch Harness does not trigger installation or long scouting;
8. Provider/model/key has only one configuration source and no silence fallsback;
9. Local, remote, custom Harness UI all consume the same ACP reducer;
10. Tools, attachments, history, and Agent outputs are not truncated or rejected by ClawBot their own size/quantity/depth/character/timeout/concurrent cap;
11. The real failure of the downstream is visible, and it will not be packaged as "up to the application resource limit";
12. After deleting the private logic, you do not need to add a new timer, status field, callback bus, quota configuration, or retry counter to pass the test.

Recommended Regression Tests for Coverage:

- The same `requestId` does not repeat the execution;
- The transport failure after visible output is not replayed.
- cancel and PromptResponse;
- conversation switch + late update；
- session/update uses only active prompt reservation when there is no wire turnId;
- The remote load only restores history and does not change the active turn.
- Harness command missing/initialize failure
- Official stop reason can be seen; the agent internal continuation does not produce a second UI turn;
- The private `_meta` is completely correct when the UI life cycle is still completely correct.

## 6. Historical Logic Archive

The following is frozen and no new calls are added:

- `thread/*`、`turn/start`、`turn/interrupt`；
- `AgentStreamEvent` and dotted event name;
- remote Codex thread snapshot/activity mapper；
- Presentation states such as `agentRetrying`, `agentRetryCount`, `agentRetryDelayMs`;
- `AcpHarnessAdapters.forAgentId` and old Agent/mode alias;
- UI remote task id synthesis and grace period;
- Application layer tool resource quota, history/result truncator, and error copy of "Over the upper limit is failure".

The migration period only allows one-way conversions of "old input -> official ACP". New code must not be written to the old format. Verify that there is no previous version of the client hit, then delete the adapter and the corresponding test sample in the entire group.

## 7. currently verified

The current work tree has passed:

```text
./gradlew --no-daemon --no-parallel :app:compileDevelopStandardDebugKotlin
./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest \
  --tests 'com.clawbot.ai.agent.AgentOrchestratorTest' \
  --tests 'com.clawbot.ai.agent.AgentRuntimeContextQueryTest' \
  --tests 'com.clawbot.ai.agent.Subagent*Test' \
  --tests 'com.clawbot.ai.agent.runtime.*Test'
git diff --check
```

This only proves that the current code can be compiled, the relevant ACP/Agent unit test passed, and does not mean that the above P0/P1 has all been implemented.

### 7.1 Function testing and constraints that have landed

This round of new and passed tests fixs "converting different user dialogues to the same official life cycle" as an executable constraint:

- `AgentOrchestratorTest`: The original session context is still reused with historical follow-up; after canceling the current prompt, it ends with a final error and does not continue to initiate the model request. Existing use cases continue to override direct Q&A, tool calls, continuation after tool failure, `length` continuation, Provider errors, and the same logical turn without replaying.
- `webchat/tests/messageReconciliation.test.ts`: Two rounds of user conversations, streaming snippets, and final snapshots converge by turn, and the old snapshots do not delete user messages or string two rounds of replies together.
- `AcpSessionUpdateMapperTest`, `LocalAcpRuntimeTest`: Overwrites the PromptResponse finality, cancels the race, session isolation, and the late event boundary.

Verification command:

```text
./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest \
  --tests 'com.clawbot.ai.agent.AgentOrchestratorTest' \
  --tests 'com.clawbot.ai.agent.AgentRuntimeContextQueryTest' \
  --tests 'com.clawbot.ai.agent.Subagent*Test' \
  --tests 'com.clawbot.ai.agent.runtime.*Test' \
  --console=plain --quiet
```

These are behavioral constraints, not new business life cycles: tests don't allow "fixing" failures by increasing the timer, hiding the turn, private end-state, or application-level quota; the resource facts must be complete, the preview must be separated from the canonical data, and the final state must be demonstrated by the owner of ACP/Provider.

Official agreement references: [Prompt Turn](https://agentclientprotocol.com/protocol/v1/prompt-turn), [Tool Calls](https://agentclientprotocol.com/protocol/v1/tool-calls), [Request Cancellation](https://agentclientprotocol.com/rfds/request-cancellation).

### 7.22026-09-05: Custom adapter configuration takes effect and regression complements

This time, only the configuration that the user has been able to edit but is cleared at startup does not add a Harness adapter, configuration framework, or conversation lifecycle.

- **Proof of the problem**:`AgentConfigAdaptersTest.customAgentKeepsItsOwnEnvironmentWithoutASharedProvider` Failed before repair. After the Profile is returned to and from the JSON save format, `OPENAI_API_KEY`, `OPENAI_BASE_URL`, `ANTHROPIC_MODEL` are filtered unconditionally by `mergeAcpLaunchEnvironment`, even if the custom Agent does not have a uniform Provider mapping.
- **Achieved**: Start the merge directly using the current `AcpAgentProfile`, using the existing `usesSharedProvider` mark. Customize Agents to retain their own environment variables; use the Unified Provider Profile to still remove old credentials and the current Provider mapping. The real process of `LocalAcpRuntime` starts the call point is connected. No change to Session, Turn, Tool, or memory ownership.
- **Interface**: The set list and the custom configuration page no longer claim that "all agents are provided with credentials and models by a unified provider"; the startup environment and configuration of the Custom Agent is managed by itself.
- **Maintenance**: `scripts/test-agent-runtime.sh --offline` is included in the previously uncontained `AgentConfigAdaptersTest` and `agent_config_page_test.dart`. The full regression also found that the old directory test locked the upgrade before the Codex bridge version, now the check package version is the same as `preparationRevision`; node directory validation reads structured JSON and no longer slices or repeats the specific upgrade version by text location. This is just a directory consistency check, without proving that the installation upgrade has been successful.

Persistence test coverage and evidence boundaries:

| Scene | Testing and Actual Coverage |
| --- | --- |
| No unified provider configured, using custom boot credentials | JVM test execution Profile JSON Round-trip, existing configuration mapping and start-up environment merge, compared to the complete environment; not Android encrypted storage machine test. |
| Edit, empty configuration, and unify provider changes | JVM test multiples the actual mapping/merger function to verify that the current custom configuration does not inherit the unified Provider or the last merge result; it is not equivalent to process cache end-to-end verification. |
| User edit commands, parameters, and environments, save and reopen | Flutter widget tests the actual operation editor, covering old fields with space path, Chinese, equal sign, quotation marks, null values, and deletion of old fields; native channels use test stand-ins and do not impersonate real Harness. |
| Unified Provider Mode | The original behavior test continues to ensure that the old configuration does not overwrite the current mapping, and the Provider does not resurrect the old credentials when it is missing. |

This complete offline regression is passed: JVM **472** item, Flutter **341** item, Node **52** item, WebChat **12** item, WebChat typecheck/build and `git diff --check` passed. The test entrance:

```bash
scripts/test-agent-runtime.sh --offline
```

Not verified or completed: the phone is not currently connected, the real adapter startup under Android/PRoot, the real Provider dialog, or the new bridge installation acceptance; no built-in template copy entry has been added, nor does it prove that the configuration the editor is using does not interrupt the current prompt. The current `LocalAcpRuntime.saveAgent` save activity Profile still calls `disconnect()`, and subsequent verification of its cancellation and historical retention behavior should be along with the existing ACP owner, and cannot be patched by adding a new replay/recovery life cycle. Offline regression is accomplished by not representing the entire upgrade or all long-term goals.

### 7.3 2026-09-05: Disconnecting the cross-wheel isolation of the competition and the official request result

This round is verified along the configuration disconnection path in the previous section, and two problems are rescheduled with a deterministic test before fixing the existing owner; there is no new life cycle or Harness special judgment.

1. **After the native disconnect, the late prompt job may still be accepted.** `AcpPromptExecution.cancelForTransport` originally only canceled the existing job at that time, and did not set the existing `cancellationRequested`. The test is performed by "Disconnect -> hanging late Job -> trying to initiate prompt", and before repairing `latePrompt.isCancelled` is false. Now disconnected from the same existing lock setting unmarked, existing `attachPromptJob` / `tryStartPrompt` It can prevent late execution without the need for a new queue, retry, or status machine.
2. **The first round of late PromptResponse will end the second round that has not yet been output.** Old cross-wheel testing is mainly compatible with `turn/*` The event does not cover this official return value entry. The new test is sent by the existing host reservation attribution `session/update`, and then directly calls `applyAcpPromptResponse`; fix the second round of `isAiResponding` incorrectly to false. The entry now explicitly receives the local where the request was initiated. `taskId` Reuse of the coordinator. `isTaskActive` Inspection; ordinary chat, agent pages, and suspension entrances return the ID captured by their respective requests. The ID does not add the official ACP wire payload, does not generate a new identity, and does not guess the old request attribution from the current UI state. When completed, the confirmed task binding is removed directly and the identity inference is reduced.

Added **20** persistent behavior test:

- JVM 3: Disconnect occurs before the Job is hung, there is no preparation job, and the repeated disconnection after the execution has begun is isolated from another execution resource.
- Flutter 12-item matrix: The same ACP session Continues/changes the session Continue × Late Cancellation/error/Success × Yes/No Return turnId. Each simultaneously validates the results of the first and post-output delays in the second round, and checks the two rounds of user messages, partial responses, and final responses to the historical preservation parameters.
- Flutter 3: When there is no streaming output and no wire turnId, your success/cancellation/error can still end normally, leaving no "thinking".
- Flutter 2 Item: The late result cannot rebuild the abandoned Conversation runtime; after another conversation begins, the background conversation's own results can still end your request normally.

The entrance is still `scripts/test-agent-runtime.sh --offline`, and the new test is located in the existing `LocalAcpRuntimeTest.kt` and `chat_conversation_runtime_coordinator_test.dart`, and no other test runter is required. Complete offline results: JVM**475**, Flutter **358**, Node **52**, WebChat **12** items passed, WebChat typecheck/build and `git diff --check` passed; A separate coordinator, reducer, and architecturally directed set of **260** items are passed (the later supplementary background dialog use case is included in the full regression). APK is built by:

```bash
./gradlew --no-daemon --no-parallel :app:assembleDevelopStandardDebug \
  -Ptarget=lib/main_standard.dart --console=plain --quiet
```

Evidence boundary: JVM test covers the actual use of the disconnect path in the execution resource class; the Flutter test covers the real coordinator and reducer, and the native historical channel is still the test stand-in. Not sating them as full real machine configuration Android Database restart recovery tests; the phone is still not connected. The act of saving active Profile disconnection does not take effect in this round of change. The suspension entry left in this section, "The `session/cancel` response is used as an unender state" problem, which is further verified and removed from the next section; it cannot be claimed that all terminal paths are fully aligned with the official ACP.

### 7.4 2026-09-05: Retain the result after the suspension chat is cancelled, and the next send is restored

Official semantics have been checked: after sending `session/cancel`, the client should still receive the remaining tool updates; the cancellation of the proof of completion by the original `session/prompt` cannot be used as `PromptResponse` for the cancellation response of the host MethodChannel. [Official Prompt Turn / Cancellation](https://agentclientprotocol.com/protocol/v1/prompt-turn#cancellation)

Add `ui/test/features/home/pages/command_overlay/chat_bot_sheet_acp_test.dart`, the actual mount `ChatBotSheet`, click the stop button, send it to the standard `session/update` through EventChannel, and complete the cancellation, shutdown, and original prompt with controllable Future respectively; not just calling a reducer or checking the source code string. The test has re-emerged two faults:

- **Ended early**.: When the cancellation response has been returned, and the original prompt is not returned, the coordinator is no longer in the response state. Deleted `_closeAcpLifecycle` From Cancelled Response Manufacturing `stopReason: cancelled` the code; clear resources that are still being canceled and closed along the existing API.
- **The input box stays in the process**.: When the shutdown response returns first, and the prompt returns, the coordinator ends correctly, but `ChatInputArea.isProcessing` is still true. After the official prompt result/real exception is handled, the original interface projection is now shared with the stream update; no further final notification, no new reducer or polling. The local session/prompt reference is updated only if the coordinator accepts the request result.

A persistent component test contains **6 two-wheeled interactive scenarios**: normal end, real transmission error, cancellation of prompt before closing return, cancellation of closure before prompt return, cancellation and normal completion of the race, and cancellation of the original prompt return real error. Check each scene:

1. When the cancellation response is received, the original prompt cannot clean up the activity status in advance if it is not over;
2. The remaining text and the result of the tool are retained; the same `toolCallId` has only one tool card, and the success status of the completed tool will not be cancelled/failed by prompt/failed rewrite;
3. After the original prompt is returned, the real input component exits the processing;
4. The user actually enters and sends the second message, generates different requests ID, uses the new session, and the first round of tool cards is not repeated; there is no automatic replay;
5. Real transmission errors retain their wrong content and are not rewritten as "cancelled".

The test has been added to `scripts/test-agent-runtime.sh --offline`. Complete offline return through:JVM **475**,Flutter **359**,Node **52**,WebChat **12** Items; WebChat typecheck/build by. The final directional component/architecture set **14** item passed, `git diff --check` passed, and APK was re-built according to the same command in the previous section. The components are set to open and close each scene in a single application/EventChannel life cycle to avoid the replacement of the platform message processor with a new production test hook processing test framework.

There is still a distinction: these are actual Flutter interaction and protocol projection verification, but the native process, tool execution, and database channel are test stand-ins, not real Harness or real tools end-to-end acceptance. The phone is not yet connected; the dissior behavior saved by the active configuration, the real machine installation upgrade, and the real Provider dialogue have not yet been announced accordingly.

### 7.5 2026-09-05: Immediately stop after sending, do not leave the session, do not falsely report the failure of the start

Continue to expand the same `chat_bot_sheet_acp_test.dart` without adding a test framework. Add **4 two-wheeled component tests**: Let the status check return online/offline, connection, `session/new` stop on the controllable future, the actual click stop, then return the preparation result, and finally enter and send the next message.

Red and green evidence and minimal repair:

- Stop during the creation session, and after the late `session/new` returns, the expected one `session/close` is actually zero. The original `_acpCloseStarted` has been set when the session does not exist; now reset the tag after you get the new session status, let the existing shutdown path clean up the session that was actually created.
- Cancel before startup is still displayed as a startup error by sending the entry. The assertion that only the runtime and plain text were initially checked missed the Markdown error bubble. Re-inspection is practical `MessageBubble.message.isError` After that, both preparation scenes failed. Now `_tryAgentFlow` releases the host binding of the request and synchronizes the projection by the existing coordinator `unregisterTask` when leaving; the preparation process for not sending a prompt does not have `PromptResponse` and does not falsify a cancellation result for it. The sent prompt still waits for the original result/error before cleaning it up.
- Check the cancellation conditions after the status check, and prevent the user from calling the connect when the status has stopped and the status returns offline. Another send callback also determines whether the start error is displayed as the original task, without affecting subsequent requests.

Each new scenario is verified: no more prompts are created after cancellation. Close only the actual late session; there are no wrong bubbles; retain the first user message; enter the component exit processing; the second message is issued only once a prompt and can end normally. The original 6 cancel/complete/error and remaining tool output scenarios continue to run.

Repeated commands:

```bash
cd ui
flutter test test/features/home/pages/command_overlay/chat_bot_sheet_acp_test.dart \
  test/features/home/pages/chat/chat_conversation_runtime_coordinator_test.dart \
  test/features/home/pages/chat/chat_architecture_test.dart --reporter expanded
```

The above-mentioned directional set **78** item is adopted; `scripts/test-agent-runtime.sh --offline` Completely passed,JVM **475**(41 suites, zero failure/error/skip),Flutter **363**,Node **52**,WebChat **12** The term,WebChat typecheck/build with `git diff --check` through. The new test follows the original operator collection entry. Rebuild the development standard debug APK successfully as the 7.3 command; not installed in the equipment.

Evidence Boundaries: Real Flutter Pages and Interactions, Coordinates, and Reducer; native processes/databases are still channel stand-ins. The preparation for the test Future will eventually return, and a startup call that does not prove permanently suspended can also release the interface in time. `adb devices` Still no device, no real machine installation or real Harness conversation. The active profile Saves the broken link and other unfinished items are still retained, and the entire upgrade is not marked for completion by passing this section.

### 7.6 2026-09-05: Save the boot configuration without interrupting the current conversation

This section updates the "Save Active Profile Immediately disconnected" issue left by the section 7.2—7.5; previously recorded as a verification state at that time.

Adds the native entry test `LocalAcpRuntimeConfigTest` and calls the real `LocalAcpRuntime.handleMethod("agent/save", ...)` directly. Pre-repair test failure: `Saving settings cancelled the pending prompt`, the actual `AcpPromptExecution` held job has been saved path canceled. Repair only removes `disconnect()` in `saveAgent`; no additional configuration queues, restarts the scheduler, or new adapters that are pending. The existing `activeProfile` / `activeLaunchEnvironment` continues to indicate the running process, and the profile store indicates the configuration used for the next startup; the existing start-up environment cache failure path of the Manager remains unchanged.

User-visible semantics: Customize Agent Configuration page to save commands, parameters, environment variables, without interrupting the current conversation; the change takes effect at **Agent The next time the process starts**, not "the next message must be effective."The English description of the page has been synchronized. Here are no commitments to the hot loading behavior of each Harness native profile, which is still managed by Harness itself.

3 Native persistent regression overwrites normal editing, emptying parameters/environment variables, and saving failures. Each is checked:

1. The current prompt Job is not canceled after saving, and the connection and the current startup snapshot are unchanged.
2. Save the request with a new full profile, and the original save error is returned to the caller when it fails;
3. Subsequent ordinary `connect()` multiplexing has been connected, not restarted because of the saved command changes;
4. The user explicit `disconnect()` still cancels the old execution; after that, the real `connect()` startup is ready to call back to receive a new saved profile, and the saved failure still receives the original profile.

The test uses [Mockito](https://github.com/mockito/mockito) as `testImplementation` without increasing production dependence. The real method and execution resource run on JVM; Android Storage, workspace, and connection as a stand-in, which is placed in the running state by the internal reflection of the test, without adding a test hook to the production code. The next connection ends actively at the preparation callback, without impersonating Android/PRoot, model, tool, or database end-to-end validation. The Flutter configuration page has passed 6 tests, and the saved/reopened test has been saved/reopened while verifying the new time-to-execution statement.

Directional Resimbrance/Regression Command:

```bash
./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest \
  --tests 'com.clawbot.ai.agent.runtime.LocalAcpRuntimeConfigTest' \
  --console=plain --quiet
```

The new test has been incorporated into `scripts/test-agent-runtime.sh --offline`. This round of complete return through:JVM **478**(42 suites, zero failure/error/skip),Flutter **363**,Node **52**,WebChat **12** Items; WebChat typecheck/build, `git diff --check` passed. Finally run these three native tests again and build the development standard debug APK successfully; gradle `dependencyInsight` Confirms that the Mockito dependency does not exist in `developStandardDebugRuntimeClasspath`.

The editing configuration, process restart, and full validation of the real Harness during the real machine event conversation still need to be completed; currently no connected Android device, no commit, push, or create PR.

### 7.72026-09-05: Customize Adapter is no longer misjudged by name/command as an old built-in agent

Replace the profile store stand-in of the 7.6 section entry test with the real `AcpAgentProfileStore` and APK actually used `acp/agents.json`, and the verification of Context/store is reconstructed from the disk after the save is added. From this replication: When the custom name contains "ClawBot", the command contains `clawbot` or the built-in command for explicit multiplexing, the native old identity migration deletes the newly saved configuration, resulting in the save throw `NoSuchElementException`; the Flutter directory to re-heave may also hide the configuration. Previously, only the storage interface was simulated, and this user path failure could not be found.

Fix Adjusting Only Existing Identity Judgments: Native Migration and Flutter Re-identify only the history of certainty. ID `legacy-xiaowan-bot`,`legacy-xiaowan-command` No longer use the user-modifiable name/command to guess the identity. The built-in `clawbot-acp` still maintains the original identity; the selection, session, and conversation binding migration of the history ID are still retained. No profile type, registration platform, retry, or agent lifecycle were added.

- Adds `AcpAgentProfileStoreTest` 5 items that override names, commands, multiplex commands, disks that have been configured and bound to reopen, and the exact old ID migration.
- `LocalAcpRuntimeConfigTest` The original 3 items are now through real storage, serialization and verification, and the illegal empty command takes the actual rejection path; after saving, read validation from another Context/store, without impersuming persistence with the same memory object.
- Flutter service Adds a combination of 5 names/commands to ensure that the built-in and custom configuration are both in the same time, and the user selection remains unchanged. The old ID de-test continues to be retained.
- The name/command misjudgment test of the original and Flutter failed first; synchronizing to correct a historical assertion that still requires a migration by custom name does not remove the exact compatibility test of the old ID.
- The existing `RemoteCodexBridgeConnectionTest` also adds a unified operator to verify that the link event is still delivered in the actual order of arrival when the callback is hung.

The test support code `AcpProfileStoreTestContext` simulates only the Android file entry, AssetManager and SharedPreferences/Editor, and the temporary JSON file that is physically read-write-isolated; this proves that the product storage logic is reopened by disk, but not Android SharedPreferences asynchronous disk, Keystore, Room, or process crash durability acceptance. The real Harness startup is still not executing.

### 7.8 2026-09-05: Submitted according to user requirements

Do not continue to expand the function, do not re-do the front-end layout. This submission brings together the existing ACP compatible boundary trote, content integrity, configuration and dialogue function repair and persistence regression set; historical audit plus filing statements to avoid mixing old recommendations with the status quo. The final validation result, repeatable commands, and unoverwritten items are uniformly recorded in [0.6.1 PR summary](pr-0.6.1-acp-ux.md). Creating a PR does not represent a real machine upgrade and all external Harness has completed acceptance.

The user then connects the phone and requests the installation; this debug APK is overwritten with the installation of vivo V2502A, and the package manager confirms that it has been upgraded from 0.6.0.3(10) to 0.6.1 (11), which does not uninstall or empty the data. The previous record of "not connected to the mobile phone / not installed" was reserved as a historical point, and it no longer represents the closing installation status; real conversations, upgrade data recovery, and Harness compatibility are still pending separate acceptance.

### 7.9 2026-09-05: User path repair for model provider cache

After installation, the user reports that there is a problem with the model provider cache. No emptined user cache to mask faults, and no additional cache framework; first, the existing Flutter service/real settings page reproduces the following behavior, and then fixes the original entry:

1. Successful refresh still spells the old cache into the return list, and the deleted model on the server continues to display; the empty list also does not empty the old remote directory. Now the successful result replaces the remote directory, and the failure retains the same Provider revision cache; the model manually added by the user is not deleted.
2. The temporary API Key/request header model query is mistakenly stored in the directory of the official Provider revision. These explicit coverage parameters are now used only to preview results and do not cover caches of saved configurations.
3. Page modification API Key/Base URL after the direct refresh, first pull the model, and then leave the page to automatically save the cache to invalidate. Component testing first gets `['fetch']` instead of `['save', 'fetch']`. Now click refresh to complete the original draft save, and then get the model by saving the profile; save failure without requesting a model, return and use the original profile ID/revision and draft changes to determine whether the result can still be projected.
4. Swipe to delete the remote model when the missed pass `profileRevision`, the cache store refused no version write, but UI has been reported to be successful in deletion; reopen the page model to re-restore. Now write to base URL and revision using the currently saved profile, and the deletion is the same as the reopening result.

Adds 9 persistent regressions: service 4 (refern the replacement/empty list/temporary Key/temporary headers), page 5 (Key and address drafts save refresh reopening/save failed testable and do not pull the model/draft change after the late result/removed re-open). Simultaneously fix the old Provider test fixture: initialize the storage, specify `refresh: true`, and use the same revision as the version failure fallback; no formal cache identity checks are relaxed.

```bash
cd ui
flutter test test/services/model_provider_config_service_test.dart \
  test/services/model_provider_cache_lifecycle_test.dart \
  test/features/home/pages/model_provider_setting/model_provider_setting_page_test.dart \
  --reporter expanded
```

The above orientational set of 46 items passed and was all included in `scripts/test-agent-runtime.sh --offline`. Production modifications are processed only in existing Provider services and settings page events, no front-end layout changes, and no Agent life cycle changes. Component testing uses real UI, service, and SharedPreferences test storage, with a native configuration/network response as a MethodChannel stand-in; it cannot be claimed that each real model vendor and Android restart persistence have been verified. Final APK and installation records are shown in the PR summary.

### 7.10 2026-09-05: Tool work card reflects actual input and results

Users report that ClawBot does not see the work card when they produce HTML, and the display after reporting errors is not consistent with the actual situation. This time only repair the projection of the existing Provider → ACP → shared reducer → tool card, and no additional agent, status machine, protocol, automatic replay or page exit execution strategy.

- ClawBot originally only reported the work card when the model returned completely and began executing the tool. The existing callback chain is now forwarded to the provider with an ID/name tool input, using the official `tool_call(status=pending)` and `tool_call_update` with the same ID. Incomplete input is not performed; the real execution is reported to `in_progress`, and the real tool results determine `completed`/`failed`. Show that multiples have 300ms of updated tempo, without truncating input or limiting model generation.
- The front end no longer interprets all `pending` as waiting for approval. Ordinary pending displays "in preparation", and the actual approval request is still the responsibility of the original ACP permission request card. Remove special branches of the file card-hidded status label; there are no HTML-specific branches.
- When the flow `rawInput` is not yet complete JSON, the original display of the entire event package, the follow-up may retain the old parameters; now the input string is displayed as it is, the same card update, the full JSON and the tool results continue to go to the existing parser.
- Remove the shared reducer at the end of the prompt to supplement the "successful" inference of the unfinished tool. The success/failure results received remain unchanged; cards that have not received the result of the tool are displayed using an existing "interrupt" display, without claiming that the file has been written, and does not generate a new tool to terminate the protocol event. The official prompt response/error/deceles is still the only execution boundary to which it belongs.

The persistence regression has been maintained in the original test file, and the unified entrance is still `scripts/test-agent-runtime.sh --offline`:

1. `AgentOrchestratorTest`: real Http client, cumulator, orchestrator, ACP bridge series, SSE has not yet ended to assert that the pending card appears; partial input is not executed; normal completion is performed only once; breakage/Cancellation is not performed, no replay.
2. `AgentLlmStreamAccumulatorTest`/`ClawBotAcpPresentationBridgeTest`: Parallel input to keep the original ID, do not fabricate no ID card, with sparsely updated, tool failure, after completion of the replay does not revive; the existing Responses name recovery test also checks the stream name.
3. `agent_event_reducer_test.dart`/`agent_tool_summary_card_test.dart` Enter one update and message serialization recovery; official end/call/reporting does not convert the unfinished tool into a successful one; the file card preparation status is visible and not falsely claimed to be being written or waiting for confirmation.

The above key scenes are first re-rescheduled and repaired by the red test. The final local set: JVM 491, Flutter 461, Node 52, WebChat 12 items passed, WebChat typecheck/build passed. SSE and the tool execution side are deterministic stand-ins; message serialization recovery is not the same as true machine database/process recovery. The phone is not connected, the actual ANR has not been verified, the actual provider error frequency, and the departure of the page continue to be carried out, and the automatic test is expressed as these problems have been resolved.

### 7.11 2026-09-05: Content integrity and high quota configuration (alternative machinery removes all upper limits)

The latest user decision: there must be a maximum when the maximum amount is as high as possible, giving priority to the use of official capabilities; the lost content that has been eliminated is not recovered. It is not written as infinite, nor is it deleted the read range, operating system permissions, valid data verification, or the official ACP request parameters that the user actively selects.

This actual amendment:

- The Office preview originally only reserved Word 24 segments/240 characters per segment, Excel 3 table/20 rows/8 columns/48 characters per grid, PPT 8 pages/8 lines per page/160 characters per line. Remove the content discard logic in these parsers; the real ZIP document function test validates all paragraphs, cells, and end page content without changing the page layout.
- `file_read`, `skills_read`, Normal and Shizuku terminals read no longer advertised or applied custom `maxChars` truncated, and the old call would not truncate the body even if it was carried. The file explicit line range/defection is still query semantics. Removes the SharedHelper truncated function that no one uses.
- Remove the `AgentEventAdapter.compactToolResultContent` and tail omit/offload encapsulation, orchestrator directly using the full tool result. Previously, although the default branch was not truncated, there were still old implementations that could be re-enabled.
- Remove the local rejection condition for the Agent user profile of approximately 1 million characters; do not change the configuration attribution or user editing portal.
- Platform embedding no longer restricts response 2 MiB, vector 8,192 dimensional. Retain non-empty, limited numerical checks; do not modify memory API or have memory data. Real response resolution tests cover responses over the old limit and 8,193 dimensional vectors.
- The Codex custom model directory is still generated as officially required `truncation_policy` without deleting the required field. From fixed `bytes / 10000` to `tokens / contextWindow`; the amount follows ProviderModelOption.contextLimit, and the missing is followed by a 272,000-token fallback value. The 128,000-token model corresponds to the equivalent tool output. The fallback does not mean that the unknown provider really supports 272,000 tokens and should be configured for capacity according to the actual model. Users can use the official `tool_output_token_limit` explicit coverage, and the adaptation layer does not create a new restriction agreement. See [Official configuration reference](https://learn.chatgpt.com/docs/config-file/config-reference) and [Types of official model catalogues](https://github.com/openai/codex/blob/main/codex-rs/protocol/src/openai_models.rs). Increasing the amount may be faster than the context, without ensuring that the tool results and the entire history can enter a single model request at the same time.
- Delete the orchestrator's `TerminalTurnRequestFailure` repeated error wrapping and the second termination branch. The original exception is returned by the existing outer error path, and the request to which ACP belongs is still responsible for ending; the rules for prohibiting replay after cancellation and output remain unchanged.

Persistence detection portal:

```bash
node scripts/audit-agent-capability-limits.mjs
node scripts/audit-agent-capability-limits.mjs --json
bash scripts/test-agent-runtime.sh --offline
```

The scanner directly traverses the app, assists, baselib, ReTerminal, ui/lib, webchat/src, not affected by the ignored rules of Git for runtime/; the scan results are candidates to be reviewed, and the regular match number cannot be treated as a confirmed limit or manual verification has been completed. This round of scanning was available with 1,515 candidates, including protocol judgment, timeout, UI typography, hash capture, and disposal implementation.

Review items that have not been processed cannot be declared "all capability limitations have been removed": voice input/audio response size policy; package size/number of files in the old SandboxPluginPool/Question quota and whether there is still an access to the entry; historical tools compress the private dead code; WebChat (e) The maxChars parameter; error display of 400 characters omitted; harness's own skill catalog limits and model capacities. According to the latest decision, you should first confirm the owner and accessibility, and then give priority to the official or user configuration, rather than bulk deletion of require, timeout, permission check, or UI maxLines.

This validation result: Node 56 items of the unified script and JVM 494 items (45 test classes) passed; office Flutter 6 items passed; `git diff --check` by passing. Codex directory test first failed due to old bytes strategy, modified and passed; the embedding cross-border response test first fails and passes. Without running the real Provider, the real machine installation, or the full Flutter/WebChat regression, there is no claim that the installed version on the phone has changed.

### 7.12 2026-09-05Remove six additional strategies for reviewing findings

This section amends the decision in 7.10 to "Unify the Unfinished Tool to Show Interrupts"; the end of the request is no longer inferred as the result of the tool termination.

1. The ClawBot configuration no longer writes dead inference gears, nor does it turn off thinking by default. The current Provider model directory reasoning only has Boolean capacity and does not have a specific gear, so it does not falsify the thought_level option; the model request does not fill in the reasoning override, and the Provider uses its own default values. External ACP configOptions actual declaration of Harness is still fully displayed. Removes the old normalizeClawBotReasoningEffort that doesn't have a runtime call that drops max/xhigh to high.
2. The model selection is persisted with the existing AcpAgentProfileStore press sessionId, with Provider identity. load/resume Reads the same session configuration when initialized, and does not take the choice of another provider with the past. The existing unbundling path of session/delete cleans the configuration at the same time. First confirm that the configuration is legal and persistently successful, and then update the memory value; no configuration replayed, auto-reopening, or new life cycle.
3. Create, restore, and initialize no longer call /models. The ModelProviderConfigStore read-only Provider editor is already cached, checking profileId, normalized address, and revision; if it does not match, the old directory is not used. The binding model can still be started, and the directory refresh is responsible for the original Provider setup entry. No additional model cache was added.
4. share reducer Removes the function that batches the status of the tool card at the end of the request. Retain the most recent true instrument status and results; the end of the request is still projected by the original prompt response path, without complementing the tool success/interrupted. The explicit user cancellation path and the termination of the real tool update are not within this batch rewrite.
5. Incomplete tool call errors are no longer fixed claiming that "an automatic retry has been made."The actual retry is still only responsible for the existing HTTP layer under the conditions allowed, and the wrong copy is not fabricated for it.
6. HttpAgentLlmClient removes single-element model candidate loops, single-element request variant loops, re-throwing anomalies only, and StreamRequestVariant. Directly resolve a configuration route, encode a request, and call an existing transmission; retain the official function name compatibility of the Responses and the real transfer retry. The original variant function test is replaced by the actual HttpAgentLlmClient request capture test, which is field-by-field to compare the true content and the assertion is sent only once.

The maintenance entrance is still `bash scripts/test-agent-runtime.sh --offline`. New/adjusted use case coverage: default does not forge inference ability, configuration storage re-opening and session isolation/delete, Provider directory version failure, real request fields and times, and the results of unfinished tools after normal end/error/cancellation are not falsified, and error copy is not retredled. Configure persistence tests using the Reopenable SharedPreferences test implementation; it is not equivalent to the acceptance of the real killing process.

This execution `bash scripts/test-agent-runtime.sh --offline --skip-webchat`:JVM 504 items (47 test classes), Flutter 468 items, Node 58 items passed, `git diff --check` passed. Not running the real Provider request, WebChat acceptance, APK installation or real machine process recovery; unit test stand-ins are not validated for these end-to-end scenarios.

### 7.13 2026-09-05: Removes old state ruling and duplicate error messages

According to the existing Conversation → ACP Session → Request → Item ownership to converge downwards, this time only two, no new life cycle, retry, or error de-re-layering:

- Remove the reducer. `state_change` / `state_update` Projection, with usage compatible read, and `thread/started` / `thread/status/changed` A decision on the initiation, termination and failure of the request; delete the coordinator's task unbundling judgment for thread status and the state resolution function that is no longer in use. Unprojected updates are no longer considered as content that requires the request to be attribution; existing unknown updates processing does not initiate or end requests. The standard usage/config/title update still goes to the original entrance.
- Regular chat catch only calls the already `applyAcpPromptResponse`, deletes the page's `isAiResponding` ruling, additional unregister branch, and inserts the "Sorry, send message failed" message insert. Request the owner's existing task identification to continue ignoring the cancellation/post-end of the late anomaly; the failure of the background request is still in the original session. No new error messages have been added to the mechanism.
- This deletion is not equivalent to all old event compatibility removals; other old item/turn inputs are still pending independent review and are not expanded with this modification.

Durable regression: `chat_conversation_runtime_coordinator_test.dart` adds 9 new combinations (3 old state entry × normal end/cancellation/failure), validating old running/idle/failed/cancelled does not affect the current request and task binding, the real result still ends the request and the duplicate result does not add new messages; `chat_architecture_test.dart` Adds that the page no longer inserts the second wrong source code constraint. A total of 10 failed two types of inspection before the modification was changed, and the change was passed. The old reducer test instead validates the state that the request cannot be started, and the idle does not end the thought that is being output.

Repeatable execution (in the ui directory, Flutter does not use the local absolute path when PATH):

```bash
flutter test test/features/home/pages/chat/chat_conversation_runtime_coordinator_test.dart test/features/home/pages/chat/chat_architecture_test.dart test/services/agent_event_reducer_test.dart test/services/agent_runtime_service_test.dart test/features/home/pages/chat/conversation_manager_lifecycle_test.dart
```

The above 331 items passed, and these test files have been included in `scripts/test-agent-runtime.sh`. Additional Node contract 41/42 by: Provider cache test still disables `refreshAndGetModels` with full file, conflicts with the current configuration refresh implementation, this time without modifying the configuration path or relaxing the test. `flutter analyze` failed to start due to the lack of analysis-server snapshot on the machine; the direct Dart analyzer is operational. Not running the real machine, the real Provider request, or the APK installation; this does not claim to be the complete acceptance passed.

### 7.14 2026-09-05: Finality decision belongs to the existing ACP request owner

This section continues with 7.13, without creating a new protocol, reducer, life cycle class, or error de-relayering. The current request terminal returns the value/toer request exception from `session/prompt`, and the existing explicit ACP cancellation path enters the coordinator's `applyAcpPromptResponse`, which is then projected by `reducePromptResponse`. The reducer's `_completeTurn` is only called in this place.

Deleted:

- Flutter Completion/failure ruling of `turn/completed`, `turn/failed`, `thread/closed`, general `error/willRetry`; the old `kind:completed/error` is no longer converted into these private end states. The old end-state also no longer triggers a "missing turnId" compatibility warning. Retain the old content read without giving it permission to end the current request.
- Coordinator unbundled the branch by notification, and a compatible function that can end the local request based on missing id guesses.
- The agent sends catch, another regular chat Agent flow catch, and the pages in `handleAgentError` insert the error message, untie, and press `isAiResponding` to determine how to end the path. Preparation errors without activity requests only show toast and do not change a set of life cycle signs. An error that has a request is left to the existing coordinator to verify the task.
- The remote Kotlin notification by thread status, turn complete/failed, error, or thread closed to clean up the branch of the request; functions that synchronize/clean up active requests when reading thread snapshots; prompt finally repeat final state cleanup. The real return/anomalous path continues to release resources, and the connection is closed and the existing request cancels and disconnects.
- The page listens for private completion of the branch of the Plan mode and the corresponding id set; the existing closing behavior is followed by the awaited prompt response.

Validation: Expand existing coordinator matrix to 9 old input × 3 real request results, a total of 27 groups, covering the old running/idle/failed/cancelled, willRetry, the old kind:error/completed do not preempt the current request, the real failure is displayed alone, and the repeated results have no side effects. The 12 old end-state use cases for the first expansion failed before modification and passed after modification. Other content, history, session isolation test completion steps to use the real `reducePromptResponse` / `applyAcpPromptResponse` Instead of reviving the old completion notice within the test. The new source code constraint guarantees that the reducer has only one completion point, the page does not insert a second error, and the remote notification and snapshot do not clean up the current request.

Persistence use cases are included in the existing test entry of `scripts/test-agent-runtime.sh`. This directed execution of 8 Flutter test files a total of 385 passes (5 files of 7.13, plus `chat_bot_sheet_acp_test.dart`, `agent_tool_summary_card_test.dart`, `agent_tool_transcript_test.dart`); Android `LocalAcpRuntimeTest` 30 items, `RemoteCodexAppServerSessionTest` 3 items passed, Gradle build successfully; Dart Direct analysis without error, there are still warning/info; `git diff --check` by passing. The Node contract is still 41/42, and the original Provider cache asserts that the conflict was not handled, and does not claim that the full warehouse check passed. Without the installation of the phone, the real Provider conversation is not performed, and the failure frequency on the phone cannot be claimed to have decreased.

Scope Note: This unified is the final decision of the current request, and does not announce that all old item fields, remote management interfaces, and historical import implementations have been removed; these residual compatibilitys do not regain the right of final determination of the current ACP request.

### 7.19 2026-09-06: Parameter read and write competition and persistent interaction regression during refresh

- Repeat path: Open the model directory → The request has not returned → Returns the parameter page → Modify the Boolean switch. The original implementation only model lines checked `_loading`, the switch and `_save` were not checked, allowing for refresh and saving simultaneous updates of the same configuration snapshot. Now the unified reuse panel has `_loading`; no new sessions, retrys, or life cycles are added.
- `acp_config_button_test.dart` adds a slow refresh return for prohibited write and recovery, explicit reload after first loading failure, late success/failure response test after leaving the page. Failed before the test was repaired and passed after repair; the entire document 12 was adopted. The first load reload is already available, and there is no additional aggravation test entry or automatic retry in this round.
- Incorporate the configuration panel test into `scripts/test-agent-runtime.sh` to avoid missing long-term regression after only running alone. Adapter, configuration management, and Profile persistence in three JVM test classes with a total of 53 passes; agreement agreement 43 approved; debug APK was successfully built. These are local automations and are not equivalent to mobile phones or real external Harness acceptance.
- The extended regression command `bash scripts/test-agent-runtime.sh --offline --skip-gradle` passes: Flutter 554, Node 59, WebChat 12, and WebChat typecheck/build. JVM uses the above three directional test classes, without claiming full Android test; offline runs without calling the real provider.
- The unsolvable must be reserved: `LocalAcpRuntime.resumeThread` to the `refreshConfig` of the existing session currently only calls to the ClawBot to load the refresh; other Harness returns the session configuration in memory. Therefore, this round of UI fix cannot be described as "all Harness real-time refreshes that have been fixed."Follow-up need to verify the official configuration update/session loading behavior according to the negotiation ability, can not add universal refresh RPC out of thin air, can not secretly restart the process.
- The user's mobile phone "first time refreshed the direct error" has not yet obtained the device log, and cannot be identified as homologous with this round of competition. USB and wireless ADB have not found the device, has not yet covered the installation and real machine recovery; after restoring the connection, use `adb install -r` to preserve the user configuration and history.

### 7.18 2026-09-06: The editable configuration no longer interrupts the Agent or uses the old boot snapshot

Implementation Direction: Reuse command/arguments/environment with existing custom ACP profile, as well as Harness's own JSON/TOML/ boot script, without increasing the hot loading plugin framework, configuring the DSL, or private Agent protocol. The user can point the custom profile to the startup script in the workspace, after which Agent can modify the script and the official profile with an existing file/terminal tool; the profile initial selection is still done with the existing Agent settings, and no Agent self-management tools have been added. The custom script must actually start a ACP compatible process. No non-protocol logs are output at stdout. A self-managed provider profile should not be described as an automatic inheritance shared provider.

This modification is the host path shared by all the built-in configuration writers:

- agent/config/write and rollback Save configuration, check expectedRevision, record existing audit/encrypted snapshots, and no longer actively disconnect or clean up the current request. The running process continues to use its own startup snapshot; when the configuration is hot loaded by Harness depends on it, and the host does not commit to the next message to apply immediately.
- Delete acpLaunchEnvironmentCache across the process, and re-read the file the next normal start, and Agent is no longer obscured by the old environment snapshot after modifying the file directly. No file listener, poll, or automatic restart. Direct file editing does not automatically obtain a revision/audit record of the host API.
- The configuration write reads only the existing Provider directory cache, does not initiate additional /models network queries, and avoids saving the configuration blocked by unrelated directory requests.
- Fix 7.17:OpenCode's enabled_providers to provide a shared Provider default when missing, retaining the list explicitly specified by the user/Agent and the permission configuration; do not force the user strategy.

The necessary configuration revision checks, private file permissions (umask 077/chmod 600), path checks, audit, and encryption snapshot retention. The official format converter still has a built-in implementation, and this time it is not claimed that all Adapter has been externalized; the root causes of the Provider hot refresh in the external Harness run and the first generic "error" have not been fully verified.

Persistence verification: The existing Node contract adds the source code constraint of "not due to configuration write/roll-out termination request, does not cache the old start environment, and requests the model directory when the configuration is saved", and fails before modification and passes after modification; this is a source code constraint that does not imperse real process testing. AgentConfigAdaptersTest increases the true configuration generation function to verify the retention of the user provider selection and permissions field; both the multiple Adapter format and profile persistence tests continue to be performed.

### 7.172026-09-06: Model empty directory click and OpenCode Provider mapping

Harness, such as the user report OpenCode, displays its own provider, refreshes the error the first time, and appears the second time. This time, two reproducible issues have been locked and fixed, without equating them with the full root cause of the generic error:

- AcpConfigPanel was originally allowed to be expanded only if options were not left, so the model directory could not be triggered by an empty time update. The model select allows the empty directory to click, continue to call the existing refresh and return the configOptions in-sits update with no automatic retry or new cache.
- prepareLocalAcpLaunch originally fixed the Provider directory to empty, and the OpenCode writer wrote only the default model. The boot is instead read the cache that already has and matches the Provider revision, and the cache loss can still be started by the binding model, without turning the network directory query into a startup condition. The directory content is added to the existing start environment cache key, to avoid changing the directory with the Provider after the use of the old generated results; OpenCode The model written to the current directory, specifies the clawbot Provider mapped by the adapter by the official enabled_providers, not the Flutter forgery option. Retain model details in existing configurations, headers, and other settings.

Reference: [OpenCode enabled_providers](https://opencode.ai/docs/config/#enabled-providers). This field controls the Provider selection of the Harness, not the tool or agent capacity limit; harness, which the user configures on their own and does not have a shared Provider mapping, should not apply another provider.

Regression first red and green: acp_config_button_test Adds an empty directory for the first time to retrieve the model scene, 8 items passed; agentConfigAdaptersTest adds actual launchConfigWrites output directory validation, 36 items pass. There is no real machine connection, and no specific exception of the "first display error" has been obtained; no other configuration thermal updates for Harness have been proven, nor have the refresh been made by closing/reopening the session. The current external Harness on-temport Provider hot refresh still needs to be independently verified according to the official capabilities it actually supports, and cannot be claimed to solve the problem in its entirety. The test is left in the existing persistent test file.

### 7.16 2026-09-06: Show time and end time at the end of the reply

In addition to the increased time and local end time in the existing ctx background bar, the narrow screen uses Wrap line change, and the end time Tooltip provides the full date. The metered caliber is the host beginAcpTurn that receives the clock time that is sent to the real end of the prompt, including preparation, tools, and waiting for user input, not the model's pure generation time. Reuse the runtime time record container, in the only completed entry durationMs/endedAt Write the last text reply. turnUsage Recovery along the existing message serialization and historical preservation; no new timers, protocols, or life cycles are added. The cancellation/failure uniformly labeled "End to" does not imply success. No start record, no text reply, or old historical missing fields without incalculation; the clock does not regress when negative.

Persistence Test: Added message_bubble_timing_test Covers/no ctx, narrow screen and serialization recovery, old history without falsifying dates; coordinator Overwrites success/cancellation/failure, late end-up without new requests, late usage merge, and actual history writing field retention. A total of 285 targeted tests (including reducer) were passed, showing that components and new component tests Dart had no problems. The new test has been connected to scripts/test-agent-runtime.sh. This is not a full warehouse test or real machine acceptance, does not cover the known PR full number of failures.

### 7.152026-09-05: Real-time Markdown No longer waiting for the request to end

The root is on the display side, not ACP missing the life cycle: `StreamingText` replaces the table with an equal width `Text` preview at `isFinal:false`, and splits the Markdown prefix and tail by pressing `markdownRenderedLength`, and hides part of the table candidate. The table preview strategy can be traced back to 2026-07-03 of `eb1a3967e3f30572e91699d8d6b36f00eb09ebc6`, which is not the logic of the new introduction of this final state; old tests even require that the output does not exist at the end of the day. `Table`.

This time, the above preview, split, and tail hidden branches are deleted, and the current full text is directly handed over to the existing `ClawBotMarkdownBody`. Re-installation `flutter_markdown 0.7.7+1`'s `didUpdateWidget` The data change re-parsing mechanism does not increase the parser, dependence, flow protocol, or complete judgment. The legal head and the separated line can form a form after arrival, and the subsequent lines continue to be updated; the content of the form does not yet constitute a display of ordinary text and is not hidden on the grounds of "suspected repetition" or "not yet completed."The old `markdownRenderedLength` parameter is reserved for compatibility with existing calls, but no longer controls Markdown splits or waits.

Boundary basis: [ACP Prompt Turn](https://agentclientprotocol.com/protocol/v1/prompt-turn) content updates and requests complete division of labor, [GFM Form Grammar](https://github.github.com/gfm/#tables-extension-) and currently installed [flutter_markdown](https://pub.dev/packages/flutter_markdown) update implementation. ACP is responsible for the execution state, and the Markdown component is responsible for the layout of the current text; the end of the request is not a form rendering condition. Preserve existing formulas, resource links, select copy, and Markdown extensions without claiming that all custom Markdown syntax has been removed. The package has been stopped for maintenance, but relies on migration not to mix in this repair.

Persistence verification: First change the old preview test to "Request is not over and there is a real Table", before modifying the production code failed, and then passed. Adds a step-by-step input header/separation line/two-line data/following text, list, and code block scenarios that override old offsets null, 0, and 8; verify that the final state is before and after and the text is replaced, and the end line of the 200-line table is not lost. Two old tests requiring the incomplete text to be hidden instead of requiring the content to be retained. A total of 37 new use cases and existing formulas, select replication tests; session coordinator, reducer, overlay, tool summary card, and tool record a total of 313 passes. The relevant rendering test has been connected to `scripts/test-agent-runtime.sh`, directly Dart analysis of two modified files without problems, script syntax and `git diff --check` through.

Repeated rendering regression: Execute `flutter test test/widgets/streaming_text_test.dart test/widgets/clawbot_markdown_body_math_test.dart` in the `ui` directory. This time, no full warehouse acceptance, real provider dialogue, mobile phone performance test or installation were performed; the 200-line use case only validates the component tree retention content and does not represent a guaranteed frame rate at any length. It still uses full snapshots of existing components to re-parse, without adding private throttle or truncated rules.
