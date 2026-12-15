package com.clawbot.ai.flow

import android.content.Context
import com.clawbot.ai.baselib.llm.ChatCompletionRequest
import com.clawbot.ai.baselib.llm.ChatCompletionTurn
import com.clawbot.ai.baselib.runlog.State
import com.clawbot.ai.baselib.runlog.actionOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ClawBotVlmPluginTest {
    @Test
    fun `VLM delegates execution to its configured backend`() = runBlocking {
        val backend = RecordingBackend()
        val runtime = ClawBotVlmPlugin(backend)
        var afterExecutionCount = 0

        val result = runtime.execute(
            context = TestContext,
            request = ClawBotVlmPlugin.Request(goal = " open settings ", runId = " run-1 "),
            modelClient = UnusedModelClient,
            hooks = ClawBotVlmPlugin.Hooks(
                afterExecution = { afterExecutionCount += 1 },
            ),
        )

        assertEquals("open settings", backend.request?.goal)
        assertEquals("run-1", backend.request?.runId)
        assertEquals(true, result.payload["success"])
        assertEquals(1, afterExecutionCount)
    }

    @Test
    fun `default request delegates guidance ownership to Python harness`() {
        val arguments = ClawBotVlmPlugin.Request("order me a coffee").runGuiArguments()

        assertEquals(false, arguments.containsKey("step_skill_guidance"))
        assertEquals("order me a coffee", arguments["goal"])
        assertEquals(false, arguments.containsKey("max_steps"))
    }

    @Test
    fun `explicit guidance remains a temporary caller override`() {
        val arguments = ClawBotVlmPlugin.Request(
            goal = "open settings",
            stepSkillGuidance = "temporary experiment guidance",
        ).runGuiArguments()

        assertEquals(
            "temporary experiment guidance",
            arguments["step_skill_guidance"],
        )
    }

    @Test
    fun `device host blocks payment confirmation actions`() {
        val state = State.create(
            packageName = "com.example.shop",
            activityName = "CheckoutActivity",
            displayWidth = 1080,
            displayHeight = 2400,
            xml = "<node text='立即支付'/>",
        )

        assertEquals(true, blocksPaymentConfirmation(state, actionOf("click")))
        assertEquals(
            false,
            blocksPaymentConfirmation(state, actionOf("press_key", mapOf("key" to "BACK"))),
        )
    }

    private class RecordingBackend : ClawBotVlmBackend {
        var request: ClawBotVlmPlugin.Request? = null

        override suspend fun execute(
            context: Context,
            request: ClawBotVlmPlugin.Request,
            modelClient: ClawBotFlowModelClient,
            hooks: ClawBotVlmPlugin.Hooks,
        ): ClawBotVlmPlugin.Result {
            this.request = request
            return ClawBotVlmPlugin.Result(mapOf("success" to true), null)
        }

        override fun stop(runId: String): Boolean = false
    }

    private object UnusedModelClient : ClawBotFlowModelClient {
        override suspend fun streamTurn(
            request: ChatCompletionRequest,
            onReasoningUpdate: (suspend (String) -> Unit)?,
        ): ChatCompletionTurn = error("not used")
    }

    private object TestContext : android.content.ContextWrapper(null)
}
