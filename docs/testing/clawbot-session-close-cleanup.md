# ClawBot ACP Resource cleanup of the shutdown process

## Causes and repair

`ClawBotAgentSession.close` first sets closed to true, and then hangs up waiting for activePromptJob to stop. If the congeration that calls close is canceled at this time, cancelAndJoin throws cancellation, MCP cleanup, and onClosed are both skipped. Close again and return directly because closed has been placed.

The minimum modification is still released by the original session.close holding resource: the shutdown clean-up is completed with withContext (NonCancellable), and closeMutex is closed for the same liquidation. The normal session.cancel still maintains the original method and the official prompt final state, with no new life cycle or background retry.

Reference Kotlin Official NonCancellable API:https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-non-cancellable/

## Executable testing

`ClawBotSessionCloseCleanupTest` calls the close/cancel method of the actual private session to isolate the Android construction dependency that is not involved. Control the stop of the prompt, let the close caller cancel, assert MCP and session registration release once; at the same time, cover the concurrent shutdown waiting and repeat the shutdown after completion.

Old implementations fail real: MCP close The number of calls is zero. The first fix was tested intercepted: The cancel name in the coroutine scope points to the coroutine rather than the Session, and is corrected to this@ClawBotAgentSession.cancel. Related failed XML is saved in artifacts/session-close-cleanup-20260909/.

2026-09-09: Close Cleanup 2, Local close 2, Local delete 1, ClawBot connection 5, a total of 10 items passed.

This is JVM life cycle time-serial verification and cannot replace device recurrence. The App session list is not exposed to the standalone closure/delete button; close's existing entry is not attribution to session cleanup and temporary floating layer exit, and the ordinary Stop simulator cannot be successfully accepted as an accurate close race.

The additional `clawbot-close-cleanup-smoke.en.json` uses the local API to test the next round and restart history after Stop, and has been completely executed in 11/11 with the existing local API step in emulator. The exact closing cancellation timing and physical equipment acceptance are to be verified.


The emamul adds a regression entry (pre-installed record version, select an existing local API ClawBot idle session):

```sh
node scripts/verify-agent-user-journey.mjs emulator-45562 scripts/fixtures/agent-user-journeys/clawbot-close-cleanup-smoke.en.json /tmp/oob-close-cleanup-unique
```

This round of APK has been built and retained to install data to emulator-45562, SHA256 `7702d3535eead7f26999857da5cba2af2ee5d9a96db1a1f450b93e4f0312c9a4`. ACP The source code contract 46 is adopted.


## Follow-up: Close the anomaly and clean up again

Discover MCP Session.close swallow all connection closure exceptions; the upper closed flag returns the failure again close directly. Two new behavioral tests were added, and the old implementation failed with "unreported failures" and "expected cleaning twice, actual once" respectively.

The MCP layer is now trying to close all connections, and the normal exception is aggregated and restored ACP Session; session closed continues to be used to reject new prompts, and cleanupComplete only records successful cleanup within closeMutex. Failure does not remove session registration and does not automatically retry; the next explicit close can continue to clean up, and it will still be more than that after success. No new ACP status, UI entry, or reopening the session path are not added.

2026-09-09:28 related JVM test and 46 source code contracts passed, evidence artifacts/session-close-failure-20260909/. The assertion of the identity of the exception object in the original test is not suitable as a behavior contract, and after checking the external error message and the number of actual calls, the evidence of the actual failure of the old implementation is retained. The abnormal injection of the equipment shutdown has not yet been accepted and is subject to verification.

Subsequently close the exception repair version APK SHA256 `b06078c33e18e9cbc627643243743c6d4a28ca568cacb4f48b30d40e13042f39` has been built and data is retained for installation; the emulator local API is completely 11/11 again. The shutdown failure injection is still only JVM evidence, pending acceptance of the equipment and the real machine.
