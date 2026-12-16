package com.clawbot.ai.plugin

import android.content.Context
import com.clawbot.ai.agent.AgentToolDefinitions
import com.clawbot.ai.plugin.official.ClawBotVlmLiteProvider
import com.clawbot.ai.plugin.official.OfficialClawBotPluginProviders
import kotlinx.serialization.json.JsonObject

class ClawBotPluginHost private constructor(context: Context) {
    private val applicationContext = context.applicationContext
    private val platform = ClawBotPluginPlatform(
        providerSource = {
            ClawBotPluginProviderRegistry.createProviders(applicationContext)
        },
        stateStore = SharedPreferencesClawBotPluginStateStore(applicationContext),
        reservedToolNames =
            AgentToolDefinitions.reservedToolNames() + PluginDiscoveryToolHandler.TOOL_NAMES,
        defaultEnabledPluginIds = setOf(ClawBotVlmLiteProvider.ID),
    )

    suspend fun list(): List<ClawBotPluginState> {
        OfficialClawBotPluginProviders.refreshCatalog(applicationContext)
        return platform.list()
    }

    suspend fun install(pluginId: String): ClawBotPluginState {
        OfficialClawBotPluginProviders.refreshCatalog(applicationContext, force = true)
        return platform.install(pluginId)
    }

    suspend fun update(pluginId: String): ClawBotPluginState {
        OfficialClawBotPluginProviders.refreshCatalog(applicationContext, force = true)
        return platform.update(pluginId)
    }

    suspend fun setEnabled(pluginId: String, enabled: Boolean): ClawBotPluginState {
        return platform.setEnabled(pluginId, enabled)
    }

    suspend fun uninstall(pluginId: String) = platform.uninstall(pluginId)

    suspend fun openSession(): ClawBotPluginSession {
        val pluginSession = platform.openSession()
        val discoveryHandler = PluginDiscoveryToolHandler(applicationContext, ::list)
        return ClawBotPluginSession(
            toolDefinitions =
                PluginDiscoveryToolHandler.definitions() + pluginSession.toolDefinitions,
            toolHandlers = listOf(discoveryHandler) + pluginSession.toolHandlers,
        )
    }

    suspend fun listToolDefinitions(): List<ClawBotPluginToolDefinition> =
        PluginDiscoveryToolHandler.definitions() + platform.listToolDefinitions()

    suspend fun listActions(): List<ClawBotPluginActionDefinition> {
        return platform.listActionDefinitions()
    }

    suspend fun invokeAction(
        pluginId: String,
        actionId: String,
        args: JsonObject,
    ): JsonObject {
        val session = platform.openActionSession(pluginId)
        return try {
            val definition = session.actionDefinitions.singleOrNull { definition ->
                definition.ownerPluginId == pluginId && definition.id == actionId
            } ?: throw IllegalArgumentException(
                "Unknown enabled plugin action: $pluginId/$actionId"
            )
            val handler = session.actionHandlers.singleOrNull { it.canHandle(definition.id) }
                ?: error("Plugin action has no handler: $pluginId/$actionId")
            handler.execute(definition.id, args)
        } finally {
            session.closeSuspending()
        }
    }

    companion object {
        @Volatile
        private var instance: ClawBotPluginHost? = null

        fun get(context: Context): ClawBotPluginHost {
            return instance ?: synchronized(this) {
                instance ?: ClawBotPluginHost(context).also { instance = it }
            }
        }
    }
}
