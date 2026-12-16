# Long context follow-up check — 2026-09-08

Status: Discovered unrepaired issues. This time, only regression testing and audit evidence were added, and production logic was not modified. Previous tests cannot cover the following new cases; the current new test is a failure state. There is no physical mobile phone, standby verification; no real external models were called.

## Reconfirmed

1. `AgentConversationHistoryRepositoryTest.offloadingResultMustNotLoseItsDurableCheckpointIdentity`: After calling the real compressor to save the large result as a file reference, the original localizable checkpoint changes from 7 to null. The content of the positioning depends on `modelAssistantMessageJson` and `modelToolResultMessageJson` is equal, and the content is a variable request view, not a stable identity. ClawBot's subsequent compression within the same task may not be able to fall off the disk checkpoint.
2. `ConversationCheckpointTest.lateSnapshotCannotResurrectExplicitlyClearedCheckpoint`: On the real Android SQLite, the ordinary snapshot that is late after clear is clearly resurrected old summary. clear zeros contextSummaryUpdatedAt, and normal update can still write to the entire checkpoint. The checkpoint write permissions and failure order are not closed. 3 of these instrumentation test runs, the old 2 passes, and the new 1 fails.

Additional reading evidence: Isolated emulator emulator-5560, historical regression session 7 In the last 20 tool_event, the two canonical fields are 0. The source code retrieval only finds the read/reserve logic of these fields, and the current ACP write link does not find the corresponding production write. The handmade canonical line in the test is not a substitute for the full app persistence verification. "After the restart page is still" can not be used as "summary and truncated location has been reliably restored."

## Code-level resource risk (not independently resumed OOM)

- AgentOrchestrator.executedTools Keep each ToolExecutionResult at the end of the task and hand it over to AgentResponse. The original text of the result such as Context/MCP/Terminal is not automatically released because of request memory compression.
- logPromptCacheFingerprints Every request is history. JSON joinToString, turn again. UTF-8 Calculate the hash to produce additional copies of the content.
- toolResultAcpPayload for different preview/raw At the same time, the transmission, the terminal will also carry terminalOutput.They may contain different valid information and cannot be deleted directly by field name; there is a need to unify the responsibility of the full result citation and bounded display.

## Executable entrance

```bash
./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest --tests '*AgentConversationHistoryRepositoryTest.offloadingResultMustNotLoseItsDurableCheckpointIdentity'
./gradlew --no-daemon --no-parallel :baselib:assembleDebugAndroidTest
adb -s emulator-5560 install -r baselib/build/outputs/apk/androidTest/debug/baselib-debug-androidTest.apk
adb -s emulator-5560 shell am instrument -w -e class com.clawbot.ai.baselib.database.ConversationCheckpointTest com.clawbot.ai.baselib.test/androidx.test.runner.AndroidJUnitRunner
```

The result of the execution is shown in artifacts/context-audit-2026-09-08/. Testing only uses synthetic messages and isolated test databases; no app data was cleared or user sessions overridden.

## Order of repair

First, the checkpoint commit/clearing is centralized to the existing Conversation storage owner, and the ordinary snapshot does not have the right to rewrite the checkpoint; asynchronous summary submission must check the valid identity and the premise of the old checkpoint. Then map the terms in the model context back to the existing session/turn/tool identity and history rows, eliminate the positioning dependence on the result text and legacy fields, and do not increase the second set of history or the ACP life cycle. The final processing result object is retained and the diagnostic log is copied, and long-tasking memory is verified. Full acceptance must override the real produce summary, persistent non-empty checkpoints, reboots that only load summaries and uncompressed suffixes, and late save/clear/failed interlaced.

Follow-up repair status: The above failed use cases have been converted to pass, and later late summary CAS, display rewriting identity and historical memory boundary regression. The final results are found in [Checkpoint Repair](checkpoint-ownership-fix-2026-09-08.md) and [Memory Recovery Validation](memory-recovery-2026-09-08.md). This article is retained as a pre-fixing audit record. Verify the real machine.
