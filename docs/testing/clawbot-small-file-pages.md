# Small documents are back.

## Gaps and modifications

The underlying `readPage` already supports `maxChars`, but the file entry and model schema are not exposed. A single line of HTML cannot be reduced to less than 64K characters with `lineCount`; after the text is externalized, the model lacks the parameters to retrieve the original text by small piece.

Pass the existing `maxChars` through the schema, file tools, and readers, allowing 2–65536 characters, with the default value remaining 65536. The original Unicode paging, nextOffset and ACP tool life cycle were used, and no compression algorithms were added.

## Executable verification

- `AgentFileReadSupportTest`: After the small block reopens the file, the single line of Unicode is completely rebuilt, the original file is not changed, and the illegal upper limit is rejected; the Chinese-English model schema exposure parameter. A total of 6 have been completed.
- `scripts/fixtures/attachments/small-page-body.html`: The second page contains the check value, and the prompt does not contain the answer.
- Place the desensitized sample on the isolation test device `/workspace/oob-small-page-body.html`, open the ClawBot session using the local API, and run:

```sh
node scripts/verify-agent-user-journey.mjs emulator-45562 scripts/fixtures/agent-user-journeys/clawbot-small-page-body.en.json /tmp/oob-small-page-body-unique
```

Assertions happen to be twice successful file_read, maxChars=2048, offsets 0 and 2048, officially completed, and the check values in the assistant body report file. This use case validates the body read and does not independently demonstrate the semantic integrity of the automatic abstract.

2026-09-09: APK Successfully built and retained data installation, SHA256 `24ec680f3912055b8800d985757421a8dbb770cb8eea99a976efa54ee2761a62`. With the complete 4/4 emulator use case on the existing local API, the model actually reports the second page check. The evidence is available in `artifacts/small-file-pages-20260909/`. This small-block read use case does not individually force trigger a new round of compression. There is no physical phone, **Authentication of the standby machine**.

Restart the repeat entry: `scripts/fixtures/agent-user-journeys/clawbot-small-page-body-restart.en.json`. 2026-09-09 Complete 5/5 passed, the evidence is `artifacts/small-body-compaction-20260909/restart-journey.json`. The same directory retains a record of 91 compression-related test and test prerequisite failures.
