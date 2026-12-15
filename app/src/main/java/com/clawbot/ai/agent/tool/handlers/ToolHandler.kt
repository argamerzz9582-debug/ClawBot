package com.clawbot.ai.agent.tool.handlers

import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import kotlinx.serialization.json.JsonObject

interface ToolHandler {
    val toolNames: Set<String>

    fun canHandle(toolName: String): Boolean = toolName in toolNames

    suspend fun execute(
        toolCall: com.clawbot.ai.baselib.llm.AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: com.clawbot.ai.agent.AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle
    ): ToolExecutionResult

    suspend fun dispose() {}
}
