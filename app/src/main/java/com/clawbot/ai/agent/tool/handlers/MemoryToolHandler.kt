package com.clawbot.ai.agent.tool.handlers

import com.clawbot.ai.agent.*
import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate

class MemoryToolHandler(
    private val helper: SharedHelper
) : ToolHandler {
    override val toolNames: Set<String> = setOf(
        "memory_search", "memory_write_daily", "memory_upsert_longterm", "memory_rollup_day"
    )

    override suspend fun execute(
        toolCall: com.clawbot.ai.baselib.llm.AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle
    ): ToolExecutionResult {
        return executeMemoryTool(toolCall.function.name, args, env, callback)
    }

    private suspend fun executeMemoryTool(
        toolName: String,
        args: JsonObject,
        env: AgentExecutionEnvironment,
        callback: AgentCallback
    ): ToolExecutionResult {
        return try {
            when (toolName) {
                "memory_search" -> {
                    helper.reportToolProgress(callback, toolName, "Retrieving workspace memories")
                    val query = args["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    require(query.isNotEmpty()) { "The query cannot be empty." }
                    val requestedLimit = args["limit"]?.jsonPrimitive?.intOrNull
                    require(requestedLimit == null || requestedLimit > 0) {
                        "The limit must be greater than 0."
                    }
                    // The local runtime never imposes its own search-result
                    // ceiling. An explicit request is honored as written.
                    val limit = requestedLimit ?: Int.MAX_VALUE
                    val result = env.workspaceMemoryService.searchMemory(query, limit)
                    val payload = linkedMapOf<String, Any?>(
                        "query" to result.query,
                        "usedEmbedding" to result.usedEmbedding,
                        "fallbackLexical" to result.fallbackLexical,
                        "count" to result.hits.size,
                        "hits" to result.hits.map { hit ->
                            mapOf(
                                "id" to hit.id,
                                "slug" to hit.slug,
                                "text" to hit.text,
                                "source" to hit.source,
                                "date" to hit.date,
                                "score" to hit.score
                            )
                        }
                    )
                    val payloadJson = helper.encodeLocalizedPayload(payload)
                    ToolExecutionResult.ContextResult(
                        toolName = toolName,
                        summaryText = helper.localized(when {
                            result.hits.isEmpty() -> "Unscrupulted related memories."
                            result.fallbackLexical -> "hit ${result.hits.size} single memory (lexical retrieval)."
                            else -> "hit ${result.hits.size} with a memory."
                        }),
                        previewJson = payloadJson, rawResultJson = payloadJson, success = true
                    )
                }
                "memory_write_daily" -> {
                    helper.reportToolProgress(callback, toolName, "It is being written in the memory of the day.")
                    val text = args["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    require(text.isNotEmpty()) { "Text cannot be empty." }
                    env.workspaceMemoryService.appendDailyMemory(text)
                    val payload = mapOf(
                        "inserted" to true,
                        "summary" to "It was written in the memory of the day."
                    )
                    val payloadJson = helper.encodeLocalizedPayload(payload)
                    ToolExecutionResult.ContextResult(
                        toolName = toolName,
                        summaryText = helper.localized("It is written in the short-term memory of the day."),
                        previewJson = payloadJson, rawResultJson = payloadJson, success = true
                    )
                }
                "memory_upsert_longterm" -> {
                    helper.reportToolProgress(callback, toolName, "Long-term memory is being preserved.")
                    val text = args["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    require(text.isNotEmpty()) { "Text cannot be empty." }
                    env.workspaceMemoryService.appendLongTermMemory(text)
                    val payload = mapOf("inserted" to true, "summary" to "It is written in long-term memory.")
                    val payloadJson = helper.encodeLocalizedPayload(payload)
                    ToolExecutionResult.ContextResult(
                        toolName = toolName,
                        summaryText = helper.localized("A long-term memory has been preserved."),
                        previewJson = payloadJson, rawResultJson = payloadJson, success = true
                    )
                }
                "memory_rollup_day" -> {
                    helper.reportToolProgress(callback, toolName, "I'm cleaning up the memories of the day.")
                    val dateRaw = args["date"]?.jsonPrimitive?.contentOrNull?.trim()
                    val date = dateRaw?.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) } ?: LocalDate.now()
                    val payload = env.workspaceMemoryService.rollupDay(date)
                    val payloadJson = helper.encodeLocalizedPayload(payload)
                    ToolExecutionResult.ContextResult(
                        toolName = toolName,
                        summaryText = helper.localized(payload["summary"]?.toString().orEmpty().ifBlank { "Memory is completed." }),
                        previewJson = payloadJson, rawResultJson = payloadJson, success = payload["success"] != false
                    )
                }
                else -> ToolExecutionResult.Error(toolName, "Unknown memory tool")
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { ToolExecutionResult.Error(toolName, helper.localized(e.message ?: "memory tool failed")) }
    }
}
