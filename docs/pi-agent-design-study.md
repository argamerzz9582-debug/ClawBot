# Pi Agent Design Research and ClawBot Optimization Mapping

## Study baseline

- Local source code: `/Users/ocean/code/pi`
- Upstream warehouse: `https://github.com/earendil-works/pi`
- Analysis of commit:`581d75a89cea21e50d6a26df840352f94427f633`
- Commit the time:2026-08-13T00:53:22+02:00
- Focus range: `packages/agent`, `packages/coding-agent/src/core`

This article only migrates designs that illustrate earnings, failure boundaries, and regression thresholds to ClawBot. Pi for desktop programming Agent, ClawBot operates simultaneously Android, terminal, browser, and privilege, and cannot directly copy its default parallel or self-extending policies.

## Conclusions

The core advantage of a Pi is not a certain Prompt, but the split agent into a composable runtime protocol:

1. The model output is only a candidate action, and must go through contextual transformation, parameter check, tool-front hook, and execution strategy.
2. Separate storage of sessions, operating status and external side effects; side effects have clear intent and settlement boundaries before and after.
3. Compression is not simply deleting history, but generating structured checkpoints and retaining recent context, branching information, and file operations.
4. User messages running are divided into steering and follow-up, which are injected after the current toolwheel and the agent is originally finished.
5. Retry, cancellation, truncation, parallelism, and recovery are all explicit states that do not rely on the model to guess on their own.
6. Skill, extension, and search use "stable identity + progressive disclosure" to avoid permanently tucking all resources into the system.

The so-called "self-evolution" should therefore be understood as a continuous improvement in runtime that retrieves facts, Skill, failure lessons, and execution strategies, rather than letting the model modify its own rules or weights without constraints.

## Source Code Paths and Mechanisms

### Agent loop

`packages/agent/src/agent-loop.ts`：

- Execute `transformContext` before each request, and then convert to vendor message.
- When `finishReason=length` and containing tool call, all calls return an error without executing, avoiding the truncated parameter by chance passing the JSON check.
- The tool first completes the parameter preparation with the front hook, then executes, and finally passes the rear hook.
- Pure parallel tools can be done concurrently, but tool result is still written back in the order in which the model is originally called.
- Context, model, thinking, and tools can be refreshed at the end of each round.

`packages/agent/src/agent.ts`：

- A clear distinction between steering and follow-up queues.
- The queue can be configured to deliver one or all of them at a time.
- AbortController covers both the model stream, tool execution, and wait stages.

### Durable harness

`packages/agent/docs/harness.md`、`packages/agent/src/harness/session`、`packages/agent/src/harness/reducer.ts`：

- conversation entry is an immutable tree, and lane is the named cursor on the tree.
- Facts are overwritten named states, and usage is append only to the ledger.
- External requests and tool side effects use effect sandwich: submit the execution intent first, then perform the uncertain side effects, and finally submit the result.
- Reducer will reject the impossible log combination and not silently "repair" the damaged state.
- Operation state is a complete program counter that reads the current state when recovered, rather than logging guesses based on missing records.

The current commit of `packages/agent/src/harness/agent-harness.ts` is still part of the implementation skeleton, `prompt`, `compact`, `fork`, `restore` and other paths still contain `HarnessNotImplemented`. Therefore, durable harness is suitable as an evolutionary direction and cannot be used as a fully verifiable replicable implementation.

### Compaction

`packages/agent/src/harness/compaction/compaction.ts`：

- Prioritize the actual usage of the vendor and estimate the token of the new usage message.
- Reserve summary/output space before context window, rather than waiting until it overflows completely.
- Checkpoints are fixed to include Goal, Constraints, Progress, Decisions, Next Steps, and Critical Context.
- Reservation of the nearest token tail; if it is cut in the middle of an ultra-long single wheel, the prefix of the wheel will be summarized separately.
- File readings and modification records are extracted by tool message deterministic, and then appended to the summary to reduce model omissions.
- context overflow allows only compact-and-retry once to avoid infinite loops.

### Tool runtime

`packages/agent/src/harness/tools`：

- Path parsing, editing diff, write, and shell output capture their respective isolation.
- After the shell output reaches the limit, the model only receives the tail and truncated metadata, and the complete output is written to the temporary file.
- The tool can continue to report progress and refuse to be late for updates after completion.
- A single tool can declare sequential, overwriting the global parallel policy.

### Extensions, skills, search, telemetry

`packages/coding-agent/src/core/agent-session.ts`：

- input, before-agent, tool-call, tool-result, compaction and session The life cycle has a clear hook..
- After the extension overload, each round re-reads the current runner, system prompt, model, and tool collection.
- Transient model errors in the use of cancelable exponential withdrawal; exhaustion of quotas, bills and quotas can fail quickly.

`packages/coding-agent/docs/skills.md`：

- The system prompts only to carry Skill metadata; the body is loaded by task or explicit command.

`packages/agent/src/search`：

- Search hits only guarantee a stable `(sessionId, entryId)` identity.
- Search results are gradually returned with AsyncIterable and support AbortSignal cancellation.
- An index is a derivative state that can be reconstructed, not a source of conversational facts.

`packages/agent/src/harness/telemetry.ts`：

- provider, model, stop reason, token, cache, cost, first block delay, retry, and operation outcome use low-base structured fields.

## Comparison with ClawBot

### ClawBot has an equivalent mechanism.

- `AgentToolConcurrencyPolicy` has adopted the "default serial, pure white list parallel", which is more suitable for Android side effects tool than the default global parallelism of Pi.
- `AgentOrchestrator` has been written back in parallel execution, original call order, and supports manual interruption of the tool.
- `AgentConversationContextCompactor` has retained the current round and a historical summary of the persistence.
- `WorkspaceMemoryService`, Skill loader, long-term memory index, and `memory_load` already have a progressive disclosure basis.
- `streamTurnWithRetry` has been used with the coercination `delay`, and the cancellation run will not continue to wait for retry.
- `SubagentDispatcher` has a limited profile, number of rounds, and output budget.

### ClawBot Context Window Audit

The current link consists of four layers:

1. `models_dev_catalog_service.dart` reads the model window from `limit.context` at models.dev; the vendor interface explicitly returns the priority of `contextLimit`, and models.dev is only completed.
2. `chat_page_model_context.dart` writes the `contextLimit` and user manual thresholds of the selected model to the session and sends it to the native layer with `modelOverride`; the contextual ring shows `latestPromptTokens / promptTokenThreshold`.
3. `AssistsCoreManager` after verification provider profile construction `AgentModelOverride`; this audit found that the direct-to-agent branch had previously missed `contextLimit`, causing the compressor to return the 128k default value, which has now been completed. If the session threshold is greater than the current model window, it will now be clamped by the model window, avoiding switching to the small window model and still running at the old threshold.
4. `AgentOrchestrator` reads each round usage, `AgentConversationContextCompactor` persistent token uses and replaces old history with structured summary; the current user wheel, subsequent assistant/tool tail, is reserved for the original message.

The main risk before the audit is that the compression is triggered by waiting for the prompt token to exceed the full window. The judgment is not included in this round of completion; the next request is rejected by the provider without a recovery path; some compatible services indicate window exhaustion with `length + 0 output` silence. They all cause long tasks to be abruptly interrupted when they are most needed for renewal.

### Direct use of this round

1. **Truncated tool call protection**:`finishReason` indicates that when the length is truncated, it does not parse, does not verify, and does not perform any tool call; write back the "unexecuted" results one by one, and let the model re-initiate with the full parameters.
2. **Structured compression checkpoints**: Compressed abstract fixed goal, Constraints, Progress, Decisions, Next Steps, Critical Context, reducing the probability of missing constraints and current states when long tasks are continuous.
3. **Re-trial classification reinforcement**: supplements with HTTP 500/524/529 and other transient failures; 429 If it is clear that it is an quota, billing, or account limit, it fails quickly and avoids meaningless waiting.
4. **Model window closed loop**: Repair the direct connection Agent `contextLimit` is lost; the session threshold must not exceed the current model capacity, and UI still shows the real capacity and the use of the prompt.
5. **Early compression and complete occupancy**: The actual trigger point is `capacity - reserve`. Reserve 1/8 of the window, at least 2048, up to 16384, and small window reserved up to half; determine the larger value of the vendor `total_tokens` and `prompt + completion` instead of just looking at the old prompt.
6. **Recovery of overflow**: Identifys the context overflow error of the mainstream provider and `length + 0 output` when the input reaches 99% capacity; after the compression is successful, the original wheel is retested once and does not consume the normal number of rounds, and the second overflow is stopped immediately. Quota, current limit, and throttling are not misjudged as context overflows.
7. **The previous round was adopted**.: Dynamic Skill/Memory removal from the cache system prompt; memory weight and limit; failed signature merges, desensification, caps, and verifiable parameters repair closed loop.

### Candidate follow-up optimization

These directions are valuable, but require database migration, UI semantics, or real device failure injection, and cannot be incorporated directly without special validation:

1. **Steering/follow-up Queue**: Allows the user to append "adjust immediately" or "Continue after completion" in the ClawBot run. There is a need to clarify message persistence, cancellation, and multi-term synchronization semantics.
2. **Durable operation state**: Record intent/result for model requests, tool execution, and waiting permissions, and avoid repeating side effects after the process restarts. It should be piloted from the three types of non-power tools such as terminal, browser, and privacy action.
3. **Deterministic compression attachments**: Extracts readable files from tool result, modified files, generates artifact, and unfinished tools, saved independently of model summaries.
4. **Full tool output artifact**: The large output retains head/tail and the path in the model context, and the full content has a workspace temporary file and can be read on demand.
5. **Unified before/after tool hook**: Crop permissions, security policies, results, fail-up, and telemetry converge from the orchestrator branch to a sequential, error-semptomatic hook chain.
6. **Cancelled cross-session search**: Returns the stable entry id first, and then loads the body as needed; reserve the replacement space for subsequent SQLite FTS or remote indexes.
7. **Structured Cost and Recovery Indicators**: Record stop reason, reason for retry, cache token, token before and after compression, number of calls to the truncated tool, and repeated side effect protection results.

## Improvement of the threshold

Subsequent reference Pi changes must be met simultaneously:

1. The default behavior is safer; the scope of concomittion is not extended for Android write operations, terminals, and privilege tools.
2. can be returned in the event of failure; user master tasks must not be blocked by learning, compression, or expansion failure.
3. No replay of hidden side effects; recovery and retry to distinguish between model requests, read-only tools, and non-power tools.
4. There are focused tests that cover the new branch and retain existing orchestrators, memory, compression, and concurrent strategy tests.
5. Observing benefits: At least one of the security events, tokens, delays, success rates, or recovery rates.
6. Do not bring Pi's unimplemented harness skeleton, desktop shell assumptions, or unlimited self-modifications directly into ClawBot.
