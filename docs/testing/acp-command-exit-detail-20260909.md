# ACP Order failure details are lost

## Follow-up practical historical acceptance (final realization)

After installation, the original failure record was reopened, and old events and directly saved cards were found to bypass real-time projection. The two actual interface observations did not show the exit code, and the above 206 items cannot be used to replace the device's conclusion.

Finally extract the exit code and formatted_output converge to the existing `normalizeAgentToolCall`: simultaneously read real-time rawOutput with saved rawResultJson, only for details, without changing the current status or identity. Retract the last round reducer-specific field mapping to avoid two sets of parsing. The old card details also reuse the parser when the output and description are missing, and the database is not migrated or rewritten.

Added 4 historical events and 1 of the old card transcript, and both history and transcript keep the actual failure log before the repair. Together with real-time reducer total **217 to pass**.; both the Node contract and the journey **48 by**. The new APK `d1dc4920e1bb93a9dad8b4daa88d0cd5854fd12dc764c7d834bf398f56eb80a7` builds and retains the data to install successfully.

Run `scripts/fixtures/agent-user-journeys/codex-existing-exit-detail.en.json` with existing runner, and after two restarts, the same existing synthetic record is expanded and the details are opened, **10/10 Step by step to actually pass**, all read `Command exited with code 182`. The fixture explicitly requires the choice of conversation 7 with a synthetic run 1788953461021; not a generic use case across arbitrary history, and no re-serveted command. The runner only adds a transmission of parentLabel with both tap helper, followed by fresh coordinates and unique control assertions.

The final result and two screenshots of the details are archived in the same directory and the details have been turned off to return to the conversation. **Authentication of the standby machine**;No command was sent this time, and the actual device display of the new message is still to be verified. The sandbox execution failure has not yet been resolved.

The following is a check record of the last round of real-time repair and the middle package, which does not represent the final implementation or final device result.

The actual failure result of Codex contains `rawOutput: {formatted_output: "", exit_code: 182}`, the official status of the tool is failed, but the shared card summary is empty. The shared ACP projection only accepts the camelCase exit code and terminalOutput, missing the two result fields.

Fix the existing `_acpStructuredToolOutput` normalized field name, original rawOutput reserved; the existing tool parser displays the actual exit code only when the terminal tool has been successful/failed and summary/message/description is not available. Do not synthesize ACP to complete events, do not override the official operating status by the exit code, and do not specify any sandbox error cause. No layout changes.

Six new reducer regression overrides the empty output, has the output, runs with the exit code, completes and zero exit code, prioritizes the retention of specific error instructions, and the lack of exit code is not guessed. The first two actually failed before the restoration; after repair `flutter test test/services/agent_event_reducer_test.dart` total **206 to pass**.. A single intermediate command misused the parser test file that does not exist, changed to the actual reducer test entry, and did not count the intermediate command as passing.

`dart analyze` Three related files exit 2: no error, 3 warning, 61 info, see the archive log; it cannot be called static inspection of full green. APK was successfully built, SHA-256 `4e9b797680059fb48019b6f77fc38f76715e9af85e20834cc8368c6124413de5`, v0.6.2.2 develop debug, and the data was retained to be installed on emulator-45562 successfully.

The evidence is in `artifacts/acp-command-exit-detail-20260909/`. **The actual failed card operation and historical recovery acceptance after the installation has not yet been completed, and the simulator operation verification and the real machine verification are required.** This fix only restores the error fact that the Codex/DSH sandbox execution failure remains unresolved.
