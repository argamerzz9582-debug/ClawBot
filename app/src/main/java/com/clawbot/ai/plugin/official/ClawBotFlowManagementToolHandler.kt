package com.clawbot.ai.plugin.official

import android.content.Context
import com.clawbot.ai.baselib.llm.AssistantToolCall
import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.HttpAgentLlmClient
import com.clawbot.ai.agent.ToolExecutionResult
import com.clawbot.ai.agent.tool.handlers.SharedHelper
import com.clawbot.ai.agent.tool.handlers.ToolHandler
import com.clawbot.ai.baselib.runlog.CanonicalRunLogRecord
import com.clawbot.ai.baselib.runlog.InternalRunLogStore
import com.clawbot.ai.flow.ClawBotFlow
import com.clawbot.ai.flow.ClawBotFlowPluginRuntime
import com.clawbot.ai.flow.ClawBotFlowPythonRuntime
import com.clawbot.ai.flow.asClawBotFlowModelClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

class ClawBotFlowManagementToolHandler(context: Context) : ToolHandler {
    private val helper = SharedHelper(
        context = context.applicationContext,
        json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        },
    )

    override val toolNames: Set<String> = ClawBotFlowManagementTools.TOOL_NAMES

    override suspend fun execute(
        toolCall: AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle,
    ): ToolExecutionResult {
        val toolName = toolCall.function.name
        if (toolName !in toolNames) {
            return ToolExecutionResult.Error(toolName, "Unsupported ClawBotFlow management tool")
        }
        return try {
            helper.ensureRunActive()
            toolHandle.throwIfStopRequested()
            val normalizedArguments = normalizeClawBotFlowManagementArguments(toolName, args)
            if (toolName in DEVELOPER_OVERRIDE_TOOLS) {
                return developerOverrideResult(toolName, normalizedArguments)
            }
            if (
                toolName == ClawBotFlowManagementTools.SAVE_FUNCTION &&
                normalizedArguments["run_id"]?.toString()?.isNotBlank() == true
            ) {
                val runId = normalizedArguments["run_id"]?.toString().orEmpty().trim()
                val record = InternalRunLogStore.getRun(helper.context, runId)
                if (!isRegisterableRunLog(record)) {
                    return ToolExecutionResult.Error(
                        toolName,
                        "RUN_LOG_NOT_SUCCESSFUL: only a succeeded RunLog can become a Function",
                    )
                }
            }
            val modelClient = if (ClawBotFlowPluginRuntime.isEnabled()) {
                    HttpAgentLlmClient(CoroutineScope(currentCoroutineContext()))
                        .asClawBotFlowModelClient()
                } else {
                    null
                }
            val payload = ClawBotFlow.callTool(
                context = helper.context,
                toolCall = ClawBotFlow.ToolCall(toolName, normalizedArguments),
                modelClient = modelClient,
            ).payload
            val encoded = helper.mapToJsonElement(payload).toString()
            if (payload["success"] == false) {
                ToolExecutionResult.Error(
                    toolName,
                    payload["error_message"]?.toString()
                        ?: payload["error_code"]?.toString()
                        ?: "ClawBotFlow management tool failed",
                )
            } else {
                ToolExecutionResult.ContextResult(
                    toolName = toolName,
                    summaryText = summary(toolName, payload),
                    previewJson = encoded,
                    rawResultJson = encoded,
                    success = true,
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            ToolExecutionResult.Error(
                toolName,
                error.message.orEmpty().ifBlank { error.javaClass.simpleName },
            )
        }
    }

    private fun summary(toolName: String, payload: Map<String, Any?>): String = when (toolName) {
        ClawBotFlowManagementTools.LIST_FUNCTIONS ->
            "Read ${payload["count"] ?: 0} multiplexing instructions"
        ClawBotFlowManagementTools.LIST_RUN_LOGS ->
            "Read ${payload["count"] ?: (payload["runs"] as? List<*>)?.size ?: 0} RunLog"
        ClawBotFlowManagementTools.SAVE_FUNCTION -> "RunLog is registered as a multiplexing command"
        else -> "ClawBotFlow Operation is completed"
    }

    private suspend fun developerOverrideResult(
        toolName: String,
        arguments: Map<String, Any?>,
    ): ToolExecutionResult {
        val payload = when (toolName) {
            ClawBotFlowManagementTools.GET_PYTHON_OVERRIDE -> {
                val path = arguments["path"]?.toString()?.trim().orEmpty()
                if (path.isEmpty()) {
                    val status = ClawBotFlowPythonRuntime.developerOverrideStatus(helper.context)
                    mapOf(
                        "success" to true,
                        "override_enabled" to status.enabled,
                        "android_install_directory" to status.androidRoot,
                        "shell_install_directory" to status.shellRoot,
                        "runtime_version" to status.runtimeVersion,
                        "modified_files" to status.modifiedFiles,
                        "editable_glob" to "clawbot_flow/**/*.py",
                    )
                } else {
                    ClawBotFlowPythonRuntime.readDeveloperOverride(helper.context, path) +
                        ("success" to true)
                }
            }
            ClawBotFlowManagementTools.APPLY_PYTHON_OVERRIDE ->
                ClawBotFlowPythonRuntime.applyDeveloperOverride(
                    helper.context,
                    arguments["path"]?.toString().orEmpty(),
                    arguments["content"]?.toString().orEmpty(),
                )
            ClawBotFlowManagementTools.CLEAR_PYTHON_OVERRIDE -> {
                require(arguments["confirm"] == true) { "confirm_must_be_true" }
                ClawBotFlowPythonRuntime.clearDeveloperOverride(helper.context)
            }
            ClawBotFlowManagementTools.RELOAD_PYTHON_OVERRIDE ->
                ClawBotFlowPythonRuntime.reloadDeveloperOverride(helper.context)
            else -> error("unsupported_developer_override_tool:$toolName")
        }
        val encoded = helper.mapToJsonElement(payload).toString()
        return ToolExecutionResult.ContextResult(
            toolName = toolName,
            summaryText = when (toolName) {
                ClawBotFlowManagementTools.GET_PYTHON_OVERRIDE -> "Readed ClawBotFlow Python development overlay"
                ClawBotFlowManagementTools.APPLY_PYTHON_OVERRIDE -> "Python Modifications Verified and Heat Reloaded"
                ClawBotFlowManagementTools.CLEAR_PYTHON_OVERRIDE -> "Restored fixed version ClawBotFlow runtime"
                else -> "ClawBotFlow Python worker is overloaded"
            },
            previewJson = encoded,
            rawResultJson = encoded,
            success = true,
        )
    }

    companion object {
        private val DEVELOPER_OVERRIDE_TOOLS = setOf(
            ClawBotFlowManagementTools.GET_PYTHON_OVERRIDE,
            ClawBotFlowManagementTools.APPLY_PYTHON_OVERRIDE,
            ClawBotFlowManagementTools.CLEAR_PYTHON_OVERRIDE,
            ClawBotFlowManagementTools.RELOAD_PYTHON_OVERRIDE,
        )
    }
}

internal fun isRegisterableRunLog(record: CanonicalRunLogRecord?): Boolean =
    record?.success == true && record.status == "succeeded" && record.doneReason != "error"

/**
 * A registered RunLog Function must be visible to the recall router unless the caller
 * explicitly asks for a hidden artifact.
 */
internal fun normalizeClawBotFlowManagementArguments(
    toolName: String,
    args: JsonObject,
): Map<String, Any?> = buildMap {
    // Keep the existing helper conversion semantics in the caller for all normal values.
    // This map is intentionally assembled from the JsonObject below so the normalization
    // remains independent of Android Context and is easy to regression-test.
    args.entries.forEach { (key, value) ->
        put(key, jsonElementToManagementValue(value))
    }
}

private fun jsonElementToManagementValue(
    value: JsonElement,
): Any? = when (value) {
    JsonNull -> null
    is JsonObject -> value.entries.associate { (key, item) ->
        key to jsonElementToManagementValue(item)
    }
    is JsonArray -> value.map(::jsonElementToManagementValue)
    is JsonPrimitive -> when {
        value.isString -> value.content
        value.booleanOrNull != null -> value.booleanOrNull
        value.longOrNull != null -> value.longOrNull
        value.doubleOrNull != null -> value.doubleOrNull
        else -> value.content
    }
}
