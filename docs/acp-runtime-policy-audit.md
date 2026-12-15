# ACP Runtime policy audit record

> **Historical Archive (2026-09-05)**: This document saves the 2026-09-04 periodic judgment and is not used as the current implementation or acceptance standard. The conclusions in the text "retain length renewal/missing tool recovery" and "retaining terminals, attachments, configuration files and historical hard ceilings" have been replaced by subsequent modifications; these strategies should not be resumed accordingly. Current implementations, validation boundaries and recommendations are based on [Latest Review Records](acp-runtime-minimal-refactoring-conclusions.md) and [0.6.1 PR summary](pr-0.6.1-acp-ux.md).

Date: 2026-09-04

Branch: `codex/release-0.6.1`

## Conclusions

What is removed is the agent business strategy that we added on top of ACP, not the necessary protocol capability of ACP. ACP Allow it yourself once. `session/prompt` Multiple model and tool exchanges within the same turn, with Agent returned to official `PromptResponse`;It does not require the client to terminate prematurely with fixed model wheels, fixed tool calls, or fixed context recovery times.

"No Agent Policy Cupp" does not mean that the device allocates memory indefinitely or creates an infinite process. Process cancellation, permissions, workspace isolation, protocol verification, and the underlying resource hard limit remain the device's runtime responsibilities and cannot be removed.

## This Deleted Record

| Completion of items | Original realization | Source/cause | Treatment results |
| --- | --- | --- | --- |
| Model call round number upper limit | `maxModelRounds`, default 16, generate local errors after reaching | commit `2f197281f986dcccdef4962cfd95d5823f2aa83a`,2026-08-30;At that time, it was used to prevent model repeated hair tool calls | From `AgentOrchestrator.Input`, set up storage, perform loops, and test deletions; the loop ends with a termination response, cancellation, or real error of ACP/Provider |
| Local completion token upper limit | `maxCompletionTokens` defaults to 16384 and is injected by the local agent | the same commit; this is a local request policy, not a ACP lifecycle request. | Agents no longer inject local token caps; the protocol model still retains fields that can be explicitly provided by Provider/Agent |
| Context Recovery Wheel Configuration | `maxContextOverflowRecoveryRounds` | commit `051eb54429c5d72d06e8c4001dcfd0b1d032fa95`, 2026-09-02 put the policy into Runtime Settings; the initial contextual compression/recovery capability comes from commit `5517380aa3e3d08637f5aa1e230715a725a0cbe`, 2026-08-13 | Delete configuration, automatic summary substitution, overflow retry, and no-progress fingerprint. Provider overflow ends the current prompt directly; only the user explicit `/compact` can request a history. |
| Length Renewal Number of Renewal Configurations | `maxLengthContinuationRounds` | 2026-09-02 with Runtime Settings | Remove the local maximum number of times; receive `length` and continue the request when the content is already available until the Provider gives the termination result or the true error |
| Missing tool recovery configuration | `maxMissingToolCallRecoveryRounds` | 2026-09-02 with Runtime Settings | Remove the local maximum number of times; retain the ACP tool-call The recovery process required for pairing and completing the status of the skill |
| Tool Result Character Policy | `maxToolResultChars` and JSON offload/truncated branch based on it | 2026-09-02 with Runtime Settings | Remove the Runtime Settings injection and AgentOrchestrator policy truncated; tool explicit `maxChars` can still be used as a single request parameter |
| VLM Step Number/Reject Retry Strategy | `maxVlmSteps`、`maxVlmRejectedRetries` | 2026-09-02 with Runtime Settings | Delete Agent Runtime Settings to read and pass; VLM The tool itself handles only one clear tool request |
| File, browser, terminal Runtime Settings | Fields such as `fileReadMaxChars`, `fileListMaxDepth`, `browserMaxTabs`, `terminalTimeoutSeconds`, etc. | 2026-09-02 introduced JSON editor and MMKV configuration | Delete `AgentRuntimeSettings`, MMKV storage, JSON editor, Native/Flutter injection link and related tests |
| Terminal default timeout | Local 30-second default for a direct terminal session | Local Handler behavior, not ACP | Omiting timeout is no longer set by Handler; if the caller is explicitly provided before waiting for the specified time |
| The default value for browser parameters | Local defaults for scroll amount, scroll count, backbone depth, wait selector timeout | BrowserUseEngine's Local Convenience Strategy | Remove the parser by default; the action that requires these parameters must be explicitly provided, and the omission of the waiting time is determined by the browser execution environment. |
| Harness Parameter Default | DeepSeek Harness's default model, inference intensity, and permission mode | The value of the local adapter for easy startup | Deleted; missing values are given to the official configuration process of Harness/Provider, and the illegal enumeration value is now reported directly. |
| Private `turn/steer` | To be non-existent in ACP's `turn/steer` as an agent life cycle | Privately compatible implementation | The compatibility layer is reserved, but the return is explicitly not supported; old input can only be mapped to the official `session/prompt` / `session/cancel` No more creating a second life cycle. |
| Dart Built-in agent backpack list | `agent_mode_setting_page.dart` forge six agents when the native directory fails | UI Private data sources | Deleted; UI Displays only the native ACP catalog, and only the directory that has been loaded remains when it fails temporarily. |
| Vendor configuration branch in the manager | `AgentRuntimeManager` read/write Codex, Claude, OpenCode by Agent id | Direct business-based coupling Harness | Deleted; unified call to the Harness configuration converter via `AgentConfigAdapterRegistry` and `AgentConfigFileAccess` |
| Agent Configuration revision/audit/rollback | There is no concurrent version of the configuration read and write, and there is no traceable history | The lack of unified governance | Complementing the existing `AcpAgentProfileStore` boundary; snapshots with Android official encryption SharedPreferences, read and write support `expectedRevision`, add `agent/config/rollback` |
| Agent/Harness Contents and installation descriptions | `AcpAgentProfileStore`, terminal installation entry and Kotlin constant maintenance Agent/package/script | Private directory and installation logic are scattered in the business code | Migrate to `app/src/main/assets/acp/agents.json` and `acp/install/deepseek-harness.sh`; run-time only parses declarative directories, and the installation entry takes values from the directory |
| Harness Configuration Converter File Borders | Public `AgentConfigAdapters.kt` includes all vendor implementations at the same time | Public contract and manufacturer format logic coupling | Public documents only retain the contract/registry/Provider public mapping; each Harness converter moves to `AcpHarnessConfigAdapters.kt` |

## Keep records: These are not agent policies to be deleted

- `Conversation -> ACP Session -> Turn -> Item`, official `session/prompt`, `session/update`, `session/cancel`, `session/close`, JSON-RPC `$/cancel_request` responsibilities.
- A user request corresponds to a logical turn; requesting a retry cannot copy already visible text, reasoning, or tool intent.
- Permission confirmation, workspace/path isolation, Provider URL/API key check, key encryption storage, process cancellation, and exit recovery.
- Hard upper limit of the underlying resource: terminal output buffer 64 KiB/600 Protection,ACP Terminal buffer protection, attachment size and batch size limits, browser process/tag page lifecycle, plug-in sandbox boundaries, profile 1 MiB caps, history, and database write limits.
- The file tool itself: `file_read`, `file_write`, `file_edit`, `file_list`, `file_search`, `file_stat`, `file_move`. Deleted is the hidden Runtime Settings and default policies, not the file capability.
- The Transport idle/retry field can still be provided by a clear Transport owner or a single request; they cannot be re-emerged into a second Agent lifecycle, nor can they be silently replayed after the visible output.

What the above retention items have in common is that they protect equipment, protocol consistency, or data security, or are bound by an official/lower execution environment, not a product decision that "models think at most a few rounds."

## Something that has not been introduced this time.

No private protocol for Reducer, callback bus, or Agent has been added, nor has the deleted wheel number/timeout policy moved to another Kotlin file. The reserved Harness configuration converter only handles official configuration format mappings; agent continues to use the existing ACP boundary and explicit single request fields. Configure revision/audit/rollback to use the existing profile store boundary, not the second agent lifecycle.

The minimum access surface for adding Harness is now a directory entry: fill in the ACP startup command, package/health check, installation resources, and the optional configuration converter logo; the unknown converter follows the standard ACP by default and cannot modify the session/Turn life cycle. The independent Harness converter is added only when a non-standard configuration format is required.

## Verify the record

- `./gradlew --no-daemon --no-parallel :app:compileDevelopStandardDebugKotlin`: Passed.
- `./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest --tests com.clawbot.ai.agent.AgentOrchestratorTest`: Passed.
- `./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest`: by `BUILD SUCCESSFUL`.
- The global search confirmed that there was no residual `runtimeSettings`, `AgentRuntimeSettings`, `maxModelRounds`, `maxVlmSteps`, `maxToolResultChars`, `fileReadMaxChars`, `fileListMaxDepth`, `browserMaxTabs`, or `terminalTimeoutSeconds` old Runtime Settings reference.
- Configure read and write new `revision`, `audit`, `expectedRevision` and `agent/config/rollback`; snapshots are not written to regular SharedPreferences.
- `jq empty app/src/main/assets/acp/agents.json`: passed; the directory installation script reads the same resource by the test and does not copy the Kotlin installation script.
