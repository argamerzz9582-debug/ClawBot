# ClawBot configuration and parameter layer life cycle regression

## Resumed Borders

- The ClawBot configuration originally only checked `activePromptJob.isActive`. The request has been reserved but the worker has not started, and the inspection may be crossed when it is still cleaned up after cancellation; the session after closing also lacks configuration entry checks.
- prompt does not review closed after waiting for an existing lock to be performed, and may enter the attachment/tool preparation after closing.
- The parameter layer uses root OverlayEntry. A separate BackButtonListener cannot let the Android root page know in advance that the return can be consumed; the real emulator presses back to the desktop. The intermediate correction of LocalHistoryEntry also does not resolve popDisposition of Android, retaining the evidence of failure.

## Restoration of boundaries

Kotlin Use the existing promptMutex/closeMutex: configuration and shutdown serial, the configuration must be instantly obtained the free reservation of prompt, failure does not enter the setting write; the prompt checks closed after getting the lock. No ACP status, proxy retry, or second stream were added.

Flutter follows the open `ModalRoute.registerPopEntry` interface used by PopScope. The bullet layer hangs on the root Overlay, but registers the PopEntry to which it belongs; cancel and release the notifier when it is closed. Return after the callback is over and clean up, and avoid modifying the collection when Flutter traversing PopEntry. Retain the original interface and focus, without pushing the new route. Retain the top-level bullet priority of the original BackButtonListener; popEntry is responsible for declaring return processing capability to the system and processing direct Navigator returns.

## Executable testing

```sh
./gradlew --no-daemon :app:testDevelopStandardDebugUnitTest \
  --tests '*ClawBotSessionAdmissionTest' --tests '*ClawBotSessionCloseCleanupTest' \
  --tests '*ClawBotSessionConfigTest' --tests '*ClawBotAcpConnectionTest'
cd ui
flutter test test/widgets/glass_popup_back_test.dart \
  test/widgets/glass_popup_keyboard_test.dart \
  test/features/home/pages/chat/acp_config_button_test.dart
```

In the repository root directory, use the configured real model API:

```sh
node scripts/verify-agent-user-journey.mjs emulator-45562 \
  scripts/fixtures/agent-user-journeys/clawbot-session-config-cancel.en.json \
  /tmp/oob-config-acceptance
```

The equipment process includes selecting Off, System Returns to the Off Slayer, Real Terminal Boot, The ACP session is persistent reasoning_effort=none, Stopping the Subprocess and Official Cancelling, Restoring Model Default, the next round of real commands, and formal completion, and post-restart configuration and history review. `assert-agent-session-config.py` Finds the exact configuration through this round → conversation → session, and impersonates the success of the round without the value of another session.

The native 4 new use cases failed all before the fix, and a total of 18 were passed after the repair, along with the relevant tests. Flutter Related 21 passages; the protocol/regression script checks 48 items through. All failure and success evidence is preserved in `artifacts/session-config-admission-20260909/`. Final Candidate APK SHA-256 for `d20b5d3f3984717f0645dac8275982651c0df1469baae2e6e5da2505a8fc08ef`(v0.6.2.2 develop debug).The final emulator runs continuously `1788949439994` **27/27 Step by step**: the three system returns to retain the conversation, Off/default configuration is persistuated according to the same ACP session, the real child process stops and the subsequent command is completed, and the configuration, cancellation/complete history after restart is completed. The default inference setting has finally been restored.

**Authentication of the standby machine**: Only Android 13 ARM64 emulator. The precise concurrent blanks are currently covered by the JVM test, and the conventional UI operation cannot be impermonized as the acceptance of the real machine.

## 2026-09-09: Life cycle setting final verification

Use the existing `ClawBotSessionAdmissionTest` to add two new executable boundaries: the configuration waits for the session to close during the lock, must be rechecked and refused to write; to cancel the configuration request in the wait, you must keep the original holder's lock, do not occupy the prompt reservation, and the next configuration can still reach the existing free check. The current implementation passes without adding product status or another lock.

This actual rerun Worker, Recovery, CloseCleanup, DeleteCleanup, Config five categories total **30 items, all through, zero skip**. Desensitization of XML and summary in `artifacts/lifecycle-settings-final-20260909/`. This time only the supplementary test, did not rebuild, install APK or rerun the equipment process; the results of the simulators reported above and the worker registration report are retained for their respective package versions, which are not called the acceptance of this device. **Authentication of the standby machine**.Codex/DSH Sandbox failure is an independent unsolvedede item and is not included in this passage conclusion.
