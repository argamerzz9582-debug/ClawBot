# ACP file reading official control with current coverage

Follow-up scope update: Users explicitly request priority to deal with ClawBot, and other Harness internal loops and file policies are their own responsibility. The result of the ClawBot public model and the de-recoveration of the results of the ACP display have been implemented separately, see [ClawBot results to go heavy](clawbot-tool-result-dedup-2026-09-07.md). The following is a record of this audit, and risks such as external ACP file callbacks are not used as an extension task for this round of ClawBot repair.

## Conclusions

Fixed and verified in the isolation emulator image `file_read` has been reproduced OOM/flash path, and the full text of the generic text `file_read` returns OOM. Text repair is valid by content type, covering HTML, TXT, Markdown, JSON, CSV, log, source code, etc., which go the same processor, not by pressing the `.html` suffix to patch separately.

It cannot be claimed that the entire file reading entrance has been repaired. External Agent's ACP file system callback, editor, search/edit, and duplicate packaging of public tool results still have separate coverage gaps. Small files are usually normal, and the risk increases with content size, parallel reading, and history; not all documents fail.

## The nature of the confirmation.

Large content first resides in the memory completely, and then in multiple strings /JSON The field repeats the result of the model,ACP UI Projection and persistence. The file size is not equal to the peak memory. Resurrected approximately 16 MiB HTML applications in the JSON encoding approximately 128 MiB failed; the image also has Flutter MethodChannel The main thread decodes OOM causing the process to exit.

Shared responsibility boundaries are data allocation between file content acquisition, model input, UI preview, and historical storage. This ACP interrupt is a consequence of OOM, and there is no evidence that a new session/turn lifecycle is required to repair.

Specific residues:

- `agent/runtime/AgentEventAdapter.kt::toolResultContent`: The result of the model tool can still contain two identical positives of previewJson and rawResultJson at the same time.
- `agent/ClawBotAcpConnection.kt::toolResultAcpPayload`:ContextResult/McpResult can still contain previewJson, rawResultJson, result, rawResult, etc., and the same content can appear four parts when serializing. Last image repair to avoid local original map Base64 from entering these UI fields; text paging controls the amount of read per read, but does not eliminate public field duplication.
- `agent/runtime/LocalAcpRuntime.kt::fsReadTextFile`: no line/limit when `file.readText()`; when there is a range useLines, a complete long line can still be allocated. The entry does not use the paging assistance function of ClawBot `file_read`. This is the memory risk confirmed by the source code, and has not yet been separately resupplyed OOM in the ACP entry.
- `FileToolHandler.file_edit` is still read and write in full, file_search is read with a whole line, and the number of default results of file_list/search is unlimited. They are not overwritten objects of the last file_read paging test.
- Flutter text editor full-text load, PDF extreme aspect ratio page rendering risk can be found in [Document reading report](file-read-memory-2026-09-07.md).

## ACP Specification

Check the date 2026-09-07, v1 document:

1. [File System](https://agentclientprotocol.com/protocol/v1/file-system):`fs/read_text_file` is a text interface that supports the optional 1-based line and the maximum number of rows; response to content. The agreement does not specify a uniform 64 KiB cap or nextOffset paging field. The character pagination of the ClawBot tool belongs to the tool contract and should not be directly inserted into the standard ACP response and quietly return the missing text.
2. [Content](https://agentclientprotocol.com/protocol/v1/content): distinguish between text, image, audio, embedded resource, resource_link. The data of the image block is required for Base64, and the optional uri is not an alternative field for data; resource_link applies to resources that are accessed by the receiver. Cross-devices cannot simply pass the local absolute path assuming that the agent can read.
3. [Tool Calls](https://agentclientprotocol.com/protocol/v1/tool-calls): content, locations, rawInput/rawOutput are used for tool reporting. The rules do not require us to customize. previewJson/rawResultJson/result/rawResult Four sets of repetitions; updates only need to send the change field.

## Specific realization of comparison

### Google official Gemini CLI

Fixed source source version `85aca163f6c73ac6ce380b5447359146b8adcae4`:

- [constants.ts](https://github.com/google-gemini/gemini-cli/blob/85aca163f6c73ac6ce380b5447359146b8adcae4/packages/core/src/utils/constants.ts#L10): The default text is 2000 lines, a single line of 2000 characters, and the file size is 20 MiB. These are Gemini's tool strategies, not the ACP standard.
- [fileUtils.ts](https://github.com/google-gemini/gemini-cli/blob/85aca163f6c73ac6ce380b5447359146b8adcae4/packages/core/src/utils/fileUtils.ts#L492): first check the file size and detection type; text has range and truncated flags, binary skipping; the supported media is given to the model with inlineData, and returnDisplay uses the document description. The model content and interface text are returned separately.
- The text implementation of the same file will still be read and split, so it cannot be said that the official implementation is all streaming reading, or that the original copy is suitable. Android Small pile.
- [acpFileSystemService.ts](https://github.com/google-gemini/gemini-cli/blob/85aca163f6c73ac6ce380b5447359146b8adcae4/packages/cli/src/acp/acpFileSystemService.ts#L51): ACP callback may not pass line/limit. It cannot be assumed that external agents will always actively paginate.

### ACP Claude adapter for tissue maintenance

This is `agentclientprotocol/claude-agent-acp`, not the Anthropic closed source Read engine as the official implementation of ACP. Fixed source source version `3e23c5b960b66a6d2c892e7524c952e731c076a7`:

- [Read Display Conversion](https://github.com/agentclientprotocol/claude-agent-acp/blob/3e23c5b960b66a6d2c892e7524c952e731c076a7/src/tools.ts#L657): Constructs the user display content with a structured text result, identifies truncatedByTokenCap and retains the truncated prompt.
- [Media conversion](https://github.com/agentclientprotocol/claude-agent-acp/blob/3e23c5b960b66a6d2c892e7524c952e731c076a7/src/tools.ts#L1035):Base64 image to standard ACP image; the PDF document results give a short type/size description of UI, avoiding using several MB documents Base64 as display text.

## Follow-up restoration of the border that should be held

- Eliminate duplicate text at the existing tool result and ACP projection boundary, and reuse the existing shared reducer; do not add new event protocols or page-specific life cycles.
- Text tools return by scope/pagination and specify the remaining content; retain the original document. The official ACP callback must maintain the semantics of the request range and cannot impose the ClawBot nextOffset contract on the unknown agent.
- The large response to the standard ACP callback needs to be reproduced on the real SDK serialization chain and repair the memory allocation; when the request cannot be completed, the failure should be clearly defined through the existing RPC error path, rather than being marked successfully after truncation. The specific resource strategy has not yet been implemented in this round and cannot be counted as adopted.
- Model media capabilities and UI display processing separately, the client can load the local file preview; the model actually provides image data according to its capabilities when it actually needs images.

This round is the source code/normative audit, without additional APK modification or equipment acceptance; in the previous round APK, 55 tests and equipment evidence are shown in [Document reading report](file-read-memory-2026-09-07.md).
