# Local Agent/ACP test set

The unified entrance is:

```bash
scripts/test-agent-runtime.sh
```

It will automatically run:

- Node protocol and Provider request constructor test;
- Android/JVM's ACP status, Provider fallback, Harness preparation test;
- Flutter Agent page and runtime service testing.

If you need to call the Provider for a real network, only inject test Token in the current shell, and then append `--live`:

```bash
export CLAWBOT_TEST_API_KEY='test-token'
export CLAWBOT_TEST_BASE_URL='https://your-provider.example/v1'
export CLAWBOT_TEST_MODEL='glm-5.1'
scripts/test-agent-runtime.sh --live
```

Tokens are not written to a repository or printed. Real smoke executes once `/models` and once short non-streaming `/chat/completions`, with a maximum output of 1024 tokens; the text is empty or only thinking is not passed.

Without Token, only local tests are run by default. Using `--offline` explicitly can force a skipping of a real Provider request:

```bash
scripts/test-agent-runtime.sh --offline
```

The key behavior covered by the current test set is: detecting that the installed Harness does not trigger the npm/node-gyp download; the test will mark the running Harness as `online`. Provider `/models` The bounded model remains when it is temporarily unavailable. Agent page detection and explicit Harness initialization are not mixed.

Don't write Token to `.env`, script, or commit record. It is recommended to inject `CLAWBOT_TEST_API_KEY` with a shell profile, password manager, or CI secret.

## Long term verification rules

### Agent Identity and Draft Attribution

Maintenance use cases must clearly distinguish between the local `codex-acp` and the remote `codex-remote`. Host requests such as `status`, configuration/model reading specify `agentId`; send the official ACP `session/new` / `session/prompt` along the current Conversation/Session owner, instead of calling the global `connect` or `agent/select`. Simply opening the settings, viewing the directory, and switching without sending a draft cannot create a chat history.

The unified test entry includes `AgentConversationModePolicyTest`, `LocalAcpRuntimeOwnershipTest`, `AgentSessionBindingOwnershipTest`, `WebConversationCreationTest`, and draft lifecycle tests, covering the creation of default denial, persistent owner conflict, explicit remote identity, and pre-account switching. Provider and long-term memory storage are not part of this migration.

`clawbot-harness-switch-draft.en.json` The name of the agent through the current screen and `FlutterSharedPreferences` In the existing `last_visible_conversation_target` Check the owner who did not send the draft and request `isNewConversation=true` And there is no conversation. ID.After sending and restarting, check the actual Conversation → Session → Agent and the unique Turn through `assert-agent-prompt-owner.py`. The old `selected_profile_id` should only be migrated and deleted and cannot be used as evidence for validation.

### Session output is a must (2026-09-07)

True API Full link entry (using the existing LLMTHU environment variable or `CLAWBOT_TEST_*` coverage):

```bash
export CLAWBOT_TEST_MODEL='GLM-5.1'
export CLAWBOT_TEST_SECOND_MODEL='GLM-5.2'
scripts/test-agent-runtime.sh --live-harnesses /path/to/disposable-harness-installation
```

`verify-live-harness-conversations.mjs` Test each by default. Codex,Claude Code,Kimi, OpenCode.It reuses the natively generated configuration and transparent local transponder, and the model answers the true API from the configuration. Each Harness uses a separate temporary directory and session to clean up this temporary credentials and test file after the end; no changes to the phone configuration or user workspace.

Each Harness test includes a body that is non-empty and meets the test requirements. Remembering random passwords with the conversation; The actual tool writes files and generates readable stdout; switch the second Provider model and check the actual request; The official statement of thinking options and request values; the same session resumes after the process is restarted according to official capacity; the next round of dialogue after the official cancellation and cancellation. Officially do not declare that the thinking setting or session/load when the explicit record does not support, not to forge options or build a recovery mechanism. This record does not mean that the corresponding capacity has been measured.

API Errors, lack of body, error model, unenforced tools, and unreadable output all cause non-zero exits. The pre-failure leads to the item-by-item mark of the unexercied project `notRun`, which will not be recorded as pass; each Harness is independent of each other, and one failure will continue to test other Harnesses. The result JSON only retains the assertion result, model, parameters, state, and time-consuming, without outputting the key or the full dialogue. Vendor incompatibilities are retained as a failure result, and do not automatically change the endpoint, replay the user request, or treat the local analog response as the real output.

This validates the official CLI to the true API link; mobile phone UI, Android tool environment and equipment restart still require the following equipment acceptance. The host process cannot be restarted to test to imperpose the phone to restart.

### Reproducible real equipment operation

`scripts/verify-agent-user-journey.mjs` performs the actual interface operation from the versioned JSON scene, multiplexing existing clicks and input scripts. It does not call ACP directly, does not modify the database, and does not forge a reply. The phone uses the real API that has been configured. The evidence does not enter the scene file. The current scene directory is `scripts/fixtures/agent-user-journeys/`, and the front page and the required model are written in each scene.

```bash
OOB_ALLOW_PHYSICAL_DEVICE=1 node scripts/verify-agent-user-journey.mjs \
  DEVICE_SERIAL scripts/fixtures/agent-user-journeys/clawbot-model-switch.en.json \
  /tmp/oob-device-model-evidence
```

The real machine needs to be explicitly enabled `OOB_ALLOW_PHYSICAL_DEVICE=1`; the simulator can be clear serial. Verify that no round is entered or generated by the user before execution. The build installation and interface operation of the same device must be exclusive to one task, and the other task must be returned to the device first, preventing the installation interrupt request from causing the wrong conclusion.

Scenes include real search, click on the model, input sending, text verification, and continue sending after restart. Each execution to the test password plus a unique suffix, the old history can not be miscalculation of this success; the user bubble and input draft cannot count as the assistant's text. Save screenshots, time-consuming and results in each step, fail to stop, and do not automatically re-sere. UIAutomator When you can't read the window for a while, only repeat the read during the current step period, without the old coordinates. The screenshot has only the directory specified by the caller, which may contain an existing history and does not automatically join Git.

These scenarios are currently in the acceptance of the real machine one by one, **Complete demo not yet covered or through all Harness**. `kimi-current-conversation.en.json` The first-wheel real machine records connection failure and cancellation; `clawbot-model-switch.en.json` has gone to the actual sending, but the recovery stage encountered a failure of the device read, can not count the entire scene through. Environment installation, new features/MCPAll Harness switching and recovery end-to-end scenarios still need to be filled, not with CLI Testing or local unit test substitution.

After modifying Harness, ACP, model configuration or chat display, only the following output regression and related equipment acceptance can be marked with the corresponding function acceptance. HTTP 200, successful initialization, tool card display successful or received separately `end_turn` can not replace the actual output.

The unified entry for the reuse of this file, the incoming isolation of the official CLI test installation directory:

```bash
scripts/test-agent-runtime.sh --offline --harnesses /path/to/disposable-harness-installation
```

of this list. `node_modules` should be installed and `app/src/main/assets/acp/agents.json` Consistently Codex,Codex ACP,Claude Code ACP and its dependence. The test does not automatically download dependencies and does not use real credentials. The Codex use case applies the version verification patch that comes with the application to the isolated directory, and must not point to the daily use of CLI installation. The configuration fixture is generated from this `AgentAdapterCatalogTest`.

| Must have behaved. | Enduring Tests and Assertions |
| --- | --- |
| Claude Code Output session text | `verify-installed-harness-adapters.mjs`'s `conversation` Scene: the first round accurately obtained `OK`, and the second round of the same ACP session was accurate to `FOLLOWUP_OK`; both rounds must be `end_turn` |
| Claude Code Continue to the previous round. | The second round of authentic Anthropic requests must include the history of the first round of assistant; the text of other sessions leads to failure. |
| The result of the Claude Code tool can be read | `verify-claude-terminal-output.mjs` Call the official converter using the generated ability configuration, and the successful/failed terminal output is reserved as the standard ACP text; private output expansions that are not consumed must not be declared |
| Codex does not lose the text, does not repeat | `verify-codex-completed-messages.mjs`: The complete end-state body, part of the increment, and the normal increment must be accurate once `OK`; mistakes should not be mixed into normal answers. |
| Chat page rendering, history retention | `chat_message_list_test.dart`'s Claude Code Use case: Share reducer Receive two rounds of ACP main text, after completion, repeated notification and serialization after remounting, both answers are displayed once |

All three Claude Code Provider configurations test the same official Messages wire. Codex Both Provider wire configurations test the official Responses wire. This is an automated test of **Real official CLI + deterministic local HTTP fixture**, which is not equal to real model inference or end-to-end acceptance of mobile phones.

When `--harnesses` is not passed, the script explicitly outputs `Harness output acceptance INCOMPLETE`, and it is not claimed that the Harness acceptance has passed. Without dependence, configuration fixtures, body, historical, or necessary end-states, the test should fail and not be eliminated by skipping/relaxing assertions. The result of using `--skip-*` covers only the actual execution and cannot replace the complete access control.

The release acceptance involving the behavior of the device needs to be recorded: APK hash/device, real text, same session follow-up, tool stdout/error, departure return and post-restart history. Each indication passed/failed/unimplemented; the necessary item is not implemented, the acceptance is not completed. CLI Regression and historical serialization test cannot be impersonated as a mobile phone to restart the test.

Subsequent fixes must first prove invariant and then modify the implementation; A single phenomenon must not trigger a global refactoring. Validation is performed in the hierarchy of "Provider/Profession -> Harness Adapter -> ACP runtime -> UI/ emulator -> Real Online Endpoint", each layer to record pass, failure, unoverwritten, and failure attribution.

### Unchangeable invariants

- A user sends a corresponding logic ACP `turnId`; network retry cannot create a second user-visible turn.
- `conversationId`, `sessionId`, `turnId`, `messageId`, `toolCallId` are the attribution keys; old events cannot be borrowed from the current round.
- Conversation history is a source of fact visible to users. ACP echo, play, reconnect can only be combined.
- The agent life cycle only follows the official ACP session/turn/update/cancel/close semantics; the private stream protocol, the second reducer, or the second state machine may not be restored.
- Provider capabilities must be demonstrated by the configuration/directory or official agreement; the adapter must not guess, change the way in silence, or swallow the final state error.

### Part of the official alignment

- ACP's `session/prompt -> session/update -> PromptResponse` Life cycle and `session/cancel`.
- The Codex Responses configuration, `env_http_headers`, and the independent authentication file entry.
- Claude Code Anthropic Messages endpoint; the DeepSeek official Anthropic path is only used in the corresponding Provider endpoint.
- The official provider of OpenCode configures the structure and reference to the environment variable.
- Provider Custom Header is edited by a shared Provider and mapped to each official Harness surface, without copying it into a second source of facts.

### Parts that can be adjusted.

- Provider's online timeout budget, number of retries, and test case size must be maintained as "no replay after output, no change of way."
- The Harness configuration generator field mapping can only be modified based on the corresponding version of the official configuration contract and the real failure.
- online coverage of the test script; online testing must not become an unstable dependency of the default CI, nor must the certificate be output.
- The state of UI is presented with the log details, and only the state that has been demonstrated by the runtime can be projected.

Each submitted test report must be individually marked: verified invariants, unverified invariants, upstream environment or local code, modifiable terms, non-modified terms, and which behaviors have been aligned and may not be reintroduced to the bypass in the future.
