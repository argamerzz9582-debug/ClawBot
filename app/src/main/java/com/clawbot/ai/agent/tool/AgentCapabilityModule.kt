package com.clawbot.ai.agent.tool

import android.content.Context
import com.clawbot.ai.agent.personal.PersonalContextCapabilityModule
import com.clawbot.ai.agent.AgentScheduleToolBridge
import com.clawbot.ai.agent.AgentWorkspaceManager
import com.clawbot.ai.agent.SubagentDispatcher
import com.clawbot.ai.agent.tool.handlers.BrowserToolHandler
import com.clawbot.ai.agent.tool.handlers.ContextToolHandler
import com.clawbot.ai.agent.tool.handlers.FileToolHandler
import com.clawbot.ai.agent.tool.handlers.ImageGenerationToolHandler
import com.clawbot.ai.agent.tool.handlers.MemoryLoadToolHandler
import com.clawbot.ai.agent.tool.handlers.MemoryToolHandler
import com.clawbot.ai.agent.tool.handlers.PrivilegedToolHandler
import com.clawbot.ai.agent.tool.handlers.SharedHelper
import com.clawbot.ai.agent.tool.handlers.SkillsToolHandler
import com.clawbot.ai.agent.tool.handlers.StickerToolHandler
import com.clawbot.ai.agent.tool.handlers.SubagentToolHandler
import com.clawbot.ai.agent.tool.handlers.SystemToolHandler
import com.clawbot.ai.agent.tool.handlers.TerminalToolHandler
import com.clawbot.ai.agent.tool.handlers.ToolHandler
import com.clawbot.ai.agent.tool.handlers.VlmToolHandler
import com.clawbot.ai.agent.tool.handlers.WebToolHandler
import com.clawbot.ai.baselib.util.ClawBotLog
import com.clawbot.ai.selfmanage.SelfManageRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.JsonObject

data class AgentCapabilityToolDefinition(
    val name: String,
    val displayName: String,
    val description: String,
    val parameters: JsonObject,
    val toolType: String,
    val serverName: String? = null,
)

interface AgentCapabilityModule {
    val handlers: List<ToolHandler>

    /**
     * Model-facing definitions owned by the same lifecycle as [handlers].
     *
     * Session-scoped capabilities such as ACP-provided MCP servers must enter
     * the canonical Agent catalog here. Keeping definitions and execution in
     * one module prevents a stale definition from outliving its handler.
     */
    val toolDefinitions: List<AgentCapabilityToolDefinition>
        get() = emptyList()
}

class AgentToolHandlerModule(
    override val handlers: List<ToolHandler>,
) : AgentCapabilityModule

class BuiltInAgentCapabilityModule(
    context: Context,
    scope: CoroutineScope,
    scheduleToolBridge: AgentScheduleToolBridge,
    workspaceManager: AgentWorkspaceManager,
    subagentDispatcher: SubagentDispatcher,
    helper: SharedHelper,
    includeVlmTool: Boolean,
) : AgentCapabilityModule {
    private val terminalHandler = TerminalToolHandler(helper, workspaceManager, scope)
    private val privilegedHandler = PrivilegedToolHandler(
        helper,
        workspaceManager,
    )

    override val handlers: List<ToolHandler> = PersonalContextCapabilityModule(context).handlers + listOfNotNull(
        ContextToolHandler(helper),
        VlmToolHandler(context).takeIf { includeVlmTool },
        privilegedHandler,
        terminalHandler,
        BrowserToolHandler(helper, workspaceManager),
        WebToolHandler(helper),
        ImageGenerationToolHandler(helper, workspaceManager),
        StickerToolHandler(helper, workspaceManager),
        FileToolHandler(helper, workspaceManager),
        SkillsToolHandler(helper, workspaceManager),
        SystemToolHandler(helper, scheduleToolBridge, workspaceManager),
        MemoryToolHandler(helper),
        MemoryLoadToolHandler(helper),
        SubagentToolHandler(helper, subagentDispatcher),
    ).let { base ->
        // Self-management tools (MCP registry, skills/plugins, settings,
        // audit/rollback, permission mode, Ubuntu execution): one runtime
        // provides both handlers and their static definitions.
        runCatching { SelfManageRuntime.initialize(context) }
            .onFailure { ClawBotLog.e("[SelfManage]", "runtime init failed: ${it.message}") }
        base + runCatching { SelfManageRuntime.handlers() }
            .onFailure { ClawBotLog.e("[SelfManage]", "handler wiring failed: ${it.message}") }
            .getOrDefault(emptyList())
    }
}
