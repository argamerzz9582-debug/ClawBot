# Historical Confirmation Card Misreporting requestId Missing

User Confirmation Screenshot from Historical Session: Implement this plan under Processed? The display says, "The request is missing requestId, and the interaction has been skipped."Previously, the repair prohibited historical confirmation re-operation, but the streamlined card still gave priority to showing the lack of transmission identification tips, and did not show the processing results of persistence; the unavailable user_input may also prompt a reply below.

Fix Showing boundaries only in existing AgentRequestNotice: Use existing status, saved results over interaction unavailable prompts; accepted/declined/submitted and so on show the results already available. Clear session_ended shows "historical request, unable to continue the operation"; the lack of a logo alone does not infer history or has been approved, showing that "the request is currently inoperable."The unavailable user_input no longer prompts the reply, and the original ACP reply and the persistence path of the valid pending approval are unchanged. Do not generate requestId, do not replay requests, do not modify history, or add a new life cycle.

## Back to the entrance and results

```sh
cd ui
flutter test --no-pub test/features/home/pages/command_overlay/widgets/agent_request_card_test.dart
```

Add three new regressions: no requestId processed results display, session_ended input does not prompt to continue reply, unknown source missing logo does not guess history / approval. Test reservations such as confirmation of submission and post-restructuring destruction and reconstruction.

The current merge mainline execution is blocked by the tool chain/dependency: local Flutter 3.35.7 / Dart 3.9.2The main line requirements Flutter 3.47.2 / Dart ^3.13.0;`--no-pub` also failed to compile due to the lack of android_file_picker, flutter_markdown_plus, and Riverpod legacy dependencies, and could not be recorded as pass.

To verify the same fault path, run the same test file on the isolated pre-commerge baseline `f07a09841` using the existing dependency configuration: fix the first two new tests actually failed, and found the error text; after copying exactly the same card repair and three new tests, all 15 tests passed. This is a compatibility baseline validation, not a merger of the main line or the acceptance of the new APK.

The new APK containing this repair has not yet been built, and the original history card of the simulator is re-opened for acceptance to be executed, **Authentication of the standby machine**. After restoring the new tool chain, you must run again on the current main line, and actually verify that the original history card no longer shows internal errors, the new request can still be submitted, and restart without repeating the operation.
