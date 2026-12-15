# Small Wan Agent Execution Design Reference(2026-11-07)

This time it is existing. Kotlin / Flutter ACP Implemented improvements that do not replicate or introduce an external agent's business lifecycle, runtime, or dependencies.

## The source of the completed hand

- [DeepSeek Harness Agent API](https://github.com/deepseek-ai/deepseek-harness/blob/master/packages/core/agent/README.md), read blob `c84ac3d2374754d8dfd4f85546cb43cd8a43d5c7`. Disting between the next round of follow-up and the next model step steering; manage the input content as a unique message identity and unsect semantics.
- [DeepSeek Harness Agent Loop](https://github.com/deepseek-ai/deepseek-harness/blob/master/packages/core/agent-loop/README.md), read blob `03fc5b2e162d2617f8d7fc684f9743fc87582afe`. Complete tool batches handed over to an actuator; restricted conservant, exclusive operating barriers, and results in the order in which the model is declared; the turn boundary receives the next ordinary input and the step boundary receives the supplementary input.
- [DeepSeek Harness Tools](https://github.com/deepseek-ai/deepseek-harness/blob/master/docs/subsystems/tools.md), read blob `e94206a685a49565293bb695a496adef3877dd08`. A concurrent security is a tool registration metadata, which is exclusive by default for unknown operations, and cannot be determined by the tool name or model requirements alone.
- [Codex tool execution](https://github.com/openai/codex/blob/main/codex-rs/core/src/tools/parallel.rs), read blob `f11e64547bf41325309b38e19f2e91deaecfeecd`. The concurrent license comes from router/tool capability; share the execution gate control concurrent and exclusive calls, cancel the attribution reservation.
- Native Codex source code `81a92e23b435485a5542f1d13d54ead409901ab3`'s `codex-rs/core/src/session/turn_input.rs`, `input_queue.rs` and `inject.rs`: input is determined by the existing Session/Turn owner to start, access or reject; the input identity is tied to the active turn, and the simulated steering cannot be restarted by unrestarting. This machine contains the own modifications of the project and cannot claim the submission as an upstream version as a whole.

## Constraints on this project

Conversation, ACP Session, Turn, Item are still along with the existing owner. Queue content belongs to drafts of users that have not yet been submitted; it is officially started with `session/prompt`. Non-interruption supplements access activity prompt only under the ACP steering extension supported by negotiation and consumes at the model/tool step boundary. The official completion is still determined by PromptResponse, Error or Cancel.

The tool schedules only the ability to concurrently issue independently read-only that has been reviewed; write operations, shared device/browser operations, and unknown plug-in tools remain exclusive. The result can be done sequentially, but the corresponding relationship and declaration order of tool call/result in the model context remains unchanged.

Memory improvements are reserved for contextual selection, task continuation, result references, and the latest user constraints. The storage layout of long-term memory, the open API, and the semantics that the user explicitly requires to be written remain compatible.
