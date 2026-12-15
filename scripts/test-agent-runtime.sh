#!/usr/bin/env bash
# Run the maintained local Agent/ACP regression set.
#
# By default this is safe for offline development: it runs local JVM, Flutter,
# and Node tests. Pass --live (or set CLAWBOT_LIVE_PROVIDER_TEST=1) to add one
# short real Provider model-list + chat-completion request. The token is read
# only from the environment and is never printed.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

RUN_GRADLE=1
RUN_FLUTTER=1
RUN_WEBCHAT=1
RUN_LIVE="${CLAWBOT_LIVE_PROVIDER_TEST:-0}"
HARNESS_CLI_DIR=""
RUN_LIVE_HARNESSES=0

usage() {
  cat <<'EOF'
Usage: scripts/test-agent-runtime.sh [options]

Options:
  --live          Run the real Provider smoke test using an environment token.
  --offline       Do not call any network Provider, even if a token is set.
  --skip-gradle   Skip Android/JVM tests.
  --skip-flutter  Skip Flutter tests.
  --skip-webchat  Skip WebChat conversation reconciliation tests.
  --harnesses DIR Run required Codex/Claude Code output regressions with a
                  disposable installed CLI directory (no real Provider calls).
  --live-harnesses DIR  Also run the four external Harnesses against the real
                       configured API, including tools, switching and restart.
  --help          Show this help.

Live Provider environment:
  CLAWBOT_TEST_API_KEY   Preferred token; fallback: LLMTHU_API_KEY or OPENAI_API_KEY.
  CLAWBOT_TEST_BASE_URL  Preferred base URL; fallback: LLMTHU_API_BASE or LLMTHU_API_BASE_URL.
  CLAWBOT_TEST_MODEL     Preferred model; fallback: LLMTHU_MODEL or GLM-5.1.
  CLAWBOT_TEST_SECOND_MODEL Required distinct model for --live-harnesses.
  CLAWBOT_TEST_TIMEOUT_MS Request timeout; default: 120000.
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --live) RUN_LIVE=1 ;;
    --offline) RUN_LIVE=0; RUN_LIVE_HARNESSES=0 ;;
    --skip-gradle) RUN_GRADLE=0 ;;
    --skip-flutter) RUN_FLUTTER=0 ;;
    --skip-webchat) RUN_WEBCHAT=0 ;;
    --harnesses) [[ $# -ge 2 && -d "$2/node_modules" ]] || { echo '--harnesses requires an installed CLI directory' >&2; exit 2; }; HARNESS_CLI_DIR="$2"; shift ;;
    --live-harnesses) [[ $# -ge 2 && -d "$2/node_modules" ]] || { echo '--live-harnesses requires an installed CLI directory' >&2; exit 2; }; HARNESS_CLI_DIR="$2"; RUN_LIVE=1; RUN_LIVE_HARNESSES=1; shift ;;
    --help|-h) usage; exit 0 ;;
    *) echo "Unknown option: $1" >&2; usage >&2; exit 2 ;;
  esac
  shift
done

if [[ "$RUN_LIVE_HARNESSES" == "1" && -z "${CLAWBOT_TEST_SECOND_MODEL:-}" ]]; then
  echo '--live-harnesses requires CLAWBOT_TEST_SECOND_MODEL; missing cases cannot count as passed.' >&2
  exit 2
fi

run_step() {
  local label="$1"
  shift
  printf '\n== %s ==\n' "$label"
  "$@"
}

run_step "Node protocol/provider tests" \
  node --test \
    scripts/source-packaging.test.mjs \
    scripts/agent-ui-xml.test.mjs \
    scripts/verify-agent-user-journey.test.mjs \
    scripts/send-agent-test-message.test.mjs \
    scripts/verify-clawbot-context-suite.test.mjs \
    scripts/fixtures/clawbot-session-scenarios.test.mjs \
    scripts/fixtures/clawbot-failure-scenarios.test.mjs \
    scripts/fixtures/clawbot-schedule-scenarios.test.mjs \
    scripts/agent-provider-observer.test.mjs \
    scripts/install-dev-shell.test.mjs \
    scripts/skill-install-shell.test.mjs \
    scripts/agent_provider_smoke.test.mjs \
    scripts/agent_memory_unbounded.test.mjs \
    scripts/agent_runtime_capability_contract.test.mjs \
    scripts/sync_models_dev_catalog.test.mjs

run_step "Turn-scoped journal verifier tests" \
  python3 -m unittest discover -s scripts -p test_agent_turn_outcome.py
  python3 scripts/test-agent-init-assertions.py
python3 scripts/test-agent-context-checkpoint.py
python3 scripts/test-terminal-child-state.py
python3 scripts/test-terminal-host-stop.py

if [[ "$RUN_GRADLE" == "1" ]]; then
  run_step "Shizuku binding lifecycle tests" \
    ./gradlew --no-daemon --no-parallel :baselib:testDebugUnitTest \
      --tests 'com.clawbot.ai.baselib.shizuku.ShizukuServiceBindingTest'
  run_step "Android Agent/ACP JVM tests" \
    ./gradlew --no-daemon --no-parallel \
      -Dkotlin.incremental=false \
      -Dkotlin.compiler.execution.strategy=in-process \
      :app:testDevelopStandardDebugUnitTest \
      --tests 'com.clawbot.ai.agent.WorkspaceScheduledTaskContractTest' \
      --tests 'com.clawbot.ai.agent.AgentOrchestratorTest' \
      --tests 'com.clawbot.ai.agent.AgentContextOverflowTest' \
      --tests 'com.clawbot.ai.agent.AgentConversationContextCompactorTest' \
      --tests 'com.clawbot.ai.agent.AgentContextBudgetTest' \
      --tests 'com.clawbot.ai.agent.AgentFileReadSupportTest' \
      --tests 'com.clawbot.ai.agent.AgentToolOutputMetadataTest' \
      --tests 'com.clawbot.ai.terminal.PersistentSessionCommandTest' \
      --tests 'com.clawbot.ai.terminal.EmbeddedTerminalRuntimeTest' \
      --tests 'com.clawbot.ai.agent.tool.handlers.FileContentSearchTest' \
      --tests 'com.clawbot.ai.agent.tool.handlers.FileSearchTraversalTest' \
      --tests 'com.clawbot.ai.agent.tool.handlers.FileListTraversalTest' \
      --tests 'com.clawbot.ai.agent.runtime.ClawBotPromptWorkerTest' \
      --tests 'com.clawbot.ai.agent.runtime.McpRequestTimeoutTest' \
      --tests 'com.clawbot.ai.agent.runtime.McpProcessCleanupTest' \
      --tests 'com.clawbot.ai.agent.AgentEventAdapterTest' \
      --tests 'com.clawbot.ai.agent.AgentConversationModePolicyTest' \
      --tests 'com.clawbot.ai.agent.ConversationUiActionsTest' \
      --tests 'com.clawbot.ai.agent.AgentSystemPromptTest' \
      --tests 'com.clawbot.ai.agent.AgentLlmStreamAccumulatorTest' \
      --tests 'com.clawbot.ai.agent.HttpAgentLlmClientTest' \
      --tests 'com.clawbot.ai.agent.HttpControllerCustomHeadersTest' \
      --tests 'com.clawbot.ai.agent.AgentRuntimeErrorSupportTest' \
      --tests 'com.clawbot.ai.agent.AgentConversationHistorySupportTest' \
      --tests 'com.clawbot.ai.agent.AgentConversationHistoryRepositoryTest' \
      --tests 'com.clawbot.ai.agent.AgentToolDefinitionsVlmTest' \
      --tests 'com.clawbot.ai.agent.BrowserHostStoreTest' \
      --tests 'com.clawbot.ai.agent.BrowserObservationScriptsTest' \
      --tests 'com.clawbot.ai.agent.BrowserToolResultPayloadsTest' \
      --tests 'com.clawbot.ai.agent.LongTermMemoryIndexTest' \
      --tests 'com.clawbot.ai.agent.WorkspaceMemoryEmbeddingIndexTest' \
      --tests 'com.clawbot.ai.agent.WorkspaceMemoryShortHistoryIndexTest' \
      --tests 'com.clawbot.ai.webchat.WorkspaceFileServiceTest' \
      --tests 'com.clawbot.ai.webchat.BrowserMirrorServiceTest' \
      --tests 'com.clawbot.ai.webchat.RealtimeHubTest' \
      --tests 'com.clawbot.ai.webchat.WebConversationCreationTest' \
    --tests 'com.clawbot.ai.agent.SubagentProgressTextTest' \
    --tests 'com.clawbot.ai.agent.SubagentConcurrencyTest' \
    --tests 'com.clawbot.ai.agent.SubagentProfileRegistryTest' \
    --tests 'com.clawbot.ai.agent.SubagentCapabilityInheritanceTest' \
    --tests 'com.clawbot.ai.agent.AgentToolDefinitionsSubagentTest' \
      --tests 'com.clawbot.ai.agent.AgentToolDefinitionsUnboundedParametersTest' \
      --tests 'com.clawbot.ai.agent.SkillRuntimeBehaviorTest' \
      --tests 'com.clawbot.ai.agent.CalendarListLimitTest' \
    --tests 'com.clawbot.ai.agent.BrowserUseRequestTest' \
      --tests 'com.clawbot.ai.agent.AgentRuntimeContextQueryTest' \
      --tests 'com.clawbot.ai.agent.runtime.LocalAcpRuntimeTest' \
      --tests 'com.clawbot.ai.agent.runtime.LocalAcpRuntimeOwnershipTest' \
      --tests 'com.clawbot.ai.agent.runtime.LocalAcpDraftSessionTest' \
      --tests 'com.clawbot.ai.agent.runtime.NaCloudDraftSessionTest' \
      --tests 'com.clawbot.ai.agent.runtime.LocalAcpSessionListStateTest' \
      --tests 'com.clawbot.ai.agent.runtime.LocalAcpCancellationFailureTest' \
      --tests 'com.clawbot.ai.agent.runtime.LocalAcpSessionCloseTest' \
      --tests 'com.clawbot.ai.agent.runtime.ClawBotSessionCloseCleanupTest' \
      --tests 'com.clawbot.ai.agent.runtime.ClawBotSessionDeleteCleanupTest' \
      --tests 'com.clawbot.ai.agent.runtime.ClawBotSessionAdmissionTest' \
      --tests 'com.clawbot.ai.agent.runtime.LocalAcpSessionDeleteTest' \
      --tests 'com.clawbot.ai.agent.runtime.AgentSessionBindingMetadataTest' \
      --tests 'com.clawbot.ai.agent.runtime.AgentSessionBindingOwnershipTest' \
      --tests 'com.clawbot.ai.agent.runtime.AgentSessionMissingConversationTest' \
      --tests 'com.clawbot.ai.agent.runtime.LocalAcpRuntimeConfigTest' \
      --tests 'com.clawbot.ai.agent.runtime.LocalAcpRuntimeInitializationTest' \
      --tests 'com.clawbot.ai.agent.runtime.AcpAgentProfileStoreTest' \
      --tests 'com.clawbot.ai.agent.runtime.ClawBotSessionConfigTest' \
      --tests 'com.clawbot.ai.agent.runtime.ClawBotAcpConnectionTest' \
      --tests 'com.clawbot.ai.agent.runtime.RemoteCodexBridgeConnectionTest' \
      --tests 'com.clawbot.ai.agent.runtime.AgentRuntimeProtocolPayloadTest' \
      --tests 'com.clawbot.ai.agent.runtime.ClawBotAcpPresentationBridgeTest' \
      --tests 'com.clawbot.ai.agent.runtime.AgentRuntimeManagerConfigTest' \
      --tests 'com.clawbot.ai.agent.runtime.AgentConfigAdaptersTest' \
      --tests 'com.clawbot.ai.agent.runtime.AgentAdapterCatalogTest' \
      --tests 'com.clawbot.ai.agent.ManagedAcpAdapterPreparationTest' \
      --tests 'com.clawbot.ai.agent.AcpPromptInputCompatibilityAdapterTest' \
      --tests 'com.clawbot.ai.plugin.official.agentweb.AgentWebRuntimeTest' \
      --tests 'com.clawbot.ai.plugin.official.agentweb.AgentWebPluginTest' \
      --tests 'com.clawbot.ai.plugin.sandbox.ClawBotChatCompletionRequestFactoryTest' \
      --tests 'com.clawbot.ai.agent.PlatformEmbeddingGatewayTest' \
      --tests 'com.clawbot.ai.agent.AgentImageAttachmentSupportTest' \
      --tests 'com.clawbot.ai.agent.AgentWorkspaceAttachmentSupportTest' \
      --tests 'com.clawbot.ai.mcp.RemoteMcpClientInteropTest' \
      --tests 'com.clawbot.ai.mcp.RemoteMcpSseCancellationTest' \
      --tests 'com.clawbot.ai.mcp.McpFileInboxTest' \
      --tests 'com.ai.assistance.operit.terminal.setup.EnvironmentInstallExecutionTest' \
      --tests 'com.ai.assistance.operit.terminal.setup.EnvironmentSetupLogicTest'
fi

if [[ "$RUN_FLUTTER" == "1" ]]; then
  FLUTTER_BIN="${FLUTTER_BIN:-}"
  if [[ -z "$FLUTTER_BIN" ]]; then
    FLUTTER_BIN="$(command -v flutter || true)"
  fi
  if [[ -z "$FLUTTER_BIN" && -x /Users/wuzewen/flutter/bin/flutter ]]; then
    FLUTTER_BIN=/Users/wuzewen/flutter/bin/flutter
  fi
  if [[ -z "$FLUTTER_BIN" ]]; then
    echo "Flutter was not found. Set FLUTTER_BIN or use --skip-flutter." >&2
    exit 1
  fi
  run_step "Flutter Agent UI/service tests" bash -c \
    "cd '$ROOT_DIR/ui' && '$FLUTTER_BIN' test \\
      test/agent_tool_summary_card_test.dart \\
      test/office_preview_service_test.dart \\
      test/widgets/streaming_text_test.dart \\
      test/widgets/glass_popup_back_test.dart \\
      test/widgets/message_bubble_timing_test.dart \\
      test/widgets/clawbot_markdown_body_math_test.dart \\
      test/agent_tool_transcript_test.dart \\
      test/features/home/pages/chat/state/chat_page_mode_state_test.dart \\
      test/features/home/pages/chat/harness_switch_send_barrier_test.dart \\
      test/features/home/pages/chat/chat_architecture_test.dart \\
      test/features/home/pages/chat/acp_config_button_test.dart \\
      test/features/home/pages/chat/widgets/chat_message_list_test.dart \\
      test/features/home/pages/chat/composer_keyboard_metrics_tracker_test.dart \\
      test/features/home/pages/chat/composer_lift_chain_test.dart \\
      test/features/home/pages/chat/composer_lift_intent_tracker_test.dart \\
      test/services/model_provider_config_service_test.dart \\
      test/services/model_provider_live_discovery_test.dart \\
      test/features/home/pages/model_provider_setting/model_provider_setting_page_test.dart \\
      test/features/home/pages/agent/agent_mode_setting_page_test.dart \\
      test/features/home/pages/agent/agent_config_page_test.dart \\
      test/features/home/pages/agent/agent_sessions_page_test.dart \\
      test/features/home/pages/agent/agent_sessions_refresh_test.dart \\
      test/features/home/pages/chat/utils/agent_slash_commands_test.dart \\
      test/features/home/pages/command_overlay/chat_bot_sheet_close_test.dart \\
      test/features/home/pages/command_overlay/chat_bot_sheet_acp_test.dart \\
      test/features/home/pages/command_overlay/widgets/chat_input_area_test.dart \\
      test/services/scheduled_task_scheduler_service_test.dart \\
      test/services/agent_runtime_service_test.dart \\
      test/services/workspace_memory_service_test.dart \\
      test/features/memory/services/mem0_memory_service_test.dart \\
      test/services/agent_event_reducer_test.dart \\
      test/services/conversation_service_test.dart \\
      test/services/conversation_history_service_test.dart \\
      test/features/home/pages/settings/experience_misc_setting_page_test.dart \\
      test/features/home/pages/command_overlay/widgets/cards/terminal_output_utils_test.dart \\
      test/features/home/pages/chat/utils/deep_thinking_persistence_test.dart \\
      test/features/home/pages/chat/chat_conversation_runtime_coordinator_test.dart \\
      test/features/home/pages/chat/conversation_manager_lifecycle_test.dart"
fi

if [[ "$RUN_WEBCHAT" == "1" ]]; then
  run_step "WebChat conversation tests" bash -c \
    "cd '$ROOT_DIR/webchat' && pnpm test && pnpm typecheck && pnpm build"
fi

if [[ "$RUN_LIVE" == "1" ]]; then
  if [[ -z "${CLAWBOT_TEST_API_KEY:-${LLMTHU_API_KEY:-${OPENAI_API_KEY:-}}}" ]]; then
    echo "--live requires CLAWBOT_TEST_API_KEY, LLMTHU_API_KEY, or OPENAI_API_KEY." >&2
    exit 1
  fi
  run_step "Live Provider smoke" node scripts/agent_provider_smoke.mjs
else
  printf '\n== Live Provider smoke ==\nSKIPPED (use --live with a test-token environment variable)\n'
fi

if [[ -n "$HARNESS_CLI_DIR" ]]; then
  run_step "Codex actual ACP answer, partial stream, failure" \
    node scripts/verify-codex-completed-messages.mjs "$HARNESS_CLI_DIR" app/build/reports/harness-adapters
  run_step "Claude Code actual ACP conversation and continuation" \
    node scripts/verify-installed-harness-adapters.mjs "$HARNESS_CLI_DIR" app/build/reports/harness-adapters claude-code conversation
  run_step "Claude Code official tool stdout and failure output" \
    node scripts/verify-claude-terminal-output.mjs "$HARNESS_CLI_DIR/node_modules/@agentclientprotocol/claude-agent-acp/dist/tools.js" \
      app/build/reports/harness-adapters/claude-code-anthropic-chat_completions.json
else
  printf '\nHarness output acceptance INCOMPLETE: rerun with --harnesses DIR.\n'
fi
if [[ "$RUN_LIVE_HARNESSES" == "1" ]]; then
  run_step "Real API: official Harness conversation acceptance" \
    node scripts/verify-live-harness-conversations.mjs "$HARNESS_CLI_DIR" app/build/reports/harness-adapters
fi
printf '\nSelected local checks passed. Real-device release acceptance must be recorded separately.\n'
