# Compression of upstream control and historical attribution

Follow-up status: The user explicitly authorizes "first use Kotlin". Kotlin is ported to the existing runtime according to the upstream behavior here; for licenses and differences, see `../third-party/compaction.md`, and the validation results are shown in `context-compaction-fix-2026-09-07.md`. The "not yet integrated" description below is reserved as a selection stage record.

## Historical conclusions

Directly check `v0.6.0.3`(tag pointing to `8dc72e554`, 2026-08-31) rather than inferring from the impression:

- This version of `AgentConversationHistorySupport.buildRuntimeCompactionWindow` has selected only the content before the last user message; the reconstruction will retain the last user message and all the subsequent messages. The limitation that the same long task cannot be reduced is that there is an existing gap.
- This version of `compactIfNeeded` also relies on promptTokens, and the call occurs after a successful response, before the tool results are added.
- Older versions have `compactForOverflow` with up to one forced compression renewal request. `49b7b5205`(2026-09-05 15:54:59 +08:00) removes this recovery path; this is a change in protection capacity, not the first introduction of a compression gap for the same task.
- Compare the user's error text `Input length 1119534 exceeds the maximum length 1048566` with the previous version of 21 CONTEXT_OVERFLOW_PATTERNS with a match of 0. Older versions may also read other fields in the response body, but this error text alone cannot trigger its recognition. Therefore, it is not possible to promise to roll back to 0.6.0.3 to solve this error.

## Upstream source code reconciliation

### Preferred evaluation: Pi compression module

Fixed commit: `badlogic/pi-mono@7d8ab31a477ecc07b36f56ffcae58c79307a68be`. The source code license is MIT, and the integration must be retained with a declaration.

It already exists in [compaction.ts](https://github.com/badlogic/pi-mono/blob/7d8ab31a477ecc07b36f56ffcae58c79307a68be/packages/coding-agent/src/core/compaction/compaction.ts):

- `estimateContextTokens`: The last valid usage plus subsequent new message estimation; there is no usage when the current message is estimated.
- `findCutPoint`: Retaining the boundary according to the most recent content budget; you can slice in the same task and don't cut off the call pairing at the tool result.
- `prepareCompaction`: Separates older fragments of old history from current tasks, saving `firstKeptEntryId`, `isSplitTurn`, `turnPrefixMessages`.
- `compact` / `generateTurnPrefixSummary`: Separately grow the growth task in the fore-segment summary, retaining recent work to continue the task.

What should be reused is these existing code and tests, not just summary prompts. Its token estimate remains heuristic and cannot be precise about the promise of unknown hard limits for arbitrary services.

[Upstream testing](https://github.com/badlogic/pi-mono/blob/7d8ab31a477ecc07b36f56ffcae58c79307a68be/packages/coding-agent/test/compaction.test.ts) and `agent-session-compaction.test.ts` and `compaction-serialization.test.ts` can be used as behavioral comparisons. These tests have not yet been run or integrated in this project.

### Comparison: Gemini CLI Processing of over-the-top tool results

Fixed commit: `google-gemini/gemini-cli@85aca163f6c73ac6ce380b5447359146b8adcae4`.

[chatCompressionService.ts](https://github.com/google-gemini/gemini-cli/blob/85aca163f6c73ac6ce380b5447359146b8adcae4/packages/core/src/context/chatCompressionService.ts) actually contains: the budget of the results of the old tool, the large result saved to a temporary file and replaced it with a readable reference, the choice of a historical representation that can be accommodated for the summary, and the compression recounting and the rejection of the summary result larger than the original history. Here is a comparison of compatibility capabilities, and it is not decided to put together a second compression engine.

## Integration Direction and Clear Barriers to ClawBot

With Pi as the preferred reuse object, the original module is used to verify the scenario and the original upstream use case of "only one user task, many tool results", and then determine the Android integration method. Business ownership maintains existing `AgentOrchestrator`, ACP prompt, Conversation original history and checkpoints.

The specific access location is the contextual maintenance entry before each model request, and the save/recovery entry for the existing summary checkpoint. Replace the "trest truncated only before the last user message" with the upstream reserved boundary; the completed fragment of the current task can be summarized, and the most recent fragment is paired with the tool. The completed tools cannot be re-executed after recovery.

There is a real barrier to direct dependence: Pi code is TypeScript and relies on Pi message types, SessionEntry/session-manager, and pi-ai; the current loop of ClawBot is Android/Kotlin. It has not been shown that you can call directly without increasing the cost of running, and can not be said to be done by changing only one SDK.

The next implementation step should first verify the independent operation of the original module with the required boundary. If only Kotlin can be transplanted, it must be clearly marked as upstream porting, the version, license, original test input and differential verification scheme must be retained, and the reasons for the direct reuse cannot be explained; the algorithm cannot be redesigned with the "reference Pi". No additional Agent loop to start Pi in order to invoke the compression module, nor will it copy the recovery process that conflicts with the project ACP end state/retry rule.

Status: Upstream code and history check completed; the production integration is not completed, the excess limit has not been repaired, and the real machine is waiting for verification.
