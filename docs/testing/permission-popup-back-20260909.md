# Permission menu system returns exit app

## Equipment Rediscovery

2026-09-09, in emulator-45562 / Android 13 ARM64's Codex The session opens Agent permissions, does not select any permissions, and returns by system. The front desk is actually a Nexus Launcher. The terminal test then fails in the first step of Send, has not yet submitted the request, and therefore does not belong to the model interface failure or the tool execution failed.

The old APK `8a3e5e93fe4501245b676a13b728542080f5901a4a9e5cb0bb473181c84bca3b`, session 7 and global permissions are workspace-write.

## Causes and repair

In `chat_input_agent_controls.dart`, the permissions menu and the old run settings menu call the generic `showOverlayGlassPopup` when explicitly setting `dismissOnBackButton: false`; the PopScope of the chat root page does not take over them, so Android returns to the root activity.

Remove both disables, multiplexing the existing PopEntry and BackButtonListener. The universal bomb layer only hangs BackButtonListener when the Router is present. The Navigator-only host continues to use the existing PopEntry. This preserves both the top-level bullet priority of the app and the Router.of exception in the regular MaterialApp. The default value of permissions, UI style, or ACP status is not changed.

## Test

`chat_input_area_test.dart` Two new real component tests are added: the bullet layer must be declared when it is opened doNotPop The system returns to the off-slayer and retains the input box, configures the callback without triggering, and resumes the original route return behavior after closing. Both old implementations fail with actual bubbles and expectations doNotPop.

The first version of the test uses pumpAndSettle, which is continuously animated stuck by the input box and cannot be used as a product failure; intermediate repair exposes anomalies in an old test host without Router. Both intermediate failures are retained, and the waiting method is finally corrected for compatibility with the common component host.

```sh
cd ui
flutter test test/features/home/pages/command_overlay/widgets/chat_input_area_test.dart test/widgets/glass_popup_back_test.dart test/widgets/glass_popup_keyboard_test.dart
```

Related Flutter **38 by**Node Protocol/Script **48 by**.The evidence is `artifacts/permission-popup-back-20260909/`.

The new APK `6731411b77c88286ee7d45985ae8f307802d67aaac2661497bdda08e33f20daa` builds and retains the data installation. The real emulator opens the permissions menu → System Return → Reservation of the dialogue has passed; the corresponding action adds `dismiss-permissions` with both the journey runner, and `codex-real-terminal-exit.en.json`. The original test did not send a message, and the new operation began after the repair.

The precise return of the old run setting entry is currently only Flutter test evidence; the physical phone is still not available. **Authentication of the standby machine**.

The new package runs `permission-popup-back.en.json` separately, opens/returns twice in a row, and then opens/returns for the third time after restart, and completes **12/12 Step by step**. After restarting, read-only check Conversation 7 is still workspace-write. The first round failed to click after the restart due to UIAutomator null root, retaining the failure record; add read-only readiness to wait for the full re-execution without sending any model requests.
