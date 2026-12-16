# ClawBot Performs and Input Recontinuation Optimization Acceptance

The baseline is `611a2388391590993f0520d36866207f415c02d0`. In order to eliminate the difference between the old installation version of the mobile phone, first build 0.7.0.4 debug APK from the submitted isolated source code, and then install the workspace modified version. Both phases use the same PJD110 Android real machine, and the user selects `deepseek-flash` on the chat page; the model configuration, account number, or credentials were not replaced.

## Comparison of behavior

| Project | Before optimization | After optimization |
| --- | --- | --- |
| Input in execution | Can be typed, the main button only stops, can not submit supplements | Independent "queuing to send" "Supplement current task" entry, retaining the stop button |
| The next task. | Must wait for the current end of the manual send again | Conversation belongs to the FIFO, successfully sent the next article after the successful PromptResponse |
| Additional tasks | No non-interrupted submission portal | Negotiate steering capabilities, binding the current session/turn; model boundary consumption after the end of the tool, no cancellation of rerun |
| Independent read-only tool | The same round of all serial | The explicit ability allows for up to 4 simultaneous reads; empty slots are reused immediately. |
| Tools with Dependence or Side Effects | Serial | Retain exclusive barriers, unknown plug-in tools are also exclusive by default |
| Implementation of communication | Restrict scheduling by waiting for instructions | Simple tasks perform directly, only when meaningful progress, blocking, or need to be made |
| Context compression | Latest User Entry and Summary Extensions | Current prompt Original input with all additional precise retention, budget retention of external results reference, clear distinction between completion, unknown and pending |
| Terminal log | Automatic log becomes an independent attachment card | Clearly marked as the execution log and retain the tool details; general delivery documents still show attachment cards |
| Stop, fail and recover | No input queue | The queue is suspended and retained; restart without automatic replay; unconfirmed supplementary reservation can be viewed input receipt |

Long-term memory storage layout and API to remain compatible, the user clearly requires to write; updated is the search usage policy, work context, and recovery basis. There is no simulation of the Agent life cycle with the UI state or the second protocol.

## Real machine screenshot

| Before optimization: only stop in execution | After optimization: queuing or supplementing the current task |
| --- | --- |
| ![Before optimization](before/03-running-draft-stop-only.png) | ![After optimization](after/01-running-input-options.png) |

[To send queues to coexist with running tools](after/03-queued-during-tool.png) · [Results after completion of additional requests](after/02-steering-completed.png) · [No queue string after switching to another session](after/04-other-conversation.png)

PNG is obtained directly from `adb exec-out screencap -p`, not synthesized or redrawn. Next to XML is a snapshot of UIAutomator accessibility; screenshots and XML are read once apart, and the number of seconds may vary slightly.

## Completed Real Model/Real Machine Validation

- Both the baseline and the optimized version complete the public time zone query, resulting in real tool results and assistant text.
- When the baseline execution `sleep 35; printf CLAWBOT_INPUT_TEST_READY`, the supplementary draft can only wait; the screenshot shows the stop button.
- The optimized version of the same command is connected to "Supplement Tokyo Time" during the operation, and the command is still over as normal, and the subsequent reply includes Tokyo Time. No cancellation or re-execution of the original command was sent.
- When executing `sleep 60; printf QUEUE_RUNNING_OK` independently, the next `QUEUE_FOLLOWUP_OK` is reserved for the list to be sent.
- Returns the session list and enters the original baseline session, where the queue does not appear; the target session in the list then shows that the command has been completed and the `QUEUE_FOLLOWUP_OK` reply is shown to be continuous in the background. The final completion state is observed by a fresh UIAutomator read; the final screenshot was completed before the device was disconnected.

These tasks only use public time or after waiting to print fixed tags and do not read private files. Earlier directory/skills reading tests were intercepted by automatic approval, were not performed, and were not used to form conclusions.

## Movement measurement

`AgentOrchestratorTest.reportsSerialAndBoundedReadSchedulingWithIdenticalResults` For analog reads with the same four 80ms each, the explicit concurrent license is turned off and turned on, respectively:

| Measurement | Serial | Restricted concomitation |
| --- | ---: | ---: |
| This schedule is time-consuming. | 372.3ms | 89.4ms |
| Maximum simultaneous execution | 1 | 4 |
| Order and content of results | Unanimity | Unanimity |

The evidence is provided in [scheduling-benchmark.xml](scheduling-benchmark.xml). The test asserts the proportion of concurrent upper limits and results consistency, the constant velocity of fluctuating speed. This is a pure scheduling measurement that cannot be claimed to be the same acceleration as the real model, network, or complete task. The two short query caches of the real model are different and cannot be used as a performance benchmark.

## Final automated verification

- Android: 14 related test classes, total **190 passes, 0 failed, 0 errors**. Includes scheduling, cancellation/unknown results, compression and reference budgets, pause, session closure, session attribution, sub-tasking capabilities, and ACP artifact use. See also [native-tests.json](native-tests.json).
- Flutter: 7 related test files, total **449 by**, including input specific 17 items and shared reducer 207 items. Covering queue persistence failure/completed race, Stop occurs in the send preparation phase, unconfirmed supplemental prohibition coverage, real history of the disk barrier, restart pause, delete cleanup, attachments, and ordinary delivery displays.
- `flutter analyze --no-fatal-warnings --no-fatal-infos`: exit code 0,0 error; still reported 53 warning and 490 info, not to describe it as zero alarm.
- `git diff --check` by; `assembleDevelopStandardDebug` is successful.
- APK and baseline, screenshot version of SHA-256 are seen in [verification.json](verification.json). The final debug APK is located in the workspace `app/build/outputs/apk/developStandard/debug/app-develop-standard-debug.apk`, and the last version is not installed on the phone.

## Verification scope and limitations

The user clearly requires that the test is no longer done ADB after the real machine is disconnected; the equipment has not been operated since then. The screenshots have been collected corresponding to the first version of the operation implementation, and the subsequent improvement of the input drop, stop/submit the competition, delete the cleanup and the execution log display. These subsequent fixes were verified by automation, but were not reinstalled on the phone, and there were no new screenshots of the real machine. The final real machine remastering shown by the stop-and-set, application process restart, long context compression, and the latest log display was not performed.

This time is only implemented and built locally and is not submitted, pushed or published.

The design sources and fixed references are shown in [Architectural reference](../../third-party/clawbot-agent-design-references-20261107.md) and [Expanded Source of Pilt](../../third-party/acp-steering-design.md).
