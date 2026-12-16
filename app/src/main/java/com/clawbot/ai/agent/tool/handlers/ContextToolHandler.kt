package com.clawbot.ai.agent.tool.handlers

import com.clawbot.ai.agent.*
import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import com.clawbot.ai.util.AssistsUtil
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

class ContextToolHandler(
    private val helper: SharedHelper
) : ToolHandler {
    override val toolNames: Set<String> = setOf("context_time_now", "context_apps_query")

    override suspend fun execute(
        toolCall: com.clawbot.ai.baselib.llm.AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle
    ): ToolExecutionResult {
        return when (toolCall.function.name) {
            "context_time_now" -> executeContextTimeNow()
            "context_apps_query" -> executeContextAppsQuery(
                args,
                env.runtimeContextRepository,
                callback,
            )
            else -> ToolExecutionResult.Error(toolCall.function.name, "Unknown context tool")
        }
    }

    private fun executeContextTimeNow(): ToolExecutionResult {
        val toolName = "context_time_now"
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val utcNow = now.withZoneSameInstant(ZoneOffset.UTC)
        val payload = linkedMapOf<String, Any?>(
            "localDateTime" to now.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            "localDate" to now.toLocalDate().toString(),
            "localTime" to now.toLocalTime().format(DateTimeFormatter.ISO_LOCAL_TIME),
            "timezone" to now.zone.id,
            "utcDateTime" to utcNow.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            "dayOfWeek" to now.dayOfWeek.name,
            "epochMillis" to now.toInstant().toEpochMilli()
        )
        val payloadJson = helper.encodeLocalizedPayload(payload)
        return ToolExecutionResult.ContextResult(
            toolName = toolName,
            summaryText = helper.localized("The current precise time of the device has been checked."),
            previewJson = payloadJson,
            rawResultJson = payloadJson,
            success = true
        )
    }

    private suspend fun executeContextAppsQuery(
        args: JsonObject,
        runtimeContextRepository: AgentRuntimeContextRepository,
        callback: AgentCallback
    ): ToolExecutionResult {
        val toolName = "context_apps_query"
        return try {
            if (!AssistsUtil.Setting.isInstalledAppsPermissionGranted(helper.context)) {
                val missing = listOf("Installed Apps Access")
                return helper.permissionRequiredResult(callback, missing)
            }
            helper.reportToolProgress(callback, toolName, "Querying the installed application")
            helper.ensureRunActive()
            val query = args["query"]?.jsonPrimitive?.contentOrNull?.trim()
            val limit = args["limit"]?.jsonPrimitive?.intOrNull
                ?.takeIf { it > 0 }
                ?: Int.MAX_VALUE
            val items = runtimeContextRepository.queryInstalledApps(query = query, limit = limit)
            val payload = linkedMapOf<String, Any?>(
                "query" to query.orEmpty(),
                "limit" to limit,
                "count" to items.size,
                "items" to items.map { item ->
                    mapOf(
                        "appName" to item.appName,
                        "packageName" to item.packageName
                    )
                }
            )
            val payloadJson = helper.encodeLocalizedPayload(payload)
            ToolExecutionResult.ContextResult(
                toolName = toolName,
                summaryText = helper.localized(if (items.isEmpty()) {
                    "A matching installed application was not found."
                } else {
                    "Find ${items.size} installed applications."
                }),
                previewJson = payloadJson,
                rawResultJson = payloadJson,
                success = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (error: Exception) {
            helper.errorResult(toolName, error.message, "Enquiry for failed installed application")
        }
    }
}
