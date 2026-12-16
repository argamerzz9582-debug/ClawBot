# ClawBot Kotlin Context over-limit repair

Status: Repair code, local testing, APK build, and emulator regression are completed; **Authentication of the standby machine**.The model information and length units of the original error service have not been obtained, so it is not claimed that the original mobile phone and the original service have been accepted.

## Sources of change and reuse

The Kotlin source code is ported without the introduction of the TS runtime or the second set of Agent loops. The upstream version, license, and port differences are shown in `../third-party/compaction.md`.

- `AgentContextBudget` port Pi usage + trailing messages Estimation and selection of tangents based on recent content budget; by tool call pairing, select the completed boundary, and the same user task can compress earlier fragments. Retain the original user request and system message.
- Multilingual estimation with Gemini CLI and budget strategy for the results of the old tool: the complete result is written to the existing workspace offload file, and the model gets the path retrieved by file_read and the end of the bounded excerpt. The original Conversation content is not deleted or overwritten.
- `AgentOrchestrator` maintains context before each request, including first history, no usage, and new tool results; the tool schema overhead is included in the budget separately. There is no automatic replay tool or ACP turn.
- `AgentConversationContextCompactor` The size of the review summary input and reconstruction; the summary output sets a clear budget. Failure, empty abstract, truncated, or rebuilt to stop the current request when it is too large, and do not continue to send the original known excess.
- `AgentOrchestrator` identify the explicit rejection of the server `Prompt exceeds max length` / `Input length ... exceeds ...`; if the request has not yet started output, only the existing compressor is forced within the same ACP turn and the request is rebuilt once. Do not replay when you start output, do not create a new turn.
- Existing Conversation checkpoints support completed toolgroup boundaries. Accept only the full, unique canonical tool/assistant match; log projection has not been submitted or has an identity ambiguity when it does not advance persistence cutoff, the original history reservation, the next load by the pre-sending check to remain in the context.
- The ClawBot subtask uses the same compressor factory, but conversationId is null and does not write a parent session summary; manual compression and access have both offload capability.

This time, there is no synchronization logic of the configuration of the model capacity and the user threshold, and no external ACP Harness internal loop is modified. Estimates are not accurate tokenizers; indivisible and too large user input will be clearly reported error, can not guarantee that any single input can be automatically processed.

## Long-term return to the local

144 directional JVM test passed, 0 failed:

| Category: Testing | Quantity |
| --- | ---: |
| AgentContextBudgetTest | 4 |
| AgentConversationContextCompactorTest | 11 |
| AgentOrchestratorTest | 60 |
| AgentConversationHistorySupportTest | 39 |
| AgentConversationHistoryRepositoryTest | 3 |
| HttpControllerCustomHeadersTest | 3 |
| HttpControllerResponsesTest | 24 |

Additional use cases covered:

- More than 1,048,566 controlled input limits: 400 when budget maintenance is not enabled; after activation, it continues to be successful, and the tool is executed only once. This test explicitly establishes a limit by text length, and does not assume that the original service also uses the unit.
- When the local token estimates below the threshold but the server refuses in another unit of length, the compound `Prompt exceeds max length`; recovery after forced compression of the same turn, the tool is executed only once; the rejection that has begun to output remains unsuccessful and not replayed.
- None usage, Unicode, images are not counted according to Base64 text, integer overflow.
- A single long task is read multiple times by the tool, retaining the most recent call/result pairing; uncompleted parallel tool sets cannot be discarded.
- Complete large results save and readable references, non-retractable input, summary is too long, failure and cancellation do not submit error checkpoint.
- A complete, unique set of tools can form persistent cutoff, restoring only the contextual fragments that are replayed, ambiguous and undefeated without guessing.

The relevant tests are still local controlled verification; there is no original TS test suite running Pi in this project, and no summary quality is verified on a real external model.

## The actual operation of the simulator

Equipment: Android 13 ARM64, isolated AVD `OobCleanInstall20260907` / `emulator-5560`. Retain the old data and install the fix after APK to create a new ClawBot conversation. The test provider is a native controlled interface and no external charge model is called.

Implementation of the entrance:

```sh
OOB_FILE_TEST_DIR=/tmp/oob-file-repro OOB_FILE_TEST_IMAGE=/tmp/oob-large.png \
  node scripts/fixtures/file-read-provider.mjs
node scripts/verify-agent-user-journey.mjs emulator-5560 \
  scripts/fixtures/agent-user-journeys/clawbot-context-overflow.en.json \
  docs/testing/artifacts/context-compaction-fix-2026-09-07
```

Use case: a task continuously file_read 20 times, each time 65,536 characters; after completion, restart the app, confirm that the result is restored, and perform another task that reads 20 times in a row.

- 6 UI steps are all passed, this time do not need to manually re-substitute.
- 42 model requests were all passed, and 20 reads each of the two tasks; no repeat execution or HTTP400.
- The hard upper limit of the interface is `JSON.stringify(messages).length <= 1,048,566`. The actual maximum is **384,306 characters**; the maximum request body for fields such as tool definitions is 421,059 bytes.
- The current task results up to 17 old tools to read file references into the model context.
- Read the 32 complete offload files generated from the emumulator, decode and compare the original HTML by offset, and the text is all the same.
- App Process 4080 → Restarted 4867; the corresponding log does not find OOM, FATAL EXCEPTION, or ANR.

The device scene here actually triggers the tool result offload, which is lower than budget after maintenance, without calling the summary model. **The same task summary slicing and persistence boundary is verified by local testing and is not presented to be a real model/real machine summary acceptance.**

The evidence:`artifacts/context-compaction-fix-2026-09-07/`, including UI result.json Screenshots, Provider request count, offload integrity, and lifecycle records.

## APK

Build: `:app:assembleDevelopStandardDebug -Ptarget=lib/main_standard.dart` was successful, and the installation was `adb install -r`.

The path: `app/build/outputs/context-compaction-fix-20260907/ClawBot-context-compaction-debug.apk`

SHA-256:`c00f0f3c3bba75c18d1178c384ebdc1d1dc2f6ac5fd1d85704ca2d20120798c8`, which is consistent with the base.apk check after the installation of the emulator.

The next acceptance: Repeat the original task on the original problem mobile phone and model, covering the actual call, cancellation, restart and continuation of the automatic summary; record server-side capacity units and actual usage usage. It cannot be marked as a real machine before connecting to the physical device.
