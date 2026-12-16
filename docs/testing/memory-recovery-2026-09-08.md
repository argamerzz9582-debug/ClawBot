# ClawBot Memory Reading and Recovery Validation

Status: Code, directional test and the actual UI process through the process; up to real machine verification.

## Current Loading Semantics

- Conversation history and submitted abstracts are short-term contexts for model requests, and are loaded through an established historical repository when starting the next ClawBot request.
- Workspace's MEMORY.md long-term memory and daily log do not inject entire cache system prompt; two types of content are retrieved by existing memory_search, and memory_load loads the long-term text as slug. The model gets these facts from the results of the tool.
- The original prompt "only when the user explicitly requested persistence when the memory ability" mistakenly read also included, and conflicted with the on-demand search rules. A change to write/modify requires a clear and persistent intent; answer historical work, decisions, preferences, search before to do, and load the text if necessary. It is not possible to make up memories when it is not hit or unavailable.
- Continue to use existing WorkspaceMemoryService, LongTermMemoryIndex, and share ACP and agent loop; no new memory, migration files, or auto-saved tasks are added.

## Maturity to achieve reference

through GitHub CLI Check OpenClaw v2026.2.26(MIT,commit bc507080577c620243617e8fadd294bec3efa252 Memory Recall section: Retrieve before answering questions about historical work and then read the content as needed. Reference address: https://github.com/openclaw/openclaw/blob/bc507080577c620243617e8fadd294bec3efa252/src/agents/system-prompt.ts#L49

Only the reading-and-write authorization distinction and recall timing are borrowed, and the runtime, session, or file layout of OpenClaw is not introduced. Long-term/short-term body text still follows existing read-on-demand boundaries and avoids re-introduction of an unlimited system prompt.

## Executable verification

`scripts/test-context-boundaries.sh` already includes AgentSystemPromptTest and *Memory*Test, which overrides memory indexes, short-term history indexes, deletions, embedding compatibility, and original context testing.

`scripts/fixtures/agent-user-journeys/clawbot-memory-restart.en.json`: Ready to send the entry → Synthetic long/short-term memory written → Search and read body → Restart → Search and load again. Existing file-read-provider.mjs adds the memory branch, checks the tool definition and recall rules in the actual request, and then makes content assertions about the actual return values of memory_search, memory_load. Providers issue DONE when they receive only two types of memories, long-term, complete text.

Use only the independent OOB_MEMORY mark for each test; no record of the original memory. The test proves that the data path of native tools, storage, indexing, history, and model requests does not demonstrate the quality of the real external model's self-selection tool.

The first UI runs recall/ exits during the sending entry phase, with no model request or new message. Retention of evidence of failure; the test joins the existing expect action waiting for the Send entry to be ready, and then executes independently in recall-ready/ without automatically resempending the user message.

Subsequent recall-ready/ Depletes the Android 192 MiB Java heap when restoring the original long session, the app exits, and the model receives no memory request. Retain restore-oom.log. This cannot be seen as a memory retrieval. The display layer originally copied the raw/preview/terminal text in a complete one; now use the existing limited preview method and add a complete JSON record file in the management area of the larger tool history. The contents of the original database remain, and the historical preview cannot be rewritten for the text; the results of the actual new tool can still be updated normally. Add a preview rewriting and live update to distinguish the test.

## Final verification (2026-09-08)

Installed version 0.6.1 (11) developStandardDebug, equipment emulator-5560(OobCleanInstall20260907,Android 13 ARM64192 MiB Java heaps). Continue to use the cumulative history of Conversation 7, without clearing history or reloading the data.

- Native orientation test 173, Flutter 336 through; database instrumentation 8 passes (executed before the final display layer changes, database code is not changed later).
- recall-bound: 7 steps through. The actual call is memory_upsert_longterm, memory_write_daily, memory_search, memory_load; search and load again after restarting, and Provider checks for long-term preferences, daily tasks, and long-term text content.
- checkpoint-bounded: 11 steps through. Read 20 Pages → Manual Compression → Check the Database → Restart → Check the Summary Hash, Cutoff, and Revision Invariant → Read 20 pages. Both tool histories save assertions through toolCallId/sessionId. In the end, the two sets of processes did not reproduce the withdrawal from the previous recovery history.
- Installation Packages and Equipment base.apk SHA-256 Consistently:22ac0030d9e308be998cad4496c2b6f2f55b54b99e12a19b4f7f3b0d334df4c1.

The evidence is found in [verification.json](artifacts/memory-2026-09-08/verification.json), [Memory UI Results](artifacts/memory-2026-09-08/recall-bounded/result.json), [Checkpoint UI Results](artifacts/memory-2026-09-08/checkpoint-bounded/result.json) and the same directory provider.jsonl. Failed recall/, call-ready/ and OOM log retention, can not be counted as pass. Although the old process of the previous checkpoint was completed, the additional audit found that the identity of the lost tool was displayed; the final process has been added to the identity assertion and passed.

The controlled Provider validates the tool, storage, recovery, and request pathways, and does not validate the true model's autonomous recall behavior and summary quality. There is no physical mobile phone connection, and the real machine performs the same read, restart and repeated operation after acceptance.
