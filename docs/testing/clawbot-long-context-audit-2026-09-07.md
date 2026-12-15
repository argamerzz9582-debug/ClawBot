# ClawBot long context link check

## Scope and Evidence

Check time: 2026-09-07. Source code baseline HEAD `64ad2b15c` plus current workspace changes; the workspace contains other unsubmitted work. This round only adds to this report and no modified production implementation.

User reports the latest version of the error: `Input length 1119534 exceeds the maximum length 1048566`, HTTP 400; session `b5ff96a0-10f6-4787-a89f-6157fed1abdf`,turn `ac27672a-26cd-4f3c-9e9f-92da89a2f14a`.This proves that the server rejected the over-limit input, but did not request the text, usage and specific model information, could not determine the length of the service unit, and could not determine which of the following gaps triggered this request.

The range is the ClawBot model loop, history and compression, tool results, subtasks, and client capacity configuration and display. The external ACP agent's own model loop is still responsible for them.

Ownership: The original history of Conversation continues to be visible to users; `ClawBotAcpConnection` is responsible for ACP prompt; `ClawBotAgentExecutor` to create a ClawBot executor; `AgentOrchestrator` holds this round of model messages; `AgentConversationContextCompactor` and `AgentConversationHistorySupport/Repository` are responsible for abstracting and persistence checkpoints. Repairs should extend these entry points without adding a ACP lifecycle, automatic replay, or private adapter.

## The recognized gap

| Priority | Location | Confirmed Acts and Consequences |
| --- | --- | --- |
| P1 | `agent/runtime/AgentOrchestrator.kt:156`、`:253`、`:692` | The first request is to use memory.snapshot directly; the compression is only called after the successful response, and the tool results are then added to the message. The first time history has exceeded the limit, or the tool results so that the next request cross the line, there is no pre-budget check. |
| P1 | `agent/conversation/AgentConversationContextCompactor.kt:273` | promptTokens is empty and returns the original text directly. Even contextTokens has a value that cannot enter the check; services that do not provide usage do not have a local budget. |
| P1 | `agent/conversation/AgentConversationHistorySupport.kt:483`、`:524`、`:460` | The auto-run window and the persistent candidate are divided by the last user message, compressing only its previous history, and retaining the final user message and the entire content of the later content when reconstructed. Continuous accumulation of completed tool fragments for a single long task; there may be no candidate at all when there is only one user message. |
| P1 | `agent/conversation/AgentConversationContextCompactor.kt:391`、`:421` | Both manual and auto-compression will be sent to the summary model once and for all the to-compress content. Without this entry in batch control summary request size, the over-limit history may cause the compression request itself to fail. The summary results also do not have a clear target length or reconstruction of the budget. |
| P1 | `agent/conversation/AgentConversationContextCompactor.kt:308`、`:327` | Automatic abstract failure/empty summary returns null, and the upper layer continues to use the original messages; no follow-up request is still available. Cancel exception correctly continues to be thrown without error submitting a summary. |
| P1 | `agent/runtime/SubagentDispatcher.kt:185` | ClawBot sub-task reuse AgentOrchestrator, but Input not passed contextCompactor and conversationId for null. The Pst. child task has no contextual compression; it cannot be repaired directly from the persistent checkpoint of the parent session, otherwise it will pollute the father's history. |
| P2 | `agent/runtime/AgentEventAdapter.kt:113`、`:177`；`agent/tool/handlers/TerminalToolHandler.kt:355`、`:403` | Existing de-weighting eliminates only the exact same previewJson/rawResultJson. The terminal results can still be carried with both rawResultJson and terminalOutput; session reads return the full transcript. The model results portal does not have a unified general budget. File paging is only bound to one time file_read Can not restrict multiple files, terminals,MCP Cumulative volume with sub-mission results. |
| P2 | `agent/conversation/AgentConversationHistoryRepository.kt:495`、`:826` | The DB paging results are all added to the List, and then press the summary cutoff to construct the prompt. The query paging is not equal to the total memory boundary; the long original history still has memory costs when restoring/selecting a compression candidate. |
| P2 | `ui/lib/features/home/pages/chat/chat_page_model_context.dart:764`、`:39` | The normal chat model information refresh/selection path will write promptTokenThreshold as the model contextLimit, without distinguishing between the user-defined trigger value and the model hard capacity. Custom lower values may be overwritten by this synchronization path; this is the configuration write behavior confirmed by the source code, and the real machine has not yet been restored. |

## Capacity and display check

- The compressor takes a smaller value for the known model capacity and storage values, which is already properly protected; when the model capacity is unknown, it falls back to 128,000, which cannot be regarded as the actual hard limit of the server.
- Automatic triggers the use of capacity reduction reserve; the maximum reserve is 16,384. The fixed margin cannot prove that the next new tool result, picture and output budget can be accommodated, and it needs to be checked by the request to be sent in combination with the actual.
- The general model request `maxCompletionTokens = null`; the compressor call also does not explicitly pass the summary output budget in this entry. The current reserve cannot be equated with the actual model's maximum output setting.
- The image enters the model message by structured image_url. The number of bytes and visual tokens of JSON/Base64 are not the same amount, and cannot be impersed as the exact number of tokens with a uniform string length.
- There is a logical fact that the prompt + completion / total count takes a larger value, and there is overflow protection. This still reflects only the requested that have been completed. The input bar shows that usage does not mean that the next request has passed the budget check.
- No evidence of an additional life cycle is found to address these issues. HTTP 400 is itself an input rejection, not a proof of the image rendering crash.

## Recommended repair order and acceptance criteria

The user's follow-up clear requirements: priority reuse mature compression realization, not self-development. The following entries define only the behavior and acceptance criteria to be met and are not used as a solution for developing compression algorithms from scratch. Selection, compatibility check and minimum integration should be modified before production; long-term return to the entrance see `conversation-regression-index.md`.

1. Check the actual pending context before each model request in an existing loop, including the first history and the results of the tools just added; clarify the difference between true usage, estimate, model hard capacity, and user-triggered values. The tool schema, system prompts, attachments, and output margins are all counted into their respective budgets, and not all JSON bytes are used as text tokens.
2. Extend the existing compression window so that the tool calls and results that have been completed in the same turn can form checkpoints. Retain the current user request, unfinished calls, and the required execution status; persistence recovery should also use the corresponding checkpoint, the original chat record is not deleted, no replay tool.
3. The summary requests to be processed in batches on a budget basis, limiting the target size of the summary and reviewing the context of reconstruction. When the compression fails, the original text that has been confirmed to exceed the limit cannot be sent further, nor can the content be silently lost; use the error/cancellation path of the current ACP request.
4. Use the same model budgeting capabilities for the running memory of the ClawBot subtask and keep the parent-child context isolated; terminals/MCP Such large results are retained through existing tools/document capabilities. Do not use the tool name for special cases.
5. Separate the configuration semantics of model capacity with user thresholds and optimize historical queries after summary cutoff; do not change the rules of the reservation of complete chat history.

Tests to be supplemented: no usage, recovery is over-limiting, the result of a single tool suddenly enlarged, the same user task multiple tools cumulative, parallel tool accumulation, summary request is also exceeded, summary is too long/failed/cancelled, the model is switched to a smaller capacity, the sub-task independent budget, the compression restart and continue to work. Each need to check the full tool pairing, the current request reservation, the historical integrity, and no duplication of execution; the final acceptance of the real service also needs to confirm the length unit and effective capacity.

## This round of verification

Implementation:

```sh
./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest \
  --tests 'com.clawbot.ai.agent.AgentConversationContextCompactorTest' \
  --tests 'com.clawbot.ai.agent.AgentConversationHistorySupportTest' \
  --tests 'com.clawbot.ai.agent.AgentOrchestratorTest'
```

Result: 106 passes (8 + 39 + 59), 0 fails. They prove that the regression inspection of the existing behavior has passed, and do not prove that the above-mentioned over-limiting gap has been repaired.

Previously, the image/file simulator use case verified the read, original graph hash, display, and life cycle; the controlled Provider does not simulate the hard input cap of the service, so it does not constitute a long context for spillover acceptance.

This round `adb devices -l` does not have a connected device. Status: **The source code check is complete, the gap has not been repaired, and the real machine is verified**.
