# Security: Simulator App Acceptance

The device emulator-5556 (Android 13 arm64). Retain the original app data and create a new dedicated conversation; provider uses scripts/role-protection-provider-fixture.mjs, listens to the host loop 18766, and the emulator connects 10.0.2.2. The credentials are invalid test strings and do not access the real model service.

This is the end-to-end failure injection of the real Android app: the test model, the input message, the click sent through the model selector, the actual walk ACP, Dispatcher, Orchestrator, tool verification, UI and persistence. The model output is controlled by the local fixture, not the model quality test, nor the human user acceptance.

## Observed

- `Reply OOB_ROLE_GUARDS`: Parental 58 tool, planner 0, explorer 11. The fixture intentionally returns file_write to two sub-tasks. Both return the permissions error, and the parent aggregate returns OOB_ROLE_GUARDS_PASS. A total of 6 requests (parent 2, two child tasks each 2), not replay.
- `Reply OOB_TRUNCATED_GUARD`:fixture Returns the legitimate file_write JSON, but finish_reason=length. The actual application refused execution, the return length upper limit error, and the second model called the output OOB_TRUNCATED_GUARD_PASS.
- No OOB_FORBIDDEN_ROLE.txt, OOB_FORBIDDEN_TRUNCATED.txt were found in the workspace.
- `Reply OOB_DISCONNECT`:fixture Returns OOB_VISIBLE_BEFORE_DISCONNECT and closes SSE without finish_reason/[DONE]. In fact, there is only one request, and LocalAcpRuntime records the official request error `chat completion stream closed before completion signal`, and the text is retained.
- The first round of disconnection UI acceptance failed: the wrong card was hidden in the folded process, and the title showed Processed. The runtime final state failure card has been retained outside the fold in the existing timeline display projection, and the Failed/execution failed is displayed. Common tool errors are not the same as failures throughout the round.
- `Reply OOB_RECOVERY`: The next user sends a normal return of OOB_RECOVERY_PASS, only 1 new request.

## A lasting return.

- Add a real ChatMessageList widget use case: Retain part of the text and display the failed card, serialize/restore it, and 1 pass.
- Timeline + AgentRunHeader 40 items for both files; verification tool errors do not misjudge the entire round of failure.
- Three changes to the Dart file analysis are no problem.
- Simultaneously fix the outdated description of "All roles inherit all abilities" in the Chinese-English subagent schema.

## Acceptance boundary

The emulator does not have Shizuku installed, and the current parent directory does not expose the high-permissions tool; the role rejection test cannot be used as a real high permission approval pop-up window allow/deny acceptance. The approval inheritance path has previously been native Dispatcher/Orchestrator allow/deny automated testing.

This SSE test is the connection is actually closed, does not mean that there is no error signal of the half-open connection. There is no increase in silent retry or fixed run-time long upper limit.

The screenshot is located at docs/verification/role-protections-e2e-20260906/. The local request log /tmp/oob-role-fixture.log, only the request serial number/tool number/assertion result is recorded.


## Final revision retest

- Integrated build and AgentToolDefinitionsSubagentTest success, log /tmp/oob-failure-acceptance-final-build.log (BUILD SUCCESSFUL). For the first time, the build encounters a shared workspace in parallel to build an intermediates conflict, retaining the failure log /tmp/oob-failure-acceptance-apk.log;The failed build product was not installed.
- adb install -r Returns Success; after forcing the stop and restarting the app, the original OOB_DISCONNECT history shows Failed, failed cards, and the original body.
- Newly sent OOB_DISCONNECT_R2: only #11 is requested, showing Failed/This round of execution failed, and part of the text is retained.
- Send OOB_ROLE_GUARDS_R2: request #12–17, the two sub-tasks are overstepped file_write is still rejected, and the parent returns OOB_ROLE_GUARDS_PASS.
- Forced stop/reopening again: R2 failure and success result are retained, fixed request serial number still stops at #17, no automatic replay. The target workspace does not have a test-banned writing to the file.
- The original scene.dispatch.model has been restored to debug-llmthu-glm/GLM-5.1 before acceptance; no original provider or original session was deleted.

End: Back to the pre-acceptance session, select GLM-5.1 through the real model selector, semantic label confirmation; close the local fixture service. Test conversations and screenshots are retained without clearing the app data.
