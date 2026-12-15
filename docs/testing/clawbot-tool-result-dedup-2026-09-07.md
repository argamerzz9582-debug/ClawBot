# ClawBot tool results to go heavy

## Scope

According to the scope of the user's clear convergence, only ClawBot's own responsible tool reading, model results, and ACP to show the results. Different Harnesses are responsible for their own internal loops and tool strategies. This round does not modify the LocalAcpRuntime file callback, external Harness adapter, tool name/schema mapping, or the ACP lifecycle.

The previous round of image reading repair, general text paging continues to be retained. The paging here is a policy for the ClawBot tool to return a part of the content each time, and the model continues to read according to nextOffset, not the ACP protocol extension imposed on other agents.

## Failure to Evidence and Repair

The new `ClawBotToolResultPayloadTest` is first run on the original implementation, and both tests fail, of which the text uniqueness is asserted as `expected:<1> but was:<4>`.

Reason: ClawBot `toolResultAcpPayload` the same text is written to previewJson, rawResultJson, result, rawResult, and subsequent serialization will be copied. The model `AgentEventAdapter` repeats the same previewJson and rawResultJson.

The restoration has two serialized boundaries:

- The model results remain intact rawResultJson; previewJson omits previewJson when it is exactly the same, and both are retained, unlike each other.
- UI's ACP rawOutput Keep a structured result. When the original result is different from the preview, the complete rawResultJson is retained. No more alias copies of previewJson and rawResult.
- For ClawBot ContextResult, McpResult, MemoryResult, TerminalResult, Interrupted and other outcome types, not by tool name; independent abstracts, terminal states, image references, attachments, and actions remain semantics.
- Reuse existing shared Flutter reducer support for result without adding events, state machines, toolname conversions, or runtime components. Commatible read reservations for old history.

This eliminates alias replication of the same preview/original result, and does not claim that any large plugin result or infinite history has a fixed memory footprint. The original results, different previews, and summaries still need to be retained when there are different content.

## Back to Coverage

- Text contains Unicode, non-JSON, and full length text; the preview is verified at the same/different time as the original.
- Multiple ClawBot result categories and custom tool names go down the same de-rehearing rule.
- 193 items Flutter reducer test passed; the new case validation streamlines the full text of the result, nextOffset, duplicate event merge, and JSON historical recovery.
- Existing image original input and local preview tests continue to override image content retention, avoiding reducing the payload by deleting the image required for the model.

58 related Kotlin test passed, debug APK built successfully and overwritten installation to isolation Android 13 ARM64 emulator `emulator-5560`. There is no connection or installation to another phone for user feedback.

Practical ClawBot `file_read` Validation:

- The same about 16 MiB HTML home page, the next page, the end of the return 65536, 65536, 128 characters, the controlled provider and the original verbatim through, the interface appears `OOB_FILE_HTML_DONE`.
- The increase in renewal requests from 65,536 characters per page decreased from about 135 KB on record to about 68 KB; this is the tool result in increments, not the size or speed commitment of the entire conversation. The current history continues.
- PDF Binary Identification Sample Returns metadata, Completed `OOB_FILE_PDF_DONE`; this test does not represent PDF page rendering or text extraction acceptance.
- Test Provider adds an assertion that the model receives previewJson must not be exactly the same as rawResultJson, ensuring that the actual request of the device does not repeat the text.
- 18,027,082 bytes PNG read completed, model renewal response carries the complete original image, SHA-256 check for `04c39e50a1b369a3580e9b0723f213bc980642599269530a4e48ebdadd1b5956`; the interface shows `OOB_IMAGE_LARGE_DONE`.
- Process 14512 Completes the above test, restarts the process 15306 Keep the HTML/PDF/ image to complete the record. Restart without sending a new request or replay tool to the Provider; the acquisition log of both processes does not appear OOM, FATAL, or Loopback ACP failure.
- [Complete the screenshot](artifacts/clawbot-result-2026-09-07/completed.png),[Restarting the history.](artifacts/clawbot-result-2026-09-07/after-restart.png),[Summary of document requests](artifacts/clawbot-result-2026-09-07/files-provider.jsonl),[Image Request Summary and Hash](artifacts/clawbot-result-2026-09-07/image-provider.log).

APK：`app/build/outputs/clawbot-read-fix-20260907/ClawBot-clawbot-read-fix-debug.apk`。

SHA-256：`8698d4fbd47fb80a69f90ededc529d62484ac27a9a64180a85dd7fb063338833`。
