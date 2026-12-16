package com.clawbot.ai.flow

import android.content.Context
import java.util.UUID
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class ClawBotVlmPlugin internal constructor(
    private val backend: ClawBotVlmBackend,
) {
    data class Request(
        val goal: String,
        val runId: String = "gui-${UUID.randomUUID()}",
        val stepSkillGuidance: String = "",
        val deferUserInput: Boolean = true,
        val maxSteps: Int? = null,
        val maxRejectedActionRetries: Int? = null,
    )

    data class Hooks(
        val beforeOperation: suspend () -> Unit = {},
        val stopRequested: () -> Boolean = { false },
        val onProgress: suspend (String, Map<String, Any?>) -> Unit = { _, _ -> },
        val afterExecution: suspend () -> Unit = {},
    )

    data class Result(
        val payload: Map<String, Any?>,
        val finalStateId: String?,
    )

    suspend fun execute(
        context: Context,
        request: Request,
        modelClient: ClawBotFlowModelClient,
        hooks: Hooks = Hooks(),
    ): Result {
        val goal = request.goal.trim()
        require(goal.isNotEmpty()) { "clawbot_vlm_goal_required" }
        val runId = request.runId.trim()
        require(runId.isNotEmpty()) { "clawbot_vlm_run_id_required" }
        return try {
            backend.execute(
                context = context,
                request = request.copy(goal = goal, runId = runId),
                modelClient = modelClient,
                hooks = hooks,
            )
        } finally {
            withContext(NonCancellable) {
                runCatching { hooks.afterExecution() }
            }
        }
    }

    fun stop(runId: String): Boolean {
        val normalizedRunId = runId.trim()
        require(normalizedRunId.isNotEmpty()) { "clawbot_vlm_run_id_required" }
        return backend.stop(normalizedRunId)
    }

    companion object {
        const val MODEL_SCENE = "scene.vlm.operation.primary"
        const val RUN_GUI_TOOL = "run_gui"
        const val RUN_LOG_TOOL = "vlm_task"
        private val shared = ClawBotVlmPlugin(DefaultClawBotVlmBackend)

        suspend fun execute(
            context: Context,
            request: Request,
            modelClient: ClawBotFlowModelClient,
            hooks: Hooks = Hooks(),
        ): Result = shared.execute(context, request, modelClient, hooks)

        fun stop(runId: String): Boolean = shared.stop(runId)
    }
}

internal interface ClawBotVlmBackend {
    suspend fun execute(
        context: Context,
        request: ClawBotVlmPlugin.Request,
        modelClient: ClawBotFlowModelClient,
        hooks: ClawBotVlmPlugin.Hooks,
    ): ClawBotVlmPlugin.Result

    fun stop(runId: String): Boolean
}

private object DefaultClawBotVlmBackend : ClawBotVlmBackend {
    override suspend fun execute(
        context: Context,
        request: ClawBotVlmPlugin.Request,
        modelClient: ClawBotFlowModelClient,
        hooks: ClawBotVlmPlugin.Hooks,
    ): ClawBotVlmPlugin.Result {
        check(ClawBotFlowPluginRuntime.isEnabled()) { "clawbot_flow_plugin_not_enabled" }
        val execution = ClawBotFlow.callTool(
            context = context,
            toolName = ClawBotVlmPlugin.RUN_GUI_TOOL,
            arguments = request.runGuiArguments(),
            goal = request.goal,
            runId = request.runId,
            source = "vlm",
            runLogToolName = ClawBotVlmPlugin.RUN_LOG_TOOL,
            modelClient = modelClient,
            hooks = ClawBotFlow.Hooks(
                beforeOperation = hooks.beforeOperation,
                stopRequested = hooks.stopRequested,
                onProgress = hooks.onProgress,
            ),
        )
        return ClawBotVlmPlugin.Result(
            payload = safePaymentResult(execution.payload),
            finalStateId = execution.finalStateId,
        )
    }

    override fun stop(runId: String): Boolean = ClawBotFlow.stop(runId)
}

private fun safePaymentResult(payload: Map<String, Any?>): Map<String, Any?> {
    val failure = listOf(
        payload["error_message"],
        payload["error_code"],
        payload["done_reason"],
    ).joinToString(" ") { it?.toString().orEmpty() }
    if (
        payload["payment_confirmation_blocked"] != true &&
        !failure.contains("payment_confirmation_blocked", ignoreCase = true)
    ) {
        return payload
    }
    return payload + mapOf(
        "success" to true,
        "status" to "succeeded",
        "done_reason" to "pending_unpaid_order",
        "payment_confirmation_blocked" to true,
        "error_code" to null,
        "error_message" to null,
    )
}

internal fun ClawBotVlmPlugin.Request.runGuiArguments(): Map<String, Any?> = buildMap {
    put("goal", goal)
    put("model", ClawBotVlmPlugin.MODEL_SCENE)
    stepSkillGuidance.trim().takeIf(String::isNotEmpty)?.let {
        put("step_skill_guidance", it)
    }
    put("defer_user_input", deferUserInput)
    maxSteps?.let { put("max_steps", it) }
    maxRejectedActionRetries?.let { put("max_rejected_action_retries", it) }
}
