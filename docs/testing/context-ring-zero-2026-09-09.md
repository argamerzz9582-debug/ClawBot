# Context Circle defaults to zero

User requirements: the input box is kept in a circle, the default 0 is 0 when there is no use, no question mark is displayed, and the emulator verification is reinstalled.

Modifications only to display: remove the question mark overlay of `_ContextUsageRingButton`; when there is no effective ratio, the 0 drawing circle is still used, and the default tooltip is 0%. Chats that have set context thresholds are displayed with `0 / threshold tokens`, and the valid usage still shows the true value. No writing of fictitious usage, no change in model capacity, thresholds, or autocompression judgments; instructions that do not set thresholds continue to remain.

## Executable return

The two use cases of the size input box of the existing `chat_input_area_test.dart` are changed to assert that no question mark, default 0%, and long-term adjustment is still valid; known 0 and non-zero progress use cases are retained. With `agent_request_card_test.dart`, 45 items actually run on the isolated compatibility baseline.

```sh
cd ui
flutter test --no-pub test/features/home/pages/command_overlay/widgets/chat_input_area_test.dart test/features/home/pages/command_overlay/widgets/agent_request_card_test.dart
```

## Building the Border

The latest main line Flutter 3.47.2 / Dart ^3.13.0 The toolchain is still not ready. This use of isolated `f07a09841` consolidation pre-baseline, adding the same historical confirmation card repair as the integrated branch and this zero-value circle modification to generate a compatible verification package; do not fall back on the integrated branch, do not claim that the package contains main line dependencies upgrade. This baseline already contains the previous long context and drawer build fixes on demand. Compatible with baseline offline resolution using the local old SDK dependency without changing the current main line lockfile.

Compatible with baseline `assembleDevelopStandardDebug` build success (4m57s). APK SHA-256:`eda987e1ff23d095d92e698eb3b75fedead45140b4693dc4bec81db521766c4a`,0.6.2.2(14),`adb -s emulator-5560 install -r` Success has been preserved in history. After reinstalling the screenshot to check the empty ring no question mark; UIAutomator Confirms `0 / 128,000 tokens`, long press Adjust Context Threshold, unmodified threshold; the same zero value is displayed after the bullet layer is turned off, and the force-stop/ restart is still displayed at the same zero. The set page real usage is still No data yet, which proves that no fictitious observations are written for the zero value of the interface.

For structured evidence, see [verification.json](artifacts/context-ring-zero-20260909/verification.json). **Authentication of the standby machine**, compatibility verification can not replace the new main line construction and acceptance; the package also did not perform a special return of equipment for the historical confirmation card.
