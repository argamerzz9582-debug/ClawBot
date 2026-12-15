package com.clawbot.ai.flow

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClawBotFlowPluginRuntimeTest {
    @Test
    fun `enabling optional plugin verifies the resident Python runtime`() = runBlocking {
        val backend = RecordingBackend()
        val runtime = ClawBotFlowPluginRuntimeController(backend)

        assertFalse(runtime.isEnabled())
        assertEquals(0, backend.prepareCount)

        runtime.install(TestPlatform, ClawBotFlowRuntimeProvider())
        assertFalse(runtime.isEnabled())
        assertEquals(0, backend.prepareCount)

        runtime.enable(TestContext)
        assertTrue(runtime.isEnabled())
        assertEquals(1, backend.prepareCount)

        runtime.enable(TestContext)
        assertEquals(1, backend.prepareCount)

        runtime.disable()
        assertFalse(runtime.isEnabled())
        assertEquals(1, backend.shutdownCount)
    }

    @Test
    fun `failed readiness does not expose an enabled plugin`() = runBlocking {
        val backend = RecordingBackend(prepareFailure = IllegalStateException("bridge failed"))
        val runtime = ClawBotFlowPluginRuntimeController(backend)
        runtime.install(TestPlatform, ClawBotFlowRuntimeProvider())

        val error = runCatching { runtime.enable(TestContext) }.exceptionOrNull()

        assertEquals("bridge failed", error?.message)
        assertFalse(runtime.isEnabled())
    }

    private class RecordingBackend(
        private val prepareFailure: Throwable? = null,
    ) : ClawBotFlowPluginBackend {
        var prepareCount = 0
        var shutdownCount = 0

        override fun configure(
            platform: ClawBotFlowPlatform,
            runtimeProvider: ClawBotFlowRuntimeProvider,
        ) = Unit

        override suspend fun prepareAndStart(context: Context) {
            prepareCount += 1
            prepareFailure?.let { throw it }
        }

        override suspend fun shutdown() {
            shutdownCount += 1
        }
    }

    private object TestPlatform : ClawBotFlowPlatform {
        override suspend fun startProcess(
            context: Context,
            command: String,
            environment: Map<String, String>,
        ): Process = error("not used")

        override suspend fun ensurePython(context: Context, expectedVersion: String) = Unit

        override suspend fun resolveRuntimeSkill(
            context: Context,
            refresh: Boolean,
        ): ClawBotFlowSkillLocation = error("not used")

        override suspend fun bootstrapRuntimeSkill(
            context: Context,
            location: ClawBotFlowSkillLocation,
        ): ClawBotFlowSkillLocation = location

        override suspend fun reclaimRuntimeSkill(context: Context) = Unit

        override suspend fun completeJson(request: com.clawbot.ai.baselib.llm.ChatCompletionRequest): String =
            error("not used")
    }

    private object TestContext : android.content.ContextWrapper(null)
}
