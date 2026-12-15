package com.clawbot.ai.plugin

import com.clawbot.ai.agent.tool.handlers.ToolHandler
import kotlinx.serialization.json.JsonObject

object ClawBotPluginContract {
    const val CURRENT_INTERFACE_VERSION = 1
}

enum class ClawBotPluginKind(val wireName: String) {
    BUNDLED_MODULE("bundled_module"),
    RUNTIME_BUNDLE("runtime_bundle"),
    COMPANION_APP("companion_app")
}

data class ClawBotPluginDescriptor(
    val id: String,
    val name: String,
    val version: String,
    val interfaceVersion: Int = ClawBotPluginContract.CURRENT_INTERFACE_VERSION,
    val description: String,
    val publisher: String,
    val kind: ClawBotPluginKind = ClawBotPluginKind.RUNTIME_BUNDLE,
    val downloadSizeBytes: Long = 0,
    val capabilities: List<String> = emptyList(),
    val required: Boolean = false,
    /** Install the runtime on first startup, without enabling its tools. */
    val installByDefault: Boolean = false,
    val settingsSchema: JsonObject = JsonObject(emptyMap()),
    val presentation: JsonObject = JsonObject(emptyMap())
)

data class ClawBotPluginToolDefinition(
    val name: String,
    val displayName: String,
    val description: String,
    val parameters: JsonObject,
    val ownerPluginId: String? = null
)

data class ClawBotPluginToolGroup(
    val definitions: List<ClawBotPluginToolDefinition>,
    val handlerFactory: () -> ToolHandler
)

/**
 * A user-facing operation contributed by a plugin.
 *
 * Actions are intentionally separate from Agent tool calls: a settings page
 * can invoke one without manufacturing an ACP turn, while the plugin may
 * still expose the same business operation through a normal tool adapter.
 */
data class ClawBotPluginActionDefinition(
    val id: String,
    val displayName: String,
    val description: String,
    val presentation: JsonObject = JsonObject(emptyMap()),
    val ownerPluginId: String? = null,
)

interface ClawBotPluginActionHandler {
    val actionIds: Set<String>

    fun canHandle(actionId: String): Boolean = actionId in actionIds

    suspend fun execute(actionId: String, args: JsonObject): JsonObject

    suspend fun dispose() = Unit
}

data class ClawBotPluginActionGroup(
    val definitions: List<ClawBotPluginActionDefinition>,
    val handlerFactory: () -> ClawBotPluginActionHandler,
)

data class ClawBotPluginContribution(
    val toolGroups: List<ClawBotPluginToolGroup> = emptyList(),
    val actionGroups: List<ClawBotPluginActionGroup> = emptyList(),
)

interface ClawBotPlugin {
    fun contribution(): ClawBotPluginContribution = ClawBotPluginContribution()

    suspend fun onEnable() = Unit

    suspend fun onDisable() = Unit
}

interface ClawBotPluginProvider {
    val descriptor: ClawBotPluginDescriptor

    suspend fun install() = Unit

    suspend fun update() = install()

    suspend fun uninstall() = Unit

    fun create(): ClawBotPlugin
}

data class ClawBotPluginStoredState(
    val pluginId: String,
    val enabled: Boolean,
    val installPending: Boolean = false,
)

interface ClawBotPluginStateStore {
    fun read(): List<ClawBotPluginStoredState>

    fun readWithDefaults(
        defaults: List<ClawBotPluginStoredState>
    ): List<ClawBotPluginStoredState> = read()

    fun write(states: List<ClawBotPluginStoredState>)
}

data class ClawBotPluginState(
    val descriptor: ClawBotPluginDescriptor,
    val installed: Boolean,
    val enabled: Boolean,
    val compatible: Boolean,
    val errorMessage: String? = null
)
