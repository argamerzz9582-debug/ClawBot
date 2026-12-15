# ClawBot Context, History, and the Data Boundaries of Presentation

Status: The previous round of directional testing and simulator regression passed; the follow-up audit found that the problem was not covered, see `context-audit-2026-09-08.md`, the new test is currently failing, and the verification is still waiting for the real machine. Physical phone rules are not replaced by a simulator, a single test, or a build.

## Essence and scope

This round does not replace ACP or introduce an agent loop. The existing Conversation → ACP Session → Turn → Item remains unchanged. The problem is to configure the user as usage, to use the model request context as a complete history, and to project the UI part as a snapshot that can overwrite the full history. Each write portal must have a clear owner.

- The model directory only provides the ability and does not write the user threshold; the user threshold is saved by conversation and the model contextLimit is no longer rewritten.
- usage only writes observational data; the database column-level writes to the protection threshold and rejects usage that is older than the recorded time. Universal history snapshots cannot override user thresholds.
- Perform contextual maintenance of an existing Pi/Gemini port module before each ClawBot model request; the caller budget cannot expand the model capacity, and ordinary requests and summary requests have explicit output limits.
- The summary must have normal completion evidence, and the summary that is empty, truncated, and disconnected in advance cannot become a checkpoint.
- The model recovery excludes the compressed part in SQL and then reads the load. The old pattern of repeated identities cannot be revived by screening.
- UI paging in SQL first weighs as canonical/legacy, then paginated, and only returns the original page load; the full history is still accessible.
- The regular UI status is saved by message identity update, does not delete history that does not appear on the page, and does not accept empty state overwriting. A clear user history edit conveys the removal intent via allowHistoryRemoval and is not emptied by "snapshots are empty" inference.
- Reuse existing file streaming reading, text paging, image attachments, tool result separation, and request encoding. The upstream version and license are available in ../third-party/compaction.md.

## Long-term executable entrance

`scripts/test-context-boundaries.sh`: Native budget/compression/loop/history/file/image/request encoding test, and Flutter shared reducer, coordinator, and architectural constraint test.

Android Actual SQLite/CursorWindow test: build `:baselib:assembleDebugAndroidTest`, run after installation to isolation equipment:

```bash
adb -s SERIAL shell am instrument -w \
  -e class com.clawbot.ai.baselib.database.ConversationCheckpointTest,com.clawbot.ai.baselib.database.LargeConversationEntryTest \
  com.clawbot.ai.baselib.test/androidx.test.runner.AndroidJUnitRunner
```

UI Inlet multiples `scripts/verify-agent-user-journey.mjs`:
- `scripts/fixtures/agent-user-journeys/clawbot-context-overflow.en.json`: Continuously read, restart, read again.
- The same `file-read-provider.mjs` has supported the controlled response of the real summary HTTP request and verified the number of pages saved by the summary in the subsequent request; no other test backends are built. This does not represent the quality acceptance of the actual model summary.

## Evidence of this round of clear failure

- The threshold regression is red: save 64000, receive the compressed state of 32000, and the old logic changes the configuration to 32000.
- The conventional persistent air state returns to the first red: the actual `replaceConversationMessages(messages: [])` is emitted.
- `artifacts/context-boundaries-2026-09-07/long-context/`: The input float swallows a single send click; the draft was not submitted, and only once was sent and completed 20 pages after manually closing the floating layer.
- `long-context-rerun/`: Send and 20 pages read through, but the history after the restart is empty, acceptance failed. This failure prompted the repair of the full table overlay semantics saved by the ordinary state; failure reports cannot be passed.

The test-assistance script now closes the input float before sending, re-checks the draft and button boundaries, and clicks only once, without automatic retransmission.

- `history-owner-fixed/`: Read through, manually check the new results after restarting; runner Save PNG More than Node default 1 MiB output limit reported to ENOBUFS. Only the screenshot buffer of the test process is increased to 32 MiB, and the rerun retains independent evidence.

- `history-owner-final/`: Restart and restore assertions pass, the second round of 20 pages is finally completed, but beyond the 180-second test limit, the whole wheel is still a failure. The regular snapshot is then changed to submit only the change message: save the successful record SHA-256 to the summary, failure is not confirmed, clear emptiness will fail these summaries. It only reduces duplicate writing and does not participate in reading or reconstructing history. Use the crypto 3.0.7 already in the dependency graph and explicitly declare direct dependencies.

Added persistent regression verification: Big old messages do not repeat the commit with the new reply, the same snapshot is not rewritten, the same content will still be submitted after failure, can be rewritten after explicitly emptied, and ordinary snapshots have no deletion permissions. The old paging sample in the test was changed to a clear different message ID to avoid the test message created in the same millisecond from mistakenly sharing the identity.

- `incremental-final/`: Historical recovery passed, follow-up real summary request rejected by the old test backend (Explicit fixture marker required / HTTP 500).Rerun after a request for a supplementary summary and progress check for the back-end test of the existing file; there is no request to modify the production model for the fit fixture.

## Results performed (2026-09-08 finished)

- Native Orientation Test: 139 items, 0 failure (following recovery preview returns with 1 new item, see final result); Flutter Directional test 336 passes, including historical write services, shared reducer, coordinator, and architecture constraints.
- Android 13 ARM64 Isolation simulator `emulator-5560` / `OobCleanInstall20260907` 6 is true. SQLite/CursorWindow The instrumentation test passed, including database reopening, delayed usage, user budget protection, de-paged, large-record chunk read, and checkpoint old pattern identities.
- `complete-flow/result.json` Six steps are read: 20 pages, restart, restore history, read again 20 pages. The test provider received 42 general model requests and 2 actual summary HTTP requests, 0 errors; maximum serialization of messages lengths of 386300 characters. The unit is the serialized character of the fixture, not the inference of the wrong unit of the original service provider.
- `threshold/result.json` 17 steps through: the actual long press the entrance, 32k → 64k, re-select gpt-4o is still 64k, and the restart is still 64k. The final recovery test configuration is 128k.
- Real-time save failure now throws an error and retains the current state without transliterating another old storage. Old storage is only used for read/import compatibility. Clearly empty and save multiples the same write queue to avoid earlier saves than emptying.

## Acceptance boundary

All model responses come from a controlled native provider. The actual summary of HTTP, budget, schedule continuation, and historical recovery pass the app path, but there is no summary quality acceptance of the real external model. The physical mobile phone is not connected, and all the fixes are still **Authentication of the standby machine**. Heuristic token estimates cannot be equated with any service provider's precise tokenizer or unknown byte/character cap.

## Additional boundaries found in final package retest

`final-apk-flow/result.json` Retention failure result: After restoring the history of the results of more than 120 tools that have accumulated, the summary requests the budget check to refuse to execute. The original history is still there, without sending an over-limit request. The root cause is that the old result that has been documented still comes with a 4,000-character preview one by one, and the total number of previews has no sharing limit. Adds a `restoredLongHistoryDoesNotAccumulateOffloadedExcerpts` regression, first repeats the same IllegalStateException in the old implementation, and then removes the repeated tail preview of the old result; the full content is saved in the original file, and the most recent output continues to use the existing shared budget. Upstream transplant differences are recorded simultaneously on `docs/third-party/compaction.md`.

17 steps of `final-apk-threshold/result.json`; this package then only modifies the reference logic of the results of the native tool described above. The final package reads the retest save and does not cover the failure evidence.

The final unified entry `scripts/test-context-boundaries.sh` was performed through: 140 native tests, 336 Flutter tests, and 0 failed. The new recovery preview test failed first and then passed. In the end, the building was successful,APK SHA-256:`b696b3c2536e23104a5000d0696c7ad56d95badb284a8a565059506b1ebd8407`.In-package version `0.6.1` / code `11` (the round of debugging products, can not be used to distinguish different builds with the version number).

`final-history-recovery/` The first round of 20 pages, restarts, and historical restorations passed, and after the second round of page 16 Android 192 MiB Java heap memory was insufficient, and the whole round failed. Reservation of `restored-history-oom.log`; the stack ends with the Provider configuration read as the allocation failure position, and the cryptographic storage cannot be determined to be the root cause. The Input that checks the loop holds the original history, and the old history is still preserved by Input after compressing the replacement memory; adds WeakReference Regression to verify that truly releases old message objects.

Memory reference regression `compactedInitialHistoryIsReleasedWhileInputOwnerRemainsAlive` failed in the old implementation, suggesting that the old history is still retained by Input; instead of Input, you only hold the existing AgentChatMemory, replace the context, and put the initial history build at the intersection, so that the executor local variable continues to hold the old list. After the update, the unified entrance 141 native and 336 Flutter tests were all passed. There is no new loop, retry, or historical source.

## Final delivery status

The final installation package SHA-256:`4313967fd0041317238193aaf07d3d5409ef6b2612ba573aca787d05e15a0110` is consistent with the base.apk checkup installed by the emulator. Other hashes in the previous text correspond to the intermediate failed version and cannot replace this package.

- Final `final-memory-recovery/result.json` All six steps passed,runId `1788800634327` Continue 20 pages in the history of the original failure, restart and restore, read another 20 pages, no emptied history, or replace new sessions. This round of 42 controlled model requests, the maximum serialization of messages 355472 characters, read content and paging position are checked by the fixture. This round of old tool results are documented enough to fall into the budget, and no summary HTTP request occurs; summary HTTP The simulator evidence of the path is still the previous `complete-flow` For 2 times, the final summary single test continues to pass.
- The final test is 141 native and 336 Flutter all passed. 6 items Android SQLite by instrument. The threshold 17 step interface test passed, after which the native modification does not involve the threshold interface or save logic.
- Executable entry, native test XML, test log, SQLite output, UI screenshots, and Provider request size records are all saved in the adjacent artifacts report. The summary output comes from a controlled fixture and does not represent the quality of the real model summary.
- All modifications are still pending physical mobile phones to perform actual operation, repeat reading and restart the acceptance. It must not be marked as a complete repair or real machine acceptance.
