# ClawBot executes the registration order of the worker

## Reconsurvement issues

Original `runClawBotPromptWorker` First `launch` Call the Session registration callback. The scheduler may first run a sub-servor, causing the tool to execute earlier than Session to obtain a worker reference; registration may also have been implemented when it was rejected. In addition, prompt obtains the check closed after the execution lock, and there is no mutual and close mutual exclusion between the actual registration, the shutdown process may first clean up MCP, and then the prompt is still ready for the attachment.

Three new actual failure use cases were added: stop-registration still executing tools when scheduling immediately, registration failure still executing tools, and prompt access to attachment preparation during shutdown. Force the legal scheduling order with the immediate execution of the CoroutineDispatcher, without relying on the probability of pressure looping. The original Unconfined test was affected by the runBlocking event loop queue and passed on the old code, so it was not used as proof of reproduction; change to immediately dispatcher and get two real failures. The Session use case is staggered to control the existing closure lock.

## Minimal repair

Use the existing Session, promptMutex, closeMutex, and worker: worker to use `CoroutineStart.LAZY`, Session check closed again in closeMutex and complete the registration before starting. To close the first lock, the new worker is rejected. Register first get the lock and close can cancel and wait for the registered worker. When registering a mistake, cancel the lazy child that has not yet started, and avoid the structured co-organism waiting for the sub-task that is not started. The execution failed, canceled, updated emptying, and official ACP PromptResponse were still handled by the original process.

No new Agent status, retry, restart the session, or the UI process.

## Back to the entrance and results

```sh
./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest --tests '*ClawBotPromptWorkerTest' --tests '*ClawBotSessionAdmissionTest' --tests '*ClawBotSessionCloseCleanupTest' --tests '*ClawBotSessionDeleteCleanupTest' -Ptarget=lib/main_standard.dart
```

2026-09-09:21 native tests passed, including existing slow consumers, different buffer capacity, repeated cancellation, and session isolation cycle tests; APK was successfully constructed. Red-green XML is in `artifacts/worker-registration-20260909/`. Both test classes are within the scope of `scripts/test-agent-runtime.sh`.

The new package v0.6.2.2 develop debug, SHA-256 `8a3e5e93fe4501245b676a13b728542080f5901a4a9e5cb0bb473181c84bca3b`, and the data is retained to be installed to emulator-45562 / Android 13 ARM64. Precise scheduling interlacing is currently only JVM evidence, **Authentication of the standby machine**.

The new package uses the configuration of the real GLM-5.1 API running `clawbot-session-config-cancel.en.json`, runId `1788950971603`, continuous **27/27 Step by step**. Covers the set switching, bullet layer return, the start and stop of the real terminal subprocess, the original task is officially cancelled, the next round of the command is actually output and officially completed, the configuration after the restart, and the history of the two rounds. Finally restore the default inference setting and close the bullet layer. Execution use cases, device results, and native red-green results are archived; the ordinary equipment process does not replace the acceptance of the real machine with accurate concurrent timing.

## Follow-up: Two cancellation paths during the registration waiting period

Two new controlled time series use cases were added to the same test class, each repeated 20 times:

- The collector is cancelled during the hanging of onStarted: after waiting for it to end, the lazy worker must be completed and cancelled, the tool cannot be executed, and the final state cannot be released to the broken collector; the independent request can then be completed normally.
- The worker is stopped during the hanging of onStarted: the tool cannot be executed after the registration wait is over, and the surviving collector receives only one cancellation result.

This distinguishes between the transfer collector exiting and executing the worker stop, without mixing the two cancellations into one state. 2026-09-09: Worker 12 and SessionAdmission 5 items, total **17 to pass**.. Evidence `artifacts/worker-registration-wait-20260909/`; it is still performed by the original test entrance. This time only adds testing, does not modify the product code, does not reinstall APK. Precise interlaced into JVM evidence, **Authentication of the standby machine**.
