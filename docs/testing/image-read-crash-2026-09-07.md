# file_read image reading memory overflow and flashback verification

## Scope and Evidence

The user report from another phone: the app exits after the picture is briefly displayed. The phone is not connected and no original image, model or logcat has been found. This time, on the isolated Android 13 ARM64 AVD `emulator-5560`, a matching memory error link was restored and repaired, which is not equivalent to the original acceptance.

- AVD: OobCleanInstall20260907, 2 GB RAM, Java heap growth limit 201326592 (192 MiB).
- Application: `com.clawbot.ai`, develop standard debug.
- Provider: locally controlled HTTP/SSE fixture, test configuration name `oob-emulator-regression`; no external model was called or the real API key was used.
- Small figure: 1272×2800 JPEG, 1154161 bytes; the full tool read and model renewal before repair was successful.
- Large figure: 3000 × 2000 random RGB PNG, 18027082 bytes.
- Big picture SHA-256:`04c39e50a1b369a3580e9b0723f213bc980642599269530a4e48ebdadd1b5956`.

## Reasons confirmed

1. The original image path reads the file completely and then generates multiple Base64 bytes/strings. The standardized data URL is also replicated repeatedly. The model request is encoded, parsed, and recoded by the whole JSON.
2. 14:01:29, the original request code is in `HttpAgentLlmClient.streamRoutedTurn` / `JsonToStringWriter.ensureTotalCapacity` Application 108550104 bytes, triggered OOMThe Loopback ACP Interrupted.
3. After eliminating the buffering of the bulk of the request, 14:16:16 further reproduces the true process exit: `FATAL EXCEPTION: main`, `StandardMessageCodec.readValueOfType` / `StringFactory.newStringFromUtf8Bytes` Application 96156472 bytes failed. Image of Base64 ACP rawOutput brought in Flutter Cards and nested original results, along with historical messages JSON Returns the native layer, resulting in multiple huge strings. The historical permanent entrance is `ConversationHistoryService._replaceNativeConversationMessages` / `replaceConversationMessages`;The main thread has crashed during the MethodChannel decoding phase before entering the business processor.
4. Independent error branch: After the image encoding fails to return null, `file_read` originally read the binary image as text, further amplifying the failure.

The main thread crash stack: [reproduced-main-thread-crash.txt](artifacts/image-read-2026-09-07/reproduced-main-thread-crash.txt).

## Restoration of boundaries

- `AgentImageAttachmentSupport`: Direct encoding of Base64 from the file stream; the normalized URL remains the original string reference. Retain the original chart, do not shrink the graph, do not add an attachment size quota.
- `AgentWorkspaceAttachmentSupport`: Ordinary file read is allocated by file length, avoiding ByteArrayOutputStream expansion and reproduction.
- `FileToolHandler`: The image read fails to go to the existing tool error result and does not fall back for text reading.
- The local image reuse of `ClawBotAcpConnection.toolResultAcpPayload`:`file_read` is already ArtifactRef/androidPath, which is displayed through the existing `imageUrl`. The picture binary does not enter UI rawOutput; the model tool continues to use the full `imageDataUrl`. Other tool images without local files still retain the original behavior.
- `HttpAgentLlmClient` / `HttpController`: OpenAI Chat Completions / Responses Normalization of the JSON tree, and finally written by OkHttp stream; keep Content-Length and do not rely on the service provider to accept chunked uploads. Existing string call entry and test injection compatibility without increasing retry or lifecycle owners.
- Request diagnostic log to retain the structure and image type, omitting inline image binary; the actual network request remains unchanged.

This time, no new ACP status, replay, callback bus or second set of reducer; there is no change in model configuration, sandbox permissions, or long-term memory API.

## Verification

- 113 items Kotlin Related tests passed: image encoding, attachment reading, 24 MB inline diagram JSON/HTTP Write in segments and re-instigate,UTF-8 Content-Length,ACP The photo results,ACP presentation,LLM SSERouting and OpenAI Responses/headers.
- 192 items Flutter `agent_event_reducer_test.dart` passed the test.
- Add the segmented content of the large graph transfer to write the assertion, and the complete HTTP body does not enter a large buffer; verify that the original graph is used with padding, the reference multiplex of the normalized URL, and the UI result size and the model image content do not affect each other.
- After the first fix, the large figure read: the model continues to answer the request 24086400 bytes, the fixedture checks the original SHA-256 consistent, UI shows `OOB_IMAGE_LARGE_DONE`, read the file Success.
- The expansion tool records visible image thumbnails; after clicking the full screen preview is normal.
- Restart after forced termination of the app: history completion reply and image record retention; the expanded image is displayed from the local file. The restart itself does not trigger the model request or tool replay.
- After restarting, read the same graph again: renew the request 24095699 bytes, SHA-256 is still the same, and the second time it shows `OOB_IMAGE_LARGE_DONE`. Two successful processes PID 10790, 11345 did not appear OOM/FATAL.
- The emulator has been installed and does not represent another phone that has installed user feedback issues.
- The earlier Interrupted record in the screenshot comes from the failed reproduction of the reservation, without deleting the history to cover up the problem.

Screenshots: [Completion and thumbnail](artifacts/image-read-2026-09-07/large-image-completed.png), [Full screen preview](artifacts/image-read-2026-09-07/large-image-preview.png), [Re-recorded after restart.](artifacts/image-read-2026-09-07/large-image-after-restart.png).

## Repeated operation

Using the isolation emulator, first build/install debug APK and initialize the work area. Do not write the fixture configuration to the user's main mobile phone.

Generate the original test plot (Pillow is required):

```bash
python3 - <<'PY'
import random
from PIL import Image
Image.frombytes('RGB', (3000, 2000), random.Random(47).randbytes(18000000)).save('/tmp/oob-large.png')
PY
adb -s emulator-5560 push /tmp/oob-large.png /data/local/tmp/oob-large.png
adb -s emulator-5560 shell run-as com.clawbot.ai mkdir -p workspace/oob-image-repro
adb -s emulator-5560 shell run-as com.clawbot.ai cp /data/local/tmp/oob-large.png workspace/oob-image-repro/large.png
OOB_IMAGE_TEST_FILE=/tmp/oob-large.png node scripts/fixtures/image-read-provider.mjs
```

Another terminal configuration isolated provider, select ClawBotAi/ClawBot mode and send it from an empty draft:

```bash
CLAWBOT_TEST_API_KEY=fixture-only CLAWBOT_TEST_BASE_URL=http://10.0.2.2:18769/v1 CLAWBOT_TEST_MODEL=gpt-4o node scripts/configure-agent-test-provider.mjs emulator-5560
node scripts/send-agent-test-message.mjs emulator-5560 OOB_IMAGE_LARGE
```

The fixture must receive an image tool result of `file_read`, the original graph is consistent, and return `_DONE`. At the same time, record the crash buffer, check the preview of the picture, and read it again after restarting. The small plot test can put JPEG in the same directory `small.jpg` and send `OOB_IMAGE_SMALL`.

## The final installation package

- Build success: `/tmp/oob-image-final-build.log`(113 native tests + APK).
- Installed and used in the repository to pass the 18 MB original test again: renew the request 24104998 bytes, the original image SHA-256 is consistent, PID 12182; the interface shows the third time `OOB_IMAGE_LARGE_DONE`(8.2s), no OOM/FATAL.
- APK：`app/build/outputs/image-read-fix-20260907/ClawBot-image-read-fix-debug.apk`。
- APK SHA-256：`d8a92ffdee76cef9e75c9433fbcdbeecc327a24d33a854213d7126db8803900e`。
- The final version retains HTTP Content-Length and is written to the test via Unicode/original plot segmentation.

The final interface: [final-apk-completed.png](artifacts/image-read-2026-09-07/final-apk-completed.png). Stop the local fixture service after the test; the emulator retains the test history and isolated test configuration, and the fixture needs to be started by following the above command before resending.
