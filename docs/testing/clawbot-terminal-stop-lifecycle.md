# ClawBot terminal stop and session cleanup regression

## Ownership and failure

The life cycle is still Conversation → ACP Session → Turn → Item. `session/cancel` cancels the existing prompt worker; `TerminalManager` is responsible for the process and output pipeline of the tool, and the startup script is responsible for passing the termination request to PRoot. No Agent status, replay request, or Article 2 cancellation agreement were added.

The original boot script eventually `exec` was PRoot, and `Process.destroy()` sent TERM. PRoot ignores TERM; its QUIT handler cleans traces. The terminal read thread may therefore continue to wait for the pipeline held by the child process, and the cancellation cannot end in time. The tool stopped the callback and another direct kill branch, and did not follow the bottom cleaning.

Upstream of the check: [termux/proot event.c,7266fb3e8516535682f5a9c8f3a7e70f6506eddb](https://github.com/termux/proot/blob/7266fb3e8516535682f5a9c8f3a7e70f6506eddb/src/tracee/event.c). The check source version is recorded here and it is not impersonated as a binary build version within APK.

Fixes the QUIT that followed the existing `run_child`/trap:host shell to convert TERM to the PRoot subprocess it held, and cleaned the tracees by PRoot. The function entry first saves the standard input with `3<&0`, and the asynchronous process restores stdin with `<&3 3<&-` and closes the additional descriptor, avoiding the background booting from replacing ACP stdin with `/dev/null`. Normal exit still returns to the original exit code. The tool stops calling back for `terminateHiddenExecProcess`.

## Executable return

```sh
python3 scripts/test-terminal-host-stop.py
python3 scripts/test-terminal-child-state.py
python3 -m unittest discover -s scripts -p test_agent_turn_outcome.py
python3 scripts/verify-terminal-stdio.py emulator-45562 /tmp/oob-terminal-stdio.json
node --test scripts/verify-agent-user-journey.test.mjs
node scripts/verify-agent-user-journey.mjs emulator-45562 \
  scripts/fixtures/agent-user-journeys/clawbot-terminal-child-stop.en.json \
  /tmp/oob-terminal-stop-acceptance
```

- Host test executes a real boot script to simulate a child process PRoot Official signal semantics; before repairing TERM cannot end, exits after repair and cleans the subprocess. Stdin and exit 7. This is a host machine contract test, not a substitute for a device test.
- The emulator uses the configured true API to enter the command `sleep 173 & echo $! > /workspace/<run-marker>.pid; wait` through the app. Read the actual PID, UID, start time and command, and require the child process to start for less than 120 seconds to avoid natural expiration disguises as stopping success.
- Check the same subprocess exit within 10 seconds of clicking Stop; app PID must remain unchanged. Check the official cancelled final state, the next round of real terminal success, the two historical final states after the restart.
- The observer only reads permissions and does not help the product through kill. ADB exec-out may report a remote cat failure as local exit code 0, and the missing file is overwritten to wait for and refuse to exit the Permission denied as a process.
- Original failure and environmental pre-check failure are saved in `artifacts/terminal-stop-lifecycle-20260909/`. The failure of the first read PID is an observer error; after that, continue the same round without repeating the send. After the true cessation of assertions fails, the system kills the app because of the package change, and the external end cannot be cancelled successfully. Another device was changed to 2023, and pre-checks refused to run before sending.

- The actual Android stdin probe catches the intermediate implementation error: Direct `<&0 &` is available in the Mac shell, and EOF is still read in Android mksh. The smallest device control is `<&0` to get an empty string, and the function entry saves fd 3 and resumes PING. The final implementation must be installed at the same time. PRoot's stdin/exit=7 Probe and UI Stop the process, can not be released by canceling successfully.

## Verify the record

Finally APK v0.6.2.2 develop debug, SHA-256 `5a0e6e644340c9070fd0a9835e6bab595e7fd3d94d0cd26835117cd1464f1961`. Overlay the installation was successful, and the boot script on the device was the same as the build asset by byte.

12 native-related tests passed, ACP contract checks 46 passed, host script 2, observer 9, historical end state assertion 29, UI process test 2 passed. Finally installed PRoot of the stdin/exit=7 probe through, running UID 10174; this is the run-time check on the actual device and is not posing as UI operation acceptance.

Middle APK `8e9b05ba…` First Round UI 12/12 Step by step, the second round of stop also through (sub-process inspection separately) 1.437 / 1.563 seconds). The second round failed at the recovery of the assertion: the actual terminal_execute had the correct result output and the official end_turn, but the model had no additional assistant text. The modified test requirements are true stdout, single-success tools, and formal end-states, and override the positive and negative examples of "output-only tool results" and "missing formal end/error output"; the read-only re-estsing of the same failure wheel passes. The original failure report is still retained and is not returned for the entire round of passage.

The final version runs the full interface process of `1788947103944` **12/12 by**: the actual subprocess exit, App PID unchanged, the official cancelled, the next round of the real terminal stdout and end_turn, and the two final states after the restart. Test codes and failure/success results have been included in the long-term regression set, see `artifacts/terminal-stop-lifecycle-20260909/verification.json`.

**Authentication of the standby machine**: Unconnected physical mobile phone, simulator and host machine inspection is not equal to the real machine acceptance. The cancellation and cleanup failure of the session close is re-tested `clawbot-session-close-cleanup.md`; its precise anomaly path is still JVM coverage and cannot be replaced by this terminal process.
