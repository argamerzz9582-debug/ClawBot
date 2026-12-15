# ACP Switching and sending validation — 2026-09-06

## Borders and restoration

Use `Conversation -> ACP Session -> Turn -> Item` without adding protocols, Agent life cycles, retry, or persistent message queues. UI The switching wait is still all owned by the existing `HarnessSwitchSendBarrier`; the actual request still entered the original sending gate.

1. **Failed to roll back identity mixing (real machine log confirmed)**:16:08:52 ClawBot cut Claude
   The Provider Agreement failed incompatible. native has restored ClawBot, but Flutter uses the pre-signed Claude ID for `session/load` of the original conversation 5 and is then correctly rejected. Separate the pre-shand display label and the submitted session identity, and roll back only to the latter. No record of new process crashes found at that point in time; this issue cannot be directly characterized as a process retress.
2. **Send a lost draft during the switch (emulator confirmed)**: The first version of the rollback repair package, 16:17:30
   Kimi Cut the DSH and initialize it for about 43 seconds. During a single click sent, the draft disappears after the switchover, and there is no new session or ACP prompt. The reason is to send the text and attachments that are waiting to be completed before the read input is completed, while the new session reset has emptied the text and attachments.
3. **Finally sent to repair**: Click to capture the text and attachments during the switch when sending; switching to Destinations
   When applied, cross the existing session reset to retain the input; after success, release the original sending entrance. Switch failure Do not send the waiting to the old agent, keep the draft for the user to process. Existing per target commit lock Continue to prevent duplicate clicks while submitting. No increase in automatic replay.

## Local inspection

- Roll back the original version: 111 items Flutter test passed, APK build successfully; data retention installed
  emulator-5556。SHA-256：
  `48efd8e6fffc384c7fd63b2708fd2b4ed2301d6ce142fb8d04104e25c50e8d14`。
- Send Repair: 117 Flutter tests passed; adjust the draft to reset after that, and then
  23 switching waits to pass with architectural testing. Including failure does not let go, expiration completion can not release new switching, native switching serial and skip expiration selection. The architecture test is a source code contract check, not a widget acceptance.
- Dart Directed analysis without error; 7 warnings and 11 info. Flutter analysis Packaging
  The command's analysis service initiates an exception, using the same SDK dart analyze check.

## Equipment acceptance

- Original Pack: The emulator ClawBot restores conversation 5; ClawBot -> Kimi initialization was successful.
  Kimi -> DSH initialization was successful, but the transmission failed during the switch (as above) and was not remembered as sending through.
- Successfully sent repair package build (5m20s), SHA-256
  `6871c189aada246683c14618cffd8e8179bdaa96ab1770ee7aa70ef9ccffdbcd`, install-r to the emulator. 16:27:52 Start ClawBot -> DSH and initialize Send a single click at the end of the initialization. 16:29:24 Initialization completed, 16:29:26 Official prompt sent, 16:29:41 `end_turn`, UI Reply to SWITCH_OK. The conversation 7 database contains only 1 user_message and 1 assistant_message with this tag. The application PID10246 did not exit.
- Return to original conversation 5 Recovery was successful. When the DSH is cut, the process is reused, Article 2
  SWITCH_FAIL_KEEP Enter the independent session and complete it normally; this did not inject initialization failure, **Can not be remembered as failure rollback acceptance**.
- Then overlay the installation of another maintenance task serial build integration package, SHA-256
  `557ad099fdc5d9590dc01b82719a6dcaaca522632f2c068f0a0934c1f87fb023`, containing the same Flutter fix and its Provider adaptation changes. The emulator restarts the conversation 5, the original summary and history. The installation of the real machine is the responsibility of another task; this task is not operated True machine UI, not installed as true machine interaction acceptance.

## Long-task acceptance of user requirements: the process passes, and there are still problems with sandbox compatibility

A simple reply only proves the request route and cannot prove that the real tool is executed. After the user explicitly requests a long task, stop preparing a simple failed probe and delete only the draft `FAIL_DRAFT` that this task has not yet sent. Instead, submit the following independent file development tasks during the initialization of ClawBot-cut DSH:

> In /workspace/acp_long_20260906 build a Python stdlib CSV report CLI with
> grouping and numeric totals. Add 12 tests covering empty input, Unicode,
> quoted commas and invalid numbers. Run tests, fix failures, verify the CLI
> with sample files and write REPORT.md with actual results. Work only in
> this new directory. Do not use memory tools.

Acceptance must include real tool calls, file and test outputs, official completion, persistence, and post-reboot records. Do not pass the "mission has been issued" or "the model self-test is successful" as acceptance.

### Actual results (16:36–16:47, emulator-5556)

- Use the integration package `557ad099...` to enter the task in the original ClawBot conversation 5, select
  DSH clicks Send a single time before the initialization is completed. 16:36:02 Start the switch, 16:36:46 Initialization is complete, 16:36:48 Officially sent; no second clicks or re-shats.
- New conversation **9**, session
  `0f2d9b10-7446-4b97-a04c-e6aec318f0f8`, the only logic turn `ec4126bf-a9fa-4fa6-a54a-74d0dfc710f9`.
- 16:39:18 Receive the first tool event, about **150 seconds**. from prompt. Final
  16:46:53.800 Official `PromptResponse stopReason=end_turn`;It takes **605616 ms (10 minutes and 6 seconds)**. During the application PID12040 to stay alive.
- **22 independent tool events: 20 success, 2 errors**, more than 16 times still normal execution.
  Two errors are DSH's `workspace-write` sandbox without a backend available on Android/PRoot; it occurs in the creation of directories and the running of unittest. Harness was then successfully called with `sandbox_permissions: danger-full-access` of its own tool. This is the observed official Harness behavior, **Not this task to close the sandbox or add a new retry**. It cannot be claimed that the default sandbox has been adapted; the permissions/capacity configuration should be checked separately and cannot be relaxed in silence.
- The real bash returns `Ran 12 tests in 4.114s / OK`. The main program and test source code have been read,
  And check the actual tool output: 9 CLI Scenes include tables/JSONAutomatic numeric columns, Unicode, quotation commas, illegal numeric values, empty files, only table heads, missing columns and missing files; the total sales of samples 3288.04, the number of 47, the total sample of illegal data 23.75, the number of 11; the wrong scene exits 1. The first round of the test itself passed, without falsifying the "failure to repair the test" step.
- Final real products: main program, test file and package mark, 4 CSV examples, REPORT.md;
  The content of the report is consistent with the output of the above tools. The product is located in the device `/data/user/0/com.clawbot.ai/workspace/acp_long_20260906`.
- Home in the execution to the background and back; then cut to the old conversation 5 and back to 9.
  The original request continues, the original session is retained, the new tool event belongs to 9 instead of 5, and the user input is not replayed.
- Official completion force-stop/relaunch, file SHA-256 and database group count by item
  **Completely unchanged**..The session is still 1 user message, 5 assistant messages, 22 tool events, and 10 UI cards; the page still shows the completion with 10m6s, Send available. The old conversation5 compression checkpoint is still `5|128000|2230|432|1788681218627`.

Key products SHA-256:

- csv_report.py：`6e455b41e4e471af400e6fd94bdb64fa66545885116adb439864b3d1b770320f`
- tests/test_csv_report.py：`46244d29eca340ee8c9ea5a427f6fbf578cbc2a6f0c1e0fd4ae08a375218414d`
- REPORT.md：`ee4c14f83ae2e76d716451aac0e91a9428581bc02a7933f00c1137c7ce5f1580`

### Acceptance boundary

This proves that under this repair, the real long task submitted during the switch can complete the continuous tool execution, cross-session display and persistence; it does not mean that all Harness, GUI operations, long-tasking cancellations, and continuous execution after process interruptions have been verified. The real machine Claude initialization failure rollback still lacks a live re-escenation on the update package. The DSH first output waiting and default sandbox compatibility error is reserved for explicit to-do.

Acceptance path: There is a draft switch, the initialization period click to send, the same prompt appears only once, the real response is completed, the old session history is still in place, the initialization failure is reserved for the draft, and the old agent is not mistakenly issued.
