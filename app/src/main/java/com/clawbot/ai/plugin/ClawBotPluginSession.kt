package com.clawbot.ai.plugin

import com.clawbot.ai.agent.tool.handlers.ToolHandler
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking

class ClawBotPluginSession internal constructor(
    val toolDefinitions: List<ClawBotPluginToolDefinition>,
    val toolHandlers: List<ToolHandler>,
    val actionDefinitions: List<ClawBotPluginActionDefinition> = emptyList(),
    val actionHandlers: List<ClawBotPluginActionHandler> = emptyList(),
) : AutoCloseable {
    private val closed = AtomicBoolean(false)

    suspend fun closeSuspending() {
        if (!closed.compareAndSet(false, true)) return
        actionHandlers.asReversed().forEach { handler ->
            runCatching { handler.dispose() }
        }
        toolHandlers.asReversed().forEach { handler ->
            runCatching { handler.dispose() }
        }
    }

    override fun close() {
        runBlocking { closeSuspending() }
    }
}
