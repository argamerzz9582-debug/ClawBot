# Original ACP Life cycle: Cancellation of the persistence of results

## The Responsibility Border

Conversation → ACP Session → prompt reservation / Turn → Item。

Cancelled result by original session/prompt Returns the value into ChatConversationRuntimeCoordinator and AgentEventReducer; not based on text, stop button clicks, or network silence inference. Repeated PromptResponse, which has requested a check to refuse to be late, does not increase the state machine, timer, retry, number of rounds, or Token upper limit.

## Modifications

- The original reducer saves the official message when completing the existing message stopReason to the original news. streamMeta;The same message preserves the body, tool record, and identity.
- The original timeline shows that Cancelled/ has been cancelled, and supports both the text that has been output and only the tool records. Failure of ordinary tools does not mean that the whole round of failure.
- Existing failure cards are prioritized to maintain a failure display; no to uncover the error card or modify ACP wire.

## Automation

137 Coordinator, Timeline, and Header test passed (/tmp/oob-lifecycle-tests-final.log). Add-on coverage: Cancellation after half output, serialization recovery, repeated successful response not rewriting cancellation, tool-only cancel without hiding, canceling, and failing headings.

Dart analysis without error; agentEventReducer's two existing nullable prompts are still there (/tmp/oob-lifecycle-analyze.log), and this round is not refactored.

## Emulator Practical App Actions

emulator-5556, dedicated test dialogue. scripts/role-protection-provider-fixture.mjs Use the local test provider to maintain the connection after outputting OOB_PARTIAL_BEFORE_CANCEL; send Reply OOB_CANCEL_BASELINE via the real input box and click the Real Stop button.

- UI shows Cancelled, some body and time-consuming reservations.
- The server-side observation connection is closed with only 1 request and no automatic replay.
- Force the stop/reopening of the app, re-enter the dedicated conversation and scroll to the wheel, still showing the Cancelled and the original text.
- Screenshot in docs/verification/lifecycle-cancel-e2e-20260906/.

This is a failure injection of the agent operating real App + Controlled Provider, not a human user trial, and not validating the quality of the real model.

Final integration APK build success (/tmp/oob-lifecycle-apk.log, 3m11s), adb install -r returns Success. After installation, the re-opening still shows that the part of the body has been canceled, and the current model has been restored GLM-5.1; final-installed.png records this state. No application data was cleared.
