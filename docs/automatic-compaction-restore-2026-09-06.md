# ClawBot auto-compression local recovery

The user expressly requests the fallback automatic compression deletion. The source is submitted as 49b7b5205ae962fb56270a0b4d7db9a454f2f81e(2026-09-05), which extends the removal of host restrictions/self-renewal to ClawBot's own context management; the implementation, dependency injection, and call points are removed together. This time, only the submitted parent version was used to restore the necessary fragments, and the 195 file changes were not revoked.

Scope of recovery:

- AgentConversationContextCompactor: Original capacity judgment, reserved margin, compactIfNeeded, run window summary and historical checkpoint write.
- ClawBotAgentExecutor: Injects the same compressor into the ClawBot actuator.
- AgentOrchestrator: Check the context after obtaining usage for each round; update the existing memory after compression and continue with the same prompt. The current user message is reserved with its tool call.
- Cancelition of unusual outward propagation; normal compression failure preserves the original message and is not written to an alternative summary.

Retain status quo: the external Harness session/compression mechanism, the official ACP end state, cancellation, historical projection, existing manual /compact. Re-requested after not restoring overflow, private compression presentation event, or new user turn.

The original threshold policy: Session configuration and known model capacity for small values; the default capacity is 128,000. The reserved capacity of 1/8 is limited to 2048–16384 tokens, with a small capacity of no more than half. At 128,000 capacity, the reported dosage exceeded 112000 triggers. The dosage is counted towards the input and output and handles integer overflows. The current fallback still relies on Provider usage reports; when there is no trusted usage, it is not claimed out of thin air that it has been triggered.

Validation content: threshold/model capacity, input-output usage, actual summary method calls and checkpoint writes, failure not to commit, unpropagation, next time the model request is used for a summary, the tool call is executed only once, and the current user message remains the same. Reuse existing Compactor/ Orchestrator/HistorySupport testing.

Another independent issue: CursorWindow's one-line size limit is not solved by contextual compression. Currently, 16 items per page may still read a large payload, and the database block read has not yet been implemented in this partial fallback. It cannot be claimed that this fallback has been restored Row too big.

Verification results: A total of 101 of the above three groups of native tests passed (/tmp/oob-restore-compaction-verified.log, BUILD SUCCESSFUL); three other ACP compression boundary source code contract tests passed. Android debug APK has been successfully built (/tmp/oob-restore-compaction-final.log in assembleDevelopStandardDebug completed; the same two test fixtures failed to be corrected in subsequent tests). Not installed on the user's phone, no claim that the online long conversation or CursorWindow problem has been completed.

On the same day, the follow-up continued to review the remaining error deletions according to user requirements: large records have been implemented without loss of block reading and tool length termination protection, see removal-audit-49b7b5205-2026-09-06.md. The "CursorWindow Repair without implementation" above describes the stage state when autocompressing the local fallback.
