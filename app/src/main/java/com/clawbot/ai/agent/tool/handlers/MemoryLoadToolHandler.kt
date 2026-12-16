package com.clawbot.ai.agent.tool.handlers

import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * `memory_load(slug)` — fetches the full body of a long-term memory entry
 * by its slug from a prior `memory_search` result.
 *
 * Every explicit call returns the stored body. The runtime does not replace a
 * requested memory with a host-generated "already loaded" placeholder.
 */
class MemoryLoadToolHandler(
    private val helper: SharedHelper
) : ToolHandler {

    override val toolNames: Set<String> = setOf("memory_load")

    override suspend fun execute(
        toolCall: com.clawbot.ai.baselib.llm.AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle
    ): ToolExecutionResult {
        val toolName = toolCall.function.name
        return try {
            val slug = args["slug"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            require(slug.isNotEmpty()) { "Slug cannot be empty." }
            val ltmIndex = env.longTermMemoryIndex
                ?: return ToolExecutionResult.Error(
                    toolName,
                    helper.localized("The current session does not enable long-term memory indexes")
                )

            val entry = ltmIndex.get(slug)
                ?: return ToolExecutionResult.Error(
                    toolName,
                    helper.localized("No long-term memory entries found for slug=$slug")
                )

            val payload = linkedMapOf<String, Any?>(
                "slug" to entry.slug,
                "title" to entry.title,
                "body" to entry.body,
                "tokens" to entry.tokens,
                "updatedAt" to entry.updatedAt
            )
            val payloadJson = helper.encodeLocalizedPayload(payload)
            ToolExecutionResult.ContextResult(
                toolName = toolName,
                summaryText = helper.localized("Loaded long-term memory entry: ${entry.title.take(40)}"),
                previewJson = payloadJson,
                rawResultJson = payloadJson,
                success = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ToolExecutionResult.Error(
                toolName,
                helper.localized(e.message ?: "memory_load failed")
            )
        }
    }

}
