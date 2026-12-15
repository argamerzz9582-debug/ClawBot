# ClawBot file read simulator acceptance

The user's current round clearly requires the simulator to be tested. This report only represents the verification of the simulator, does not represent the acceptance of the physical mobile phone, and does not modify the long-term default rules of "all bugs need to be tested".

## Environment and manner

- Android 13 ARM64, isolated AVD `emulator-5560`, 2 GB RAM, Java heap growth limit 192 MiB.
- Installed APK SHA-256 is consistent with this round of build file: `8698d4fbd47fb80a69f90ededc529d62484ac27a9a64180a85dd7fb063338833`.
- ClawBot mode, test Provider `oob-emulator-regression`, native controlled HTTP/SSE interface; no external real model was invoked.
- Create a new conversation, send a message, click to stop, switch conversations, and restart with the actual UI. File reads, model requests, ACP status updates, and historical storage are all run by the app itself.
- Use unique markings per round to prevent old successful messages from satisfying new tests; test the backend to verify the file content, image hashing, and duplicate results. Save screenshots and step reports.

## Repeatable operation

Use the isolation emulator preparation in the previous two file/image reports to put the sample of `/tmp/oob-file-repro` and `/tmp/oob-large.png` in the app test workspace. Do not write the test provider configuration to the main phone.

```bash
OOB_FILE_TEST_DIR=/tmp/oob-file-repro OOB_FILE_TEST_IMAGE=/tmp/oob-large.png \
  node scripts/fixtures/file-read-provider.mjs

# Run after creating a new empty ClawBot conversation; the script adds a unique runId itself.
node scripts/verify-agent-user-journey.mjs emulator-5560 \
  scripts/fixtures/agent-user-journeys/clawbot-file-read-regression.en.json \
  docs/testing/artifacts/clawbot-emulator-acceptance-2026-09-07
```

`CANCEL` The scene first actually reads the HTML home page, and then let the model continue to wait. UI to stop. It tests a file-read-renewed follow-up cancellation, not a slow disk I/O.

The `HOLD` scene also waits after reading to switch sessions. The test backend can return the normal completion response of the waiting request by listening only to the machine's `POST /fixture/release?marker=...`; there is no bypass of ACP directly injecting the result into UI.

## Initial Test Scripting Issues

The first round of two HTML scenes pass, and the test backend incorrectly mixes the text content array when the string JSON is decoded and returns HTTP500; the app shows that the round failed and the process did not exit. This is a test fixture error and cannot be counted as an app image regression. It has been corrected to extract text envelopes from an array of graphics and retain the image SHA-256 check.

The first round of screenshots and request logs remain in `artifacts/clawbot-emulator-acceptance-2026-09-07-fixture-failure/`, followed by a new runId, a new conversation that runs the full process without deleting the original failed conversation.

## Actual results

This round of scenes has been verified by the simulator, including automatic steps and well-documented manual testing; not an automated report from start to finish. No production adapters were added to pass the test or modified for external Harness loops.

| Scene | Inspections and results | Evidence |
| --- | --- | --- |
| Big HTML and Repeated Reading | 16,777,301 bytes of samples; two rounds of check the home page 65,536 characters, the next page 65,536 characters, the end of 128 characters, the content and offset/nextOffset/hasMore are correct | Home directory `result.json` steps 1–4; provider Request 1–8 |
| Big Figures and Repeated Readings | 18,027,082 bytes PNG; the first time and restart, after switching the session to read again, the model received the original image SHA-256 are `04c39e50a1b369a3580e9b0723f213bc980642599269530a4e48ebdadd1b5956` | Main reporting steps 5–6; `image-preview-complete/`;Requests 9–10, 21–22 |
| The picture shows | The thumbnail can be seen in the expansion tool results, click on and enter the full-screen picture, return the interface can still be operated, the process PID to maintain 20218 | `image-preview-complete/expanded.png`、`fullscreen.png` |
| Binary document recognition | PDF type sample returns binary metadata and is not decoded as text. Not PDF parsing or reader acceptance | Main reporting steps 7–8; request 11–12 |
| Cancellation and continued use | HTML home page read follow-up answers wait, click Stop; HTTP stream disconnected, official PromptResponse is cancelled, the interface retains part of the output and restores Send; then read the specified text line successfully | Main reporting steps 9–14; `12.png`;Request 13–16; `lifecycle.log` |
| Restarted | After the two actual processes are restarted, the results and cancellations are restored; no re-calling the model. | `restart/result.json`, screenshot; PID 15306 → 19989 → 20218;Recovery of records |
| Conversational Parallelism and Attribution | A. After reading HTML, wait; the new B reads the specified text line and completes it, and the model request does not contain the marker A. In the B page to let A end normally, B does not appear A content, return A can see the results | `switch-a/`,`switch-b-complete/`,`switch-return/`;Request 17–20 |

All controlled requests total 22 times, the file results are asserted, and there is no duplicate tool result or Provider check error. Check the corresponding App PID, time-range log, did not find `OutOfMemoryError`, `FATAL EXCEPTION` or `ANR in`; see also `log-review.json`. This is not a guarantee for arbitrary file size, all formats, other devices, or real model services.

## Automation interrupts and resets

- The main process step 15 is an error at the ADB call. The old report only records the call point and does not reverse the exact ADB error cause. The actual process has changed from 15306 to 19989, and the interface has regained its original history. Retain the failure report and independently re-execute the restart, complete message, and cancel state assertions, all three steps. The runner's code/status/signal record has been added to avoid the next loss of process error message.
- After switching to B, the input script records the click sent, but the screenshot and the new UI snapshot proof draft have not been sent, and the Provider does not have a B request. Stop waiting for the script, use the new semantic Send control to send the reserved draft once, and then complete the B result with the session isolation check.
- The observation assertion that the "clicking the input box must be emptied after clicking" has been added to the input script, and is not automatically re-sent. When the supplement image is tested, the assertion is found again that the draft is not sent, and the correct return fails; after checking that there is no request for the message, manually click Send, and the original image check and image UI check pass. No unsensed steps are recorded as successful.
- The specific UI cause of the two-time transmission phenomenon is not located; at that time, the keyboard and text selection floating layer can be seen. This is reserved as an input automation restriction and is not due to file reading, nor does it modify the app lifecycle accordingly.

The evidence list is `docs/testing/artifacts/clawbot-emulator-acceptance-2026-09-07/`. This round of modifications relates only to test fixtures, test scripts and reports; the installation package is built for the existing repair of the hash recorded in this report.
