package com.clawbot.ai.agent.tool.handlers

import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Progressive tool discovery entrypoint. The model sees this small schema in
 * the first round and receives concrete tool schemas only after searching.
 */
class ToolSearchHandler(
    private val catalog: com.clawbot.ai.agent.AgentToolCatalog,
    private val helper: SharedHelper,
) : ToolHandler {
    companion object {
        const val NAME = "tools_search"
    }

    override val toolNames: Set<String> = setOf(NAME)

    override suspend fun execute(
        toolCall: com.clawbot.ai.baselib.llm.AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle,
    ): ToolExecutionResult {
        val query = args["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (query.isBlank()) {
            return ToolExecutionResult.Error(NAME, helper.localized("Lack of tools to search for targets"))
        }
        val limit = args["limit"]?.jsonPrimitive?.intOrNull
            ?.takeIf { it > 0 }
        val matches = catalog.searchTools(query, limit)
        val payload = mapOf(
            "query" to query,
            "count" to matches.size,
            "tools" to matches.map { entry ->
                mapOf(
                    "name" to entry.name,
                    "displayName" to entry.displayName,
                    "description" to entry.description,
                    "toolType" to entry.toolType,
                    "serverName" to entry.serverName,
                )
            },
            "nextStep" to if (matches.isEmpty()) {
                "No matching tool was found. Search again with a broader goal."
            } else {
                "The matching full schemas are injected into the next model request. Call a returned capability only after its schema appears there."
            },
            "schemaInjection" to if (matches.isEmpty()) "none" else "next_model_request",
        )
        val payloadJson = helper.encodeLocalizedPayload(payload)
        return ToolExecutionResult.ContextResult(
            toolName = NAME,
            summaryText = helper.localized(
                if (matches.isEmpty()) "No matching tools were found."
                else "The ${matches.size} capability has been found, and the full schema will be injected into the next round."
            ),
            previewJson = payloadJson,
            rawResultJson = payloadJson,
            success = true,
        )
    }
}
