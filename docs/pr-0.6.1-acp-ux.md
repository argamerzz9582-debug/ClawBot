# PR #522:0.6.1 ACP Content integrity and chat experience repair

## Current delivery status

This time, according to the general ancestor of the entire branch relative to main, not only the most recent Markdown repair. PR Keep Draft: There are currently test failures and do not claim to be commed or published. Stop adding new functions and further refactoring, this end is only sorting, verifying, submitting existing implementations.

Versions are 0.6.1(versionCode 11) and are upgraded from 0.6.0.3(10). The previous version has covered the installation successfully, but it cannot represent the latest submission that has been installed or completed the real machine acceptance.

## Scope of cumulative changes

Statistical baseline: `cc5b976578fcefe8d2168c01c846e080bb1e8fc1` (common ancestor of main and branch after this fetch).

| Category: Classification | Number of documents | Additional lines | Delete the line |
| --- | ---: | ---: | ---: |
| Production implementation/configuration | 138 | 4244 | 8650 |
| Test/Script | 89 | 7329 | 2446 |
| Documentation | 5 | Update with Delivery Records | — |
| Total | 232 | GitHub's final diff | GitHub's final diff |

Production implementation/configuration net reduction of 4,406 lines; the increase in testing does not mean the addition of a new business framework. Classification by path statistics, belongs to the review assistance, not code quality score. This commit includes configuration, workspace, and rendering fixes that have not been submitted before; do not submit Flutter crash log, APK, key, or device data.

## Functional changes

### 1. Content and history are more complete

- Tool results, terminals, files, browser observations, attachments, skills, memory retrieval, and history recovery remove a number of application default character numbers, number, depth, and truncated policies.
- History DAO no longer only projects the content after truncated; retain inference with tool results, reducing "executed but post-recovered facts are lost".
- Word/Excel/PowerPoint previews are no longer cropped by fixed paragraphs, worksheets, determinants, slides, or cell characters.
- WebChat Inlet synchronization such as file read, terminal output, and MCP results reduces default cropping. The summary card can be short, but it cannot be lost because of the original details.
- memory write to stay explicit, timing is optional; remove hidden failure learning writes and retrieval/injection croppings without migrating or deleting existing memory data.

"No application default limit" does not mean unlimited device resources. System permissions, protocol verification, cancellation, the scope specified by the caller, and the actual environment restrictions still exist. Permissions and security protection cannot be deleted because it is a custom implementation; large file memory, disk growth, and resource depletion still require real-world testing.

### The result of the execution of 2. is only determined by the existing ACP request the owner to decide

- Keep Conversation → ACP Session → Request → The existing attribution of Item, complete, cancel, fail to converge to the prompt response/real exception, and the existing explicit cancellation entry.
- Delete the old state/thread/turn notification, snapshot, and page catch a repeated end-of-reference judgment for the same request; no additional error message is inserted.
- session/cancel The response is not impersonated as prompt is completed; the late result cannot end the next request or write to another session.
- Unrepare the fact that the output text and the executed tool are left and do not replay the executed action. After the preparation phase is stopped, the late creation session is processed.
- History and remote snapshots are responsible for merging, not inferring the current request end state based on snapshots, and not erasing submitted user messages.
- Remove pseudo-user prompts for fixed model wheels, automatic summary retry, automatic length renewal, and repair tool calls; real transmission retry is still the responsibility of the existing transmission layer.
- Remove static tool classification/visibility and sub-agent ability cropping, and the ability to converge to the current Harness/tool environment.

This unification is the final decision of the request, which does not mean that all old content fields, historical compatibility, or third-party bridging have been deleted.

### The 3. tool work card is consistent with the real execution

- The streaming tool call has a real id and name to display the current parameter, and the current parameter can be displayed without a complete JSON; display is not the same as execution.
- pending is shown in preparation and is no longer inferred to be in the process of being executed or waiting for user approval; the real permission request is processed along the existing permission card.
- Request termination of the success/interrupted tool; retain the most recent state of truth.
- Network outages, model rejections, and incomplete tool parameters show more accurate reasons for no longer having no basis to claim that "an automatic retry has been made"; not a complete call is not used to execute.

### 4. Provider, Adapter, and session configuration

- The model cache follows the saved Provider identity/revision; legal empty directories can replace the old cache, temporary credentials query does not contaminate the storage configuration, and the late response does not cover the new configuration.
- Customize Adapter Keep user commands, parameters, environment, and API configuration without accidental deletion due to the inclusion of ClawBot; the save configuration does not proactively interrupt the running process, and the next time the process starts using the new configuration.
- The model selects to save and check the provider attribution by session. Chat has an input area access model and parameter layer, read ACP configOptions and write along setSessionConfigOption; the external option is not in the Flutter alternative vendor life cycle.
- The current built-in ClawBot actually still declares the default/none/low/medium/high/max inference gear, default does not send override, and the switching model resets to default. This is a local statement, and not all providers that have been verified support all gears; this is subject to the current code and fixes the earlier "completely do not declare the file" stage record.
- Ordinary session startup read cache; user-explicit refresh configuration refreshes the model directory. The current Node source code contract conflicts with this explicit refresh path, see the list of failures.
- Bullet-layer avoidance keyboard; the workspace directory primary refresh is changed to asynchronous IO and ignores the outdate directory results, avoids synchronous scanning during page refresh/swipe, and retains the load and error status. Not all workspace synchronization IO has been cleared.

SDK is still ACP Kotlin 0.30.1; claude ACP bridge fixed 0.74.0, Codex ACP bridge fixed 1.10.0, other directory items may still be latest/next. Do not claim that "all are replaced by the official new kernel" or "any Harness has been verified". The existing configuration audit, encrypted snapshot, and rollback belong to the host configuration capability, not the official ACP life cycle; the platform security realization is still waiting for the real machine acceptance.

### 5. real-time Markdown rendering

- Delete the output to end to show a plain text preview of the real table, split the front and rear segments by the old character offset, and hide the branch of incomplete table text.
- The full text is currently handed over to the existing Markdown packaging components, the table is complete, the follow-up line continues to be updated, and the original text is not fully retained.
- This production file was a net 281-line reduction with no new parser, dependency, or ACP life cycle.
- Retain formulas, resource links, select replications, and existing custom Markdown extensions; it is not completely replaced with a native parser. Potential automatic format repair risk is assessed separately, and this time it does not continue to be refactored.

## This re-validation (no cumulative number of repeat runs)

| Validation layer | This result | Description |
| --- | --- | --- |
| Flutter Full test directory | 1076 Passed, 32 failed | 1,108 items; replace the previous directional test numbers without claiming that all passed |
| Android app JVM total | 885 Passed, 2 failed | 887 items, 126 suites, 0 errors/skipped |
| Node Unified Entrance | 57 Passed, 1 failed | 58 items; after failure, the unified script exits early and the other layers run separately |
| WebChat | 12/12 by | typecheck and build; not done with browser acceptance |
| APK to build | Passed (14 seconds) | The joint command for testing and construction failed first during the test phase. Independent assemble is successful, not equal to the test. |
| The Diff Format | git diff --cached --check | Not the same as full code or security audit |

Previously rendered 37 items and related session/tool 313 oriented passes, have been included in the full execution, do not add up again. No real Provider smoke, the latest APK mobile phone installation, long-term large output pressure, history/memory real machine recovery.

### The current list of failures

- Android the AgentTerminal ToolDefinitionTest Ubuntu,Alpine The two name/distribution definition assertions failed, which is consistent with the two failures of the existing remote CI.
- Node:ClawBot session startup uses the Provider cache and restores session-owned selection.The whole file prohibits the source code assertion of refreshAndGetModels to hit the explicit refresh method; tests or implementations that need to be checked and started/refresh semantics as actual cannot be directly ignored.
- Flutter:chat_message_list_test 8 items (final display, folding and avatar); scene_model_setting_page_test 10 items (directory loading, refreshing, selection); chat_history_page_test 1 item; agent_request_card_test 2 items; onboarding_choice_page_test 1 item; clawbot_flow_execution_center_page_test 3 items; clawbot_error_widget_test 1 item; image_preview_overlay_test 4 items; item app_background_widgets_test 2.

These are the distributions of failure, not root causes. The product regression, the test fixtures are outdated and the local environment has not been identified on a case-by-case basis, and it has not been proven that they are all from this PR. It is not possible to use "all old tests" as a basis for consolidation.

### The persistent recovery entrance

```bash
# Existing targeted entry point; currently exits after a Node failure
bash scripts/test-agent-runtime.sh --offline

# Full verification for this change; run each layer independently to collect complete results
(cd ui && flutter test --reporter expanded)
./gradlew --offline --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest
./gradlew --offline --no-daemon --no-parallel :app:assembleDevelopStandardDebug -Ptarget=lib/main_standard.dart
bash scripts/test-agent-runtime.sh --offline --skip-gradle --skip-flutter --skip-webchat
(cd webchat && pnpm test && pnpm run typecheck && pnpm run build)
git diff --cached --check
```

## Pre-merger conditions

- The above-listed test failed and rerun CI in the latest submission; the green light is not reached by expanding the refactoring, falsifying state, or relaxing assertions.
- The latest APK overrides post-install validation of continuous conversations, work cards, streaming tables, cancellation/session switching, and model configuration.
- Validate history, memory, configuration recovery, and large output of actual resource performance.
- Retain the necessary security checks, prioritize reducing duplication of implementations with error inference, and not take the removal of all protection as a goal.

## Records and Borders

[Current implementation and remediation record](acp-runtime-minimal-refactoring-conclusions.md) Preserve the historical process; this page is the latest cumulative delivery status, taking precedence over the old-stage "Full Green/Installed" statement. [Modification of pre-audit](acp-runtime-custom-logic-inventory.md) and [Phase of Strategic Audit](acp-runtime-policy-audit.md) are archived only. docs/harness-engineering.html is a static description, not a new page applied.

Previously, the successful installation of mobile phone coverage belongs to the old construction evidence, and the latest version of the acceptance is not checked accordingly. PR does not contain a key, signature configuration, APK, build product, or a local crash log.
