#!/usr/bin/env bash
# Run from any directory. Device UI journeys require an isolated, configured AVD.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest \
  --tests 'com.clawbot.ai.agent.AgentSystemPromptTest' \
  --tests '*Memory*Test' \
  --tests 'com.clawbot.ai.agent.AgentContextBudgetTest' \
  --tests 'com.clawbot.ai.agent.AgentContextOverflowTest' \
  --tests 'com.clawbot.ai.agent.AgentConversationContextCompactorTest' \
  --tests 'com.clawbot.ai.agent.AgentToolOutputMetadataTest' \
  --tests 'com.clawbot.ai.agent.AgentOrchestratorTest' \
  --tests 'com.clawbot.ai.agent.AgentConversationHistory*Test' \
  --tests 'com.clawbot.ai.agent.AgentFileReadSupportTest' \
  --tests 'com.clawbot.ai.agent.AgentImageAttachmentSupportTest' \
  --tests 'com.clawbot.ai.agent.ToolImageAcpPayloadTest' \
  --tests 'com.clawbot.ai.agent.ClawBotToolResultPayloadTest' \
  --tests 'com.clawbot.ai.agent.JsonRequestEncodingTest'
flutter_bin="${OOB_FLUTTER_BIN:-$(sed -n 's/^flutter.sdk=//p' local.properties)/bin/flutter}"
cd ui
"$flutter_bin" test \
  test/features/home/pages/chat/chat_architecture_test.dart \
  test/features/home/pages/chat/chat_conversation_runtime_coordinator_test.dart \
  test/services/agent_event_reducer_test.dart \
  test/services/conversation_history_service_test.dart
