# Codex Plan output compatibility repair

Status: Determines that the protocol resolution defect has been repaired; directional testing, official CLI and the simulator actual Plan UI process passed. This round of users clearly adopt the simulator acceptance. It was also found that the recovery defect of the treated confirmation box, which has not been repaired, cannot claim that the entire confirmation life cycle was all passed.

## Evidence and Causes

Project Kotlin ACP SDK 0.30.1 PlanVariant and PlanRemoved require id; the planned extension with the official codex-acp 1.10.0 installed is using planId. Apply initialize to declare the plan capability, Codex and send plan_update instead of normal agent_message_chunk. The native type parsing throws MissingFieldException, and the event has not yet entered the display reducer.

Add codexPlanWireReachesTypedSessionUpdate and run, and it really failed before repairing. True Codex CLI + official ACP with the local controlled Responses service, select Plan through the session return of the collaboration_mode configuration option: both Provider configurations return the full plan with planId, the ordinary assistant text is empty, the official end_turn normal. This behavior is independent of the user's mobile phone, there is no user device log, can not assert that its device only one reason.

## Scope of restoration

Reuse AcpHarnessAdapters.codex.normalizeStdioLine, in SDK Before the decoding, only right. session/update's plan_update.plan and plan_removed Complementing the same identity id. Retain the original field and the full text; there is no id to cover, no other method or tool input. Overwrite markdown, items, files, deletes, and decompands, etc. No user settings, Agent loops, event streams, retry, or historical sources were added.

This is a thin compatibility processing for unstable extended version differences at both ends; the two-seponge version should be removed after alignment. The version and installation portals are already managed in the Agent directory and managedInstallCommandAsset, and no additional configuration engine has been built this time. Nor does it implement or validate Agent self-update management.

## Verification and execution entrance

- ./gradlew --no-daemon --no-parallel:app:testDevelopStandardDebugUnitTest --tests '*AcpSessionUpdateMapperTest' --tests '*AcpHarness*Test': Passed, where mapper 18 items are adopted.
- cd ui & & flutter test test/services/agent_event_reducer_test.dart:193 items to pass.
- node scripts/verify-installed-harness-adapters.mjs /tmp/oob-all-harness-acceptance app/build/reports/harness-adapters codex plan: official CLI two cases passed. CLI_DIRECTORY must be installed for isolation test; the directory should contain the true Codex and codex-acp 1.10.0.
- node scripts/verify-codex-completed-messages.mjs /tmp/oob-all-harness-acceptance app/build/reports/harness-adapters: The original 8 text/failed case passed.
- developStandardDebug APK is built and saved independently in app/build/outputs/codex-plan-20260908/ClawBot-codex-plan.apk, SHA-256 e575c8d94bdad35ea435acf1107fbfeb4dafe869985251d6c893a00a41ccce7c.

The evidence is in artifacts/codex-plan-2026-09-08/. The emulator emulator-5560 retains the data installation package; the AVD does not have Codex/ACP installed and cannot be successfully considered as a Plan interface acceptance. There is currently no physical mobile phone connection; you still need to actually switch Plan, display plan, repeat updates, end, restart recovery, and cut back to Default acceptance. The real fee model is not called.


## The emulator actual UI validation supplement

The user clearly requires the acceptance of the current round of use of the simulator. Set up via app → Agent mode → Codex Install Install is real. Codex 0.153.4 / ACP 1.10.0The installation packet hash is consistent with the above file. Use the existing debug configuration to configure the import binding of the local controlled provider; there is no writing synthesis history instead of real UI operations.

- Executable entry: Start `node scripts/fixtures/codex-plan-provider.mjs`, set the isolated AVD test provider to `http://10.0.2.2:18769/v1` / gpt-4o / synthetic credentials, and run `node scripts/verify-agent-user-journey.mjs emulator-5560 scripts/fixtures/agent-user-journeys/codex-plan-output.en.json <evidence-directory>` in the new Codex conversation.
- 27 steps through: Select read-only permissions and Plan in the app. Implement this plan? The confirmation box shows → Reject → End of Round → Expand the program text → After restarting, expand View → Cut back to Default → Normal Reply → Restart the recovery reply. See also artifacts/codex-plan-2026-09-08/ui-persistence/result.json.
- The first round of ui-first failure retention: the app's full access policy automatically approves the implementation of the plan; the test service incorrectly extracts the mark from the historical assistant message, resulting in DONE_DONE. The correction test service only takes the mark from the user message and distinguishes between the official implementation request. The production code has not been modified for this purpose.
- The Mode and App global permissions for Codex are different entry points. This round actually gets the confirmation box through the App Read-Only permissions, and does not change only Codex Mode as a proof that needs confirmation.

### New Discovery: Recovery error of the processed confirmation box (not fixed)

After the refusal to implement, the round is over. The history after the restart still appears with the clickable Allow/Reject button. The program's text and Default reply itself recovered successfully, but the confirmation state was incorrect.

Add a failure regression `codex-plan-resolved-approval.en.json`, which runs in the completed test conversation above, requires that the old confirmation box does not have a clickable button after restarting. Actual failure in step 3 assertAbsent (allowed); the evidence is in approval-recovery/result.json. This use case does execute and fail, and does not count towards the 27-step pass result. The permission button that has not yet expired is not speculated on its subsequent behavior.

Native controlled services are only available as a substitute for model generation, with native apps, official CLI, ACP decoding, display, confirmation, and persistence all actually running. There is no verification of the planned quality of the real model.
