package com.clawbot.ai.agent.tool.handlers

import android.content.Context
import com.clawbot.ai.baselib.llm.AssistantToolCall
import com.clawbot.ai.baselib.llm.ModelProviderConfigStore
import com.clawbot.ai.baselib.llm.OfficialVlmOperationConfigStore
import com.clawbot.ai.baselib.llm.SceneModelBindingStore
import com.clawbot.ai.baselib.llm.SceneOperationConfigStore
import com.clawbot.ai.baselib.runlog.InternalRunLogStore
import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.HttpAgentLlmClient
import com.clawbot.ai.agent.ToolExecutionResult
import com.clawbot.ai.flow.ClawBotVlmPlugin
import com.clawbot.ai.flow.ClawBotFlowPluginRuntime
import com.clawbot.ai.flow.asClawBotFlowModelClient
import com.clawbot.ai.runlog.firstNonBlank
import com.clawbot.ai.runlog.mapArg
import com.clawbot.ai.update.AppUpdateManager
import com.clawbot.ai.util.AndroidAutomationPermissionGate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

class VlmToolHandler(context: Context) : ToolHandler {
    private val helper = SharedHelper(
        context = context.applicationContext,
        json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        },
    )

    override val toolNames: Set<String> = setOf(ClawBotVlmPlugin.RUN_LOG_TOOL)

    override suspend fun execute(
        toolCall: AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle,
    ): ToolExecutionResult {
        helper.ensureRunActive()
        val goal = args["goal"]?.jsonPrimitive?.contentOrNull?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: return ToolExecutionResult.Error(
                ClawBotVlmPlugin.RUN_LOG_TOOL,
                helper.localized("Lack of goal"),
            )
        val runId = "gui-${UUID.randomUUID()}"
        toolHandle.bindStopAction {
            ClawBotVlmPlugin.stop(runId)
        }
        helper.reportToolProgress(
            callback = callback,
            toolName = ClawBotVlmPlugin.RUN_LOG_TOOL,
            progress = "VLM is in the process of being configured.",
            extras = mapOf(
                "run_id" to runId,
                "stage" to "vlm_runtime_prepare",
            ),
            toolHandle = toolHandle,
        )
        if (!ClawBotFlowPluginRuntime.isEnabled()) {
            val message = "The mobile phone operation module is not enabled. Open the Plugin Market → ClawBotFlow → Enable the plug-in (if not already installed), confirm that the accessibility service is turned on, and retry after configuring the Agent Provider/model in the model scenario."
            persistFailure(runId, goal, "clawbot_flow_disabled", message)
            return failedRunResult(
                runId = runId,
                goal = goal,
                doneReason = "clawbot_flow_disabled",
                message = message,
            )
        }
        val permission = AndroidAutomationPermissionGate.check(helper.context)
        if (!permission.granted) {
            persistFailure(runId, goal, "permission_required", helper.context.getString(com.clawbot.ai.R.string.permission_accessibility_missing))
            // Keep the typed result all the way through the Agent executor.
            // Calling the callback alone is not enough: the ACP adapter uses
            // PermissionRequired to project a permission_section card instead
            // of letting the model turn this into an assistant-only sentence.
            return helper.permissionRequiredResult(callback, permission.getDisplayNames())
        }
        prepareOfficialModelRoute()?.let { message ->
            persistFailure(runId, goal, "provider_unavailable", message)
            return failedRunResult(
                runId = runId,
                goal = goal,
                doneReason = "provider_unavailable",
                message = message,
            )
        }
        return try {
            val execution = ClawBotVlmPlugin.execute(
                context = helper.context,
                request = ClawBotVlmPlugin.Request(
                    goal = goal,
                    runId = runId,
                ),
                modelClient = HttpAgentLlmClient(
                    scope = CoroutineScope(currentCoroutineContext()),
                )
                    .asClawBotFlowModelClient(),
                hooks = ClawBotVlmPlugin.Hooks(
                    beforeOperation = {
                        helper.ensureRunActive()
                        toolHandle.throwIfStopRequested()
                    },
                    stopRequested = toolHandle::isManualStopRequested,
                    onProgress = { progress, extras ->
                        val progressRunId = firstNonBlank(extras["run_id"], runId)
                        helper.reportToolProgress(
                            callback = callback,
                            toolName = ClawBotVlmPlugin.RUN_LOG_TOOL,
                            progress = progress,
                            extras = extras + ("run_id" to progressRunId),
                            toolHandle = toolHandle,
                        )
                    },
                ),
            )
            val result = execution.payload
            val resultRunId = firstNonBlank(result["run_id"], runId)
            val finalStateId = firstNonBlank(
                mapArg(result["final_state"])["state_id"],
                execution.finalStateId,
            ).takeIf(String::isNotBlank)
            val doneReason = firstNonBlank(result["done_reason"]).ifBlank {
                if (result["success"] == true) "finished" else "error"
            }
            val content = firstNonBlank(result["finished_content"])
            if (doneReason == "waiting_input") {
                val question = content.ifBlank { "Please provide the information you need to continue." }
                return ToolExecutionResult.Error(
                    ClawBotVlmPlugin.RUN_LOG_TOOL,
                    "Visual tasks require additional input and no interaction channel is currently provided: $question",
                )
            }
            if (doneReason == "cancelled") {
                val message = firstNonBlank(result["error_message"], result["error_code"])
                    .ifBlank { "The visual task has stopped." }
                val payload = buildVlmTaskContextPayload(
                    requestedRunId = runId,
                    goal = goal,
                    resultRunId = resultRunId,
                    success = false,
                    doneReason = doneReason,
                    content = "",
                    finalStateId = finalStateId,
                    finalState = finalStatePayload(finalStateId),
                    stepCount = runStepCount(resultRunId),
                    extras = mapOf("error" to message),
                )
                val encoded = helper.encodeLocalizedPayload(payload)
                return ToolExecutionResult.Interrupted(
                    toolName = ClawBotVlmPlugin.RUN_LOG_TOOL,
                    summaryText = helper.localized("The visual task has stopped."),
                    previewJson = encoded,
                    rawResultJson = encoded,
                    interruptedBy = "user",
                    interruptionReason = "vlm_cancelled",
                )
            }
            if (result["success"] != true) {
                val message = firstNonBlank(result["error_message"], result["error_code"])
                    .ifBlank { "gui_task_failed" }
                return failedRunResult(
                    runId = resultRunId,
                    goal = goal,
                    doneReason = doneReason,
                    message = message,
                    finalStateId = finalStateId,
                )
            }
            val completed = content.ifBlank { "Visual tasks are completed." }
            val stepCount = runStepCount(resultRunId)
            val payload = buildVlmTaskContextPayload(
                requestedRunId = runId,
                goal = goal,
                resultRunId = resultRunId,
                success = true,
                doneReason = doneReason,
                content = completed,
                finalStateId = finalStateId,
                finalState = finalStatePayload(finalStateId),
                stepCount = stepCount,
                extras = result.filterKeys {
                    it in setOf(
                        "source",
                        "function_id",
                        "recall_hit",
                        "recalled_function_id",
                        "resolved_model",
                        "auto_registered",
                        "registered_function_id",
                        "registration_status",
                        "registration_error",
                    )
                },
            )
            val encoded = helper.encodeLocalizedPayload(payload)
            ToolExecutionResult.ContextResult(
                toolName = ClawBotVlmPlugin.RUN_LOG_TOOL,
                summaryText = helper.localized(completed),
                previewJson = encoded,
                rawResultJson = encoded,
                success = true,
            )
        } catch (error: CancellationException) {
            persistFailure(
                runId = runId,
                goal = goal,
                doneReason = "cancelled",
                message = error.message.orEmpty().ifBlank { "The visual task has stopped." },
            )
            throw error
        } catch (error: Exception) {
            val message = error.message.orEmpty().ifBlank { error.javaClass.simpleName }
            persistFailure(runId, goal, "error", message)
            failedRunResult(
                runId = runId,
                goal = goal,
                doneReason = "error",
                message = message,
            )
        }
    }

    private fun persistFailure(
        runId: String,
        goal: String,
        doneReason: String,
        message: String,
    ) {
        val existing = InternalRunLogStore.getRun(helper.context, runId)
        if (existing == null) {
            InternalRunLogStore.beginRun(
                context = helper.context,
                runId = runId,
                goal = goal,
                source = "vlm",
                toolName = ClawBotVlmPlugin.RUN_LOG_TOOL,
                operationDescription = goal,
            )
        }
        if (existing?.finishedAtMs == null) {
            InternalRunLogStore.finishRun(
                context = helper.context,
                runId = runId,
                success = false,
                doneReason = doneReason,
                errorMessage = message,
            )
        }
    }

    private fun failedRunResult(
        runId: String,
        goal: String = "",
        doneReason: String,
        message: String,
        finalStateId: String? = null,
    ): ToolExecutionResult.ContextResult {
        val localizedMessage = helper.localized(message)
        val payload = buildVlmTaskContextPayload(
            requestedRunId = runId,
            goal = goal,
            resultRunId = runId,
            success = false,
            doneReason = doneReason,
            content = "",
            finalStateId = finalStateId,
            finalState = finalStatePayload(finalStateId),
            stepCount = runStepCount(runId),
            extras = mapOf("error" to localizedMessage),
        )
        val encoded = helper.encodeLocalizedPayload(payload)
        return ToolExecutionResult.ContextResult(
            toolName = ClawBotVlmPlugin.RUN_LOG_TOOL,
            summaryText = localizedMessage,
            previewJson = encoded,
            rawResultJson = encoded,
            success = false,
        )
    }

    private fun runStepCount(runId: String): Int? =
        InternalRunLogStore.getRun(helper.context, runId)?.steps?.size

    private fun finalStatePayload(stateId: String?): Map<String, Any?>? = stateId
        ?.takeIf(String::isNotBlank)
        ?.let { InternalRunLogStore.statePayload(helper.context, it) }
        ?.takeIf(Map<String, Any?>::isNotEmpty)
        ?.let { state ->
            state.filterKeys {
                it == "state_id" || it == "package_name" ||
                    it == "activity_name" || it == "display"
            }
        }

    private suspend fun prepareOfficialModelRoute(): String? {
        if (!SceneOperationConfigStore.getConfig().useOfficialService) return null
        if (OfficialVlmOperationConfigStore.getConfig().isConfigured()) return null

        runCatching { AppUpdateManager.checkNow(helper.context, force = true) }
        if (OfficialVlmOperationConfigStore.getConfig().isConfigured()) return null

        val binding = SceneModelBindingStore.getBinding(SceneOperationConfigStore.SCENE_ID)
        val boundProviderReady = binding
            ?.providerProfileId
            ?.let(ModelProviderConfigStore::getProfile)
            ?.isConfigured() == true
        if (boundProviderReady || ModelProviderConfigStore.getConfig().isConfigured()) return null

        return "ClawBot's official built-in model is temporarily unavailable, please try again later or select another Provider in the model scenario."
    }
}

/** Stable context envelope returned to the outer Agent after a VLM task. */
internal fun buildVlmTaskContextPayload(
    requestedRunId: String,
    goal: String,
    resultRunId: String,
    success: Boolean,
    doneReason: String,
    content: String,
    finalStateId: String?,
    finalState: Map<String, Any?>? = null,
    stepCount: Int? = null,
    extras: Map<String, Any?> = emptyMap(),
): Map<String, Any?> = linkedMapOf<String, Any?>().apply {
    val autoRegistered = extras["auto_registered"] == true
    put("context_type", "vlm_task_result")
    put("requested_run_id", requestedRunId)
    put("run_id", resultRunId)
    put("run_log_id", resultRunId)
    put("goal", goal)
    put("success", success)
    put("status", if (success) "succeeded" else "failed")
    put("done_reason", doneReason)
    put("content", content)
    put("finished_content", content)
    put("final_state_id", finalStateId)
    put("final_state", finalState)
    put("step_count", stepCount)
    put("action_count", stepCount)
    if (success) {
        put("registration_available", true)
        put(
            "registration_hint",
            if (autoRegistered) {
                "This task has been automatically registered as a multiplex instruction and can be executed directly in the reuse instruction."
            } else {
                "This successful operation has been saved as RunLog and can be registered as a multiplexing instruction for fast execution next time."
            },
        )
    }
    put(
        "next_agent_instruction",
        if (success) {
            if (autoRegistered) {
                "Treat this VLM task result as the current execution context. Tell the " +
                    "user the task completed and was registered as a reusable Function. " +
                    "Use registered_function_id for reuse and final_state for follow-up."
            } else {
                "Treat this VLM task result as the current execution context. Tell the " +
                    "user the successful run was saved as a RunLog and can be registered " +
                    "as a reusable Function. Do not claim registration already succeeded. " +
                    "Use run_log_id for registration and final_state for follow-up."
            }
        } else {
            "Treat this as the current VLM task failure context. Preserve goal and " +
                "run_log_id when explaining the failure or deciding whether to retry."
        },
    )
    putAll(extras.filterValues { it != null })
}.filterValues { it != null }
