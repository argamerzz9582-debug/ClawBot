# Historical Conversations Harness Icon Regression

User feedback: Cut back to the original DSH history, and another Harness is still displayed in the upper right corner. The root: chat_page.dart of _appBarActiveAcpAgentId prioritizes the global connected runtime, which overrides the binding identity of the current Conversation. This priority comes from 8203f5a428. Modifications: Reuse _activeAcpAgentId, which follows the existing transition temporary state and the submitted Conversation identity; no new life cycle or sending routes are added.

Executable entrance (ui/):
- flutter test test/features/home/pages/chat/chat_architecture_test.dart:22 Passes, including identity source anti-regression.
- flutter test test/features/home/pages/chat/widgets/chat_app_bar_test.dart:31 Passed, including DSH/Codex/DSH update and unload the reconstructed avatar. Component simulation does not represent the full history of recovery through.
- assembleDevelopStandardDebug is built through.

Manual acceptance: open DSH history → ClawBot history → DSH history, check the top right corner and menu selection, and then reopen the application duplication; send a short sentence in an independent test session and check the corresponding Agent tool/run record, and cannot verify the route by the model alone. The complete user operation of the simulator is to be accepted and verified by the real machine.

Installation: emulator-5554, adb install -r Success, open the application, retain the original data. Dart analyze No error, there is an unchanged agent_run_timeline.dart unused_import warning (exit code 2).
