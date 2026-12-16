package com.clawbot.ai.plugin.official.agentweb

import android.content.Context
import com.clawbot.ai.baselib.llm.AssistantToolCall
import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import com.clawbot.ai.agent.tool.handlers.ToolHandler
import com.clawbot.ai.plugin.ClawBotPlugin
import com.clawbot.ai.plugin.ClawBotPluginActionDefinition
import com.clawbot.ai.plugin.ClawBotPluginActionGroup
import com.clawbot.ai.plugin.ClawBotPluginActionHandler
import com.clawbot.ai.plugin.ClawBotPluginContribution
import com.clawbot.ai.plugin.ClawBotPluginDescriptor
import com.clawbot.ai.plugin.ClawBotPluginKind
import com.clawbot.ai.plugin.ClawBotPluginProvider
import com.clawbot.ai.plugin.ClawBotPluginToolDefinition
import com.clawbot.ai.plugin.ClawBotPluginToolGroup
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Built-in plugin boundary for validated local Agent Web surfaces. */
internal class AgentWebPluginProvider(private val context: Context) : ClawBotPluginProvider {
    override val descriptor = ClawBotPluginDescriptor(
        id = ID,
        name = "Agent Web",
        version = "1.1.0",
        description = "Open and manage validated local Web UIs for installed Agent runtimes.",
        publisher = "ClawBot",
        kind = ClawBotPluginKind.BUNDLED_MODULE,
        capabilities = listOf(
            "OpenCode Web",
            "Kimi Code Web",
            "Validated loopback handoff",
        ),
        required = true,
        presentation = buildJsonObject {
            put("visibility", "hidden")
        },
    )

    override fun create(): ClawBotPlugin = AgentWebPlugin(context.applicationContext)

    companion object {
        const val ID = "com.clawbot.agent-web"
    }
}

private class AgentWebPlugin(context: Context) : ClawBotPlugin {
    private val controller: AgentWebController = AgentWebRuntimeManager(
        gateway = AndroidAgentWebRuntimeGateway(context),
        configurationProvider = AndroidAgentWebConfigurationProvider(context),
    )

    override fun contribution() = ClawBotPluginContribution(
        toolGroups = listOf(
            ClawBotPluginToolGroup(
                definitions = AgentWebTools.definitions(),
                handlerFactory = { AgentWebToolHandler(controller) },
            ),
        ),
        actionGroups = listOf(
            ClawBotPluginActionGroup(
                definitions = AgentWebActions.definitions(),
                handlerFactory = { AgentWebActionHandler(controller) },
            ),
        ),
    )
}

internal object AgentWebTools {
    const val OPEN_KIMI = "open_kimi_web"
    const val KIMI_STATUS = "get_kimi_web_status"
    const val STOP_KIMI = "stop_kimi_web"
    const val OPEN_OPENCODE = "open_opencode_web"
    const val OPENCODE_STATUS = "get_opencode_web_status"
    const val STOP_OPENCODE = "stop_opencode_web"

    val names = linkedSetOf(
        OPEN_KIMI,
        KIMI_STATUS,
        STOP_KIMI,
        OPEN_OPENCODE,
        OPENCODE_STATUS,
        STOP_OPENCODE,
    )

    fun definitions(): List<ClawBotPluginToolDefinition> = listOf(
        definition(
            name = OPEN_KIMI,
            displayName = "Open Kimi Code Web",
            description = "Open the installed Kimi Code Web UI in the system browser. Call only " +
                "after the user explicitly asks to open Kimi Web. The authenticated URL remains " +
                "inside the native host and is never returned.",
            efforts = listOf("low", "medium", "high", "xhigh", "max"),
        ),
        definition(
            name = KIMI_STATUS,
            displayName = "Get Kimi Code Web status",
            description = "Check whether the managed Kimi Code Web process is starting or running.",
        ),
        definition(
            name = STOP_KIMI,
            displayName = "Stop Kimi Code Web",
            description = "Stop the managed Kimi Code Web process only after the user " +
                "explicitly asks to stop or close it.",
        ),
        definition(
            name = OPEN_OPENCODE,
            displayName = "Open OpenCode Web",
            description = "Open the installed OpenCode V2 Web UI in the system browser with the shared Provider " +
                "and model. Call only after the user explicitly asks to open OpenCode Web. " +
                "The host creates a fresh one-time sign-in link; credentials and links are never returned.",
        ),
        definition(
            name = OPENCODE_STATUS,
            displayName = "Get OpenCode Web status",
            description = "Check whether the managed OpenCode Web process is starting or running.",
        ),
        definition(
            name = STOP_OPENCODE,
            displayName = "Stop OpenCode Web",
            description = "Stop the managed OpenCode Web process only after the user explicitly asks to stop or close it.",
        ),
    )

    private fun definition(
        name: String,
        displayName: String,
        description: String,
        efforts: List<String> = emptyList(),
    ) = ClawBotPluginToolDefinition(
        name = name,
        displayName = displayName,
        description = description,
        parameters = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                if (efforts.isNotEmpty()) {
                    put("reasoning_effort", buildJsonObject {
                        put("type", "string")
                        put("description", "Optional reasoning effort for the new Web process.")
                        put("enum", buildJsonArray {
                            efforts.forEach { add(JsonPrimitive(it)) }
                        })
                    })
                }
            })
            put("additionalProperties", false)
        },
    )
}

internal object AgentWebActions {
    const val OPEN_KIMI = AgentWebTools.OPEN_KIMI
    const val KIMI_STATUS = AgentWebTools.KIMI_STATUS
    const val STOP_KIMI = AgentWebTools.STOP_KIMI
    const val OPEN_OPENCODE = AgentWebTools.OPEN_OPENCODE
    const val OPENCODE_STATUS = AgentWebTools.OPENCODE_STATUS
    const val STOP_OPENCODE = AgentWebTools.STOP_OPENCODE

    val ids = linkedSetOf(
        OPEN_KIMI,
        KIMI_STATUS,
        STOP_KIMI,
        OPEN_OPENCODE,
        OPENCODE_STATUS,
        STOP_OPENCODE,
    )

    fun definitions(): List<ClawBotPluginActionDefinition> = listOf(
        action(
            id = OPEN_OPENCODE,
            displayName = "OpenCode Web",
            description = "Open the local OpenCode V2 browser interface.",
            packageId = AgentWebService.OPENCODE.packageId,
            agentId = "opencode-acp",
            quickLaunchOrder = 0,
            statusAction = OPENCODE_STATUS,
            stopAction = STOP_OPENCODE,
            labelEn = "OpenCode Web",
            shortLabelEn = "OpenCode Web",
            descriptionEn = "Open the local Web UI with the shared Provider and model",
        ),
        action(
            id = OPEN_KIMI,
            displayName = "Kimi Code Web",
            description = "Open the local Kimi Code browser interface.",
            packageId = AgentWebService.KIMI.packageId,
            agentId = "kimi-code-acp",
            quickLaunchOrder = 1,
            statusAction = KIMI_STATUS,
            stopAction = STOP_KIMI,
            labelEn = "Kimi Code Web",
            shortLabelEn = "Kimi Web",
            descriptionEn = "Open the local Web UI with the shared Provider and model",
        ),
        lifecycleAction(
            id = KIMI_STATUS,
            displayName = "Get Kimi Code Web status",
            description = "Report whether the managed Kimi Code Web process is running.",
        ),
        lifecycleAction(
            id = STOP_KIMI,
            displayName = "Stop Kimi Code Web",
            description = "Stop the managed Kimi Code Web process.",
        ),
        lifecycleAction(
            id = OPENCODE_STATUS,
            displayName = "Get OpenCode Web status",
            description = "Report whether the managed OpenCode Web process is running.",
        ),
        lifecycleAction(
            id = STOP_OPENCODE,
            displayName = "Stop OpenCode Web",
            description = "Stop the managed OpenCode Web process.",
        ),
    )

    /**
     * Status/stop stay invocable through the shared action boundary but carry
     * no placement, so placement-driven surfaces never render them as
     * standalone tiles; the owning open action links to them instead.
     */
    private fun lifecycleAction(
        id: String,
        displayName: String,
        description: String,
    ) = ClawBotPluginActionDefinition(
        id = id,
        displayName = displayName,
        description = description,
    )

    private fun action(
        id: String,
        displayName: String,
        description: String,
        packageId: String,
        agentId: String,
        quickLaunchOrder: Int,
        statusAction: String,
        stopAction: String,
        labelEn: String,
        shortLabelEn: String,
        descriptionEn: String,
    ) = ClawBotPluginActionDefinition(
        id = id,
        displayName = displayName,
        description = description,
        presentation = buildJsonObject {
            put("placement", "agent_settings")
            put("placements", buildJsonArray {
                add(JsonPrimitive("agent_settings"))
                add(JsonPrimitive("home_drawer_quick_launch"))
            })
            put("icon", "globe")
            put("packageId", packageId)
            put("agentId", agentId)
            put("quickLaunchOrder", quickLaunchOrder)
            put("statusAction", statusAction)
            put("stopAction", stopAction)
            put("label", localized(labelEn))
            put("shortLabel", localized(shortLabelEn))
            put("description", localized(descriptionEn))
        },
    )

    private fun localized(text: String) = buildJsonObject {
        // Preserve the established plugin presentation shape for older readers.
        put("zh", text)
        put("en", text)
    }
}

private class AgentWebActionHandler(
    private val controller: AgentWebController,
) : ClawBotPluginActionHandler {
    override val actionIds: Set<String> = AgentWebActions.ids

    override suspend fun execute(actionId: String, args: JsonObject): JsonObject {
        return when (actionId) {
            AgentWebActions.OPEN_KIMI -> controller.open(
                AgentWebService.KIMI,
                args.reasoningEffort(),
            )
            AgentWebActions.KIMI_STATUS -> controller.status(AgentWebService.KIMI)
            AgentWebActions.STOP_KIMI -> controller.stop(AgentWebService.KIMI)
            AgentWebActions.OPEN_OPENCODE -> controller.open(AgentWebService.OPENCODE, args.reasoningEffort())
            AgentWebActions.OPENCODE_STATUS -> controller.status(AgentWebService.OPENCODE)
            AgentWebActions.STOP_OPENCODE -> controller.stop(AgentWebService.OPENCODE)
            else -> error("Unsupported Agent Web action: $actionId")
        }.toJson()
    }
}

private class AgentWebToolHandler(
    private val controller: AgentWebController,
) : ToolHandler {
    override val toolNames: Set<String> = AgentWebTools.names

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
            return ToolExecutionResult.Error(toolName, "Unsupported Agent Web tool")
        }
        return try {
            toolHandle.throwIfStopRequested()
            val result = when (toolName) {
                AgentWebTools.OPEN_KIMI -> controller.open(
                    AgentWebService.KIMI,
                    args.reasoningEffort(),
                )
                AgentWebTools.KIMI_STATUS -> controller.status(AgentWebService.KIMI)
                AgentWebTools.STOP_KIMI -> controller.stop(AgentWebService.KIMI)
                AgentWebTools.OPEN_OPENCODE -> controller.open(AgentWebService.OPENCODE, args.reasoningEffort())
                AgentWebTools.OPENCODE_STATUS -> controller.status(AgentWebService.OPENCODE)
                AgentWebTools.STOP_OPENCODE -> controller.stop(AgentWebService.OPENCODE)
                else -> error("Unsupported Agent Web tool: $toolName")
            }
            val encoded = result.toJson().toString()
            ToolExecutionResult.ContextResult(
                toolName = toolName,
                summaryText = result.summary(),
                previewJson = encoded,
                rawResultJson = encoded,
                success = result.success,
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            ToolExecutionResult.Error(
                toolName,
                error.message.orEmpty().ifBlank { error.javaClass.simpleName },
            )
        }
    }
}

private fun JsonObject.reasoningEffort(): String? =
    get("reasoning_effort")?.jsonPrimitive?.contentOrNull?.trim()?.takeIf(String::isNotEmpty)

private fun AgentWebOperationResult.summary(): String = when (code) {
    AgentWebResultCode.OPENED -> "Opened in the system browser ${service.displayName}"
    AgentWebResultCode.RUNNING -> "${service.displayName} is running"
    AgentWebResultCode.STARTING -> "${service.displayName} is starting"
    AgentWebResultCode.STOPPED -> "Stopped ${service.displayName}"
    AgentWebResultCode.NOT_RUNNING -> "${service.displayName} is not running"
    AgentWebResultCode.RUNTIME_MISSING -> "${service.displayName} not installed"
    AgentWebResultCode.PROVIDER_REQUIRED -> "A unified Dispatch Provider has not yet been configured."
    AgentWebResultCode.MODEL_REQUIRED -> "The Unified Dispatch model has not yet been selected."
    AgentWebResultCode.UNSUPPORTED_PROVIDER -> "The current provider is not supported by ${service.displayName}"
    AgentWebResultCode.START_FAILED -> "${service.displayName} Start failed"
    AgentWebResultCode.STOP_FAILED -> "${service.displayName} Stopped failing"
    AgentWebResultCode.URL_TIMEOUT -> "Waiting for ${service.displayName} to be timed."
    AgentWebResultCode.BROWSER_UNAVAILABLE -> "No system browser available"
    AgentWebResultCode.PAIRING_FAILED -> "${service.displayName} Browser login link generation failure, please try again"
}
