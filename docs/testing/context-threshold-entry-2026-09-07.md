# Lack of threshold entry without contextual statistics

## Causes and modifications

`ConversationModel.contextUsageRatio` returns null when the threshold is missing or there is no statistic, which is the correct unknown state. The layout of the two input boxes is the only display condition with non-null ratio, and the company commander is hidden according to the adjustment entry.

- The display condition is changed to "There is a usage or a threshold adjustment callback" does not change the statistical semantics of Conversation, nor does it fill the number of fake tokens for unknown values.
- Displaying rings with question marks when there is no statistics; click prompt no data, long press the use of the original adjustment pop-up window. After receiving the statistics to restore the dosage ring, the real 0 dosage does not show the question mark.
- Tips that do not set the threshold also indicate that the long press can be adjusted.
- Adjust the pop-up window will display the unknown statistics as "no data", to avoid showing fake 0 / 0%. Save Continue to use the original ConversationService / StorageService process.
- The surface that does not support this inlet (no statistics and no callbacks, such as the original OpenClaw path) continues not to be displayed. The dedicated action bar during message editing maintains the original behavior.

## Verification

1. First add the large/small input box no data entry regression test, repair the first two failures; after repair, the entire 30 tests of `chat_input_area_test.dart` passed. After supplementing with unknown → After the real 0 dosage switch, the two focus tests pass again.
2. Enter boxes and test files Dart analyze No problem; the chat page / extension file still has the original `unnecessary_this`, `invalid_use_of_protected_member` prompt, this change has not added an error.
3. The final APK build was successful (52 seconds) and the installation was successfully installed to `emulator-5560`.
4. Existing DSH test conversations have no contextual statistics; the real interface shows the Context usage portal, and clicks `No context usage data yet / Long press to adjust threshold`.
5. Long press open `Adjust Context Threshold`; the current context and occupancy ratio both show `No data yet`. Select the 64k after the target and input box to be updated to 64,000/64000, the status shows Auto-saved.
6. force-stop and restart the application, switch the emulator to the dark theme, the entrance is still clearly visible; again, the long press still shows 64,000 and Auto-saved. The test did not change the real phone.

APK SHA-256：`63331f143bfde9cc046d1163bc1a2f433124ddcdab260ea34dd1191b7da94421`。

Rebound/Return orders:

```sh
cd ui
flutter test test/features/home/pages/command_overlay/widgets/chat_input_area_test.dart
```

Screenshots: [Dark Theme Entrance](artifacts/context-threshold-2026-09-07/oob-context-ring-dark.png), [Save the threshold](artifacts/context-threshold-2026-09-07/oob-context-threshold-saved.png). This is the emulator acceptance of Agent operation, not manual user or real mobile phone acceptance.
