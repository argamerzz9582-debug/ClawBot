# File reading memory regression: HTML, text, and binary

## Introduction of time and location

The following date is Git commit time (Beijing time), which does not mean the user download installation time. Submitted from the local full Git history, remove is `https://github.com/omnimind-ai/OmniBot.git`.

| Time | Submitted | Change |
| --- | --- | --- |
| v0.6.0.3 Baseline | `8dc72e554` | `FileToolHandler` returns 8000 characters by default, with optional parameter limit of 128–64000; but the bottom is already `file.readText()`, so the old version also has the hidden danger of full-text distribution. |
| 2026-09-02 02:19:10 | [`051eb544`](https://github.com/omnimind-ai/OmniBot/commit/051eb54429c5d72d06e8c4001dcfd0b1d032fa95) | `FileToolHandler.executeFileRead` changed the default 8000 characters to `runtimeSettings.fileReadMaxChars`, which sets the default null, resulting in the default return of the full text. This is the clear introduction point for text return volume regression. |
| 2026-09-05 15:54:59 | [`49b7b520`](https://github.com/omnimind-ai/OmniBot/commit/49b7b5205ae962fb56270a0b4d7db9a454f2f81e) | `AgentImageAttachmentSupport` Delete the model picture and history preview compression, and change the original figure data URL; the file reads and removes the runtime cap source, leaving only the explicit maxChars. |
| 2026-09-05 23:56:12 | [`85939b735`](https://github.com/omnimind-ai/OmniBot/commit/85939b73512be22b492b95c8f3d6f901a3f98131) | `FileToolHandler` deletes the remaining maxChars parameter and truncated the branch, always returning the full sliced text. |
| 2026-09-06 00:57:24 | [`9a02db13a`](https://github.com/omnimind-ai/OmniBot/commit/9a02db13ae88eaa589d0903805f809b11c770634) | These changes go to v0.6.1 / PR #522 (version 11). |

The root cause is that after the compression/return limit is cancelled, the original full-text read and multiple JSON packages are not eliminated at the same time. `AgentEventAdapter.toolResultContent` puts previewJson, rawResultJson into the tool result at the same time, and the history and channel will copy the string. The above changes amplify the existing memory hidden dangers; all the relevant mechanisms cannot be said to be introduced in September, nor can it be asserted that every exit of the original feedback phone is this reason (the phone does not have the original logcat).

The actual picture crashes and the previous round of repair are shown in [Photo Verification Report](image-read-crash-2026-09-07.md).

## HTML Reconsurvement

- Isolated Android 13 ARM64 AVD `emulator-5560`, 2 GB RAM, application heap growth limit 192 MiB.
- Use a local controlled provider without calling an external model; read a approximately 16 MiB, a single line of long HTML on the image repair that is already in effect on APK.
- 2026-09-07 14:34:32, PID 12182 In the JSON encoding office of `AgentEventAdapter.toolResultContent` apply for 134221976 bytes (about 128 MiB) failed, `Loopback ACP server failed`.
- The HTML test resuppliment is that OOM causes the agent to interrupt and the process is still there; it is not the main thread process that exits the image test.
- [The original failure stack](artifacts/file-read-2026-09-07/html-before-oom.txt).

## Restoration

Follow the existing Conversation → ACP Session → Turn → Item, and the owner of the `file_read` tool. There is no increase in the life cycle, retry, replay, or second reducer.

- `AgentFileReadSupport` is read as Reader streams, up to 65,536 UTF-16 character units per page, returning offset, returnedChars, hasMore, nextOffset. Continue reading using nextOffset, passing lineStart at different times. Retain the original file with no total file size quota.
- The line read no longer constructs the entire string and row list first; retain CR/LF/CRLF, continue to be consistent with the original text, paging does not unpack the valid Unicode proxy pair; support for UTF-16 BOM.
- PDF, audio and video, archives, and files that detect binary control bytes return metadata and original file attachments and are no longer decoded incorrectly by UTF-8. When it is necessary to extract the content, it is handled by the corresponding analysis tool; this is not the PDF/OCR content extraction function.
- `FileToolHandler` to the same return payload is encoded only once. The existing model result and the UI projection boundary remain unchanged.
- The tool description clearly pages continue in a way that avoids using a single page as a complete document.

## Verification

- 55 items Kotlin test through: 4 new files read, 8 items of image attachments, tool image ACP payload 2 items, both ACP presentation 41 items.
- The new test covers long, single-line limited reads, Unicode/line-on-line cross-page lossless recombination, row intervals and EOF, binary recognition, and UTF-16 text.
- APK was successfully built to overlay the installation to the same isolation emulibrator. PID 12922: HTML The same logic turn reads the home page, the next page, and the end, and the controlled Provider checkback value is exactly the same as the original slice, with a length of 65536, 65536, and 128; received `OOB_FILE_HTML_DONE`.
- HTML Maximum Renewal Request 349642 bytes. The tool still contains history when it enters the next round after completion, and this value cannot be used as the total upper limit for requests for arbitrary long conversations.
- PDF `file_read` Returns kind=binary, contentAvailable=false, no text content, completes `OOB_FILE_PDF_DONE`. Test PDF is a binary recognition sample, not a renderable PDF, and cannot be accepted as a PDF page preview.
- The text specifies lines 2 and 1, returns `second line\n` (12 characters) accurately, completes `OOB_FILE_TEXT_DONE`. After restarting the history reservation, PID 13733 manually sent a new text round through the same assertion again; restarting itself did not make a model request or replay tool.
- The collection log of the two repaired processes does not appear OutOfMemoryError, FATAL EXCEPTION, or Loopback ACP server failed. [Summary of verification requests](artifacts/file-read-2026-09-07/provider.jsonl),[Complete the screenshot](artifacts/file-read-2026-09-07/completed.png),[History after the restart.](artifacts/file-read-2026-09-07/after-restart.png).In the screenshot Interrupted is the restored pre-response record for the reservation.
- The original HTML SHA-256 does not change before and after reading: `a6313e3bf4d2edfabbe3d0b5519cd74e9793b1e5c212a989690a7e2b8296df95`.

APK：`app/build/outputs/file-read-fix-20260907/ClawBot-file-read-fix-debug.apk`。

SHA-256：`bf2707ed790304dfd2f42513da2886302069c166f7e77f4cb8f8fb5d40616a67`。

## Re-run

Reuse image reports for isolation AVD, test provider configuration, and workspace preparation steps. Cost Machines:

```python
from pathlib import Path
p = Path('/tmp/oob-file-repro')
p.mkdir(exist_ok=True)
(p/'large.html').write_text('<!doctype html><html><title>OOB regression</title><body><!--' + '0123456789abcdef' * 1024 * 1024 + '-->HTML_END</body></html>')
(p/'notes.txt').write_text('first line\nsecond line\n第三行 😀\nTEXT_END\n')
(p/'sample.pdf').write_bytes(b'%PDF-1.4\n%\x00\xff\x10binary fixture\n%%EOF\n')
```

Copy three files to `workspace/oob-file-repro/` of the emulator app to be accessed by the tool in the `/workspace/oob-file-repro/` path. Start to:

```bash
OOB_FILE_TEST_DIR=/tmp/oob-file-repro node scripts/fixtures/file-read-provider.mjs
node scripts/send-agent-test-message.mjs emulator-5560 OOB_FILE_HTML
node scripts/send-agent-test-message.mjs emulator-5560 OOB_FILE_PDF
node scripts/send-agent-test-message.mjs emulator-5560 OOB_FILE_TEXT
```

Each send should wait for the corresponding DONE, and then send the next; the fixture checks the content, fails to return HTTP 500 and records the reason. Retain failure turn, not automatically replayed. Restart the app when you're done, check history, and then send a new text round manually.

## Other entrance audit boundaries

- HTML preview loads the path with `WebViewController.loadFile`; the audio and video player uses file path, PDF page-by-page rendering. They do not follow the resurgenized path of `file_read` full text JSON. This conclusion comes from the source code check, without browser acceptance.
- The text/code editor `clawbot_artifact_preview_page.dart` still has the full text load of `File.readAsString`; `PdfPreviewChannel` only limits the rendering width, and the bitmap height of the extreme aspect ratio page can still be large. These are independent pending recovery risks that have not been addressed in this revision.
- Terminal output and file lists/searches are also worth a separate stress test; these entrances are not included in the scope of this passage.
- Another mobile phone that is not connected to the user feedback still needs to be measured by the mobile phone; the simulator repair verification is not equal to the original machine acceptance.
