package com.clawbot.ai.flow

import com.clawbot.ai.baselib.llm.ChatCompletionRequest
import com.clawbot.ai.baselib.llm.ChatCompletionTurn
import com.clawbot.ai.agent.AgentLlmClient

internal fun AgentLlmClient.asClawBotFlowModelClient(): ClawBotFlowModelClient =
    object : ClawBotFlowModelClient {
        override suspend fun streamTurn(
            request: ChatCompletionRequest,
            onReasoningUpdate: (suspend (String) -> Unit)?,
        ): ChatCompletionTurn {
            val turn = this@asClawBotFlowModelClient.streamTurn(
                request = request,
                onReasoningUpdate = onReasoningUpdate,
            )
            // ClawBotFlow's canonical action schema already defines coordinates as
            // device-independent 0..1000 values. Keep model output unchanged;
            // provider/model-name based coordinate adapters are intentionally
            // not part of the protocol boundary.
            return turn
        }
    }
