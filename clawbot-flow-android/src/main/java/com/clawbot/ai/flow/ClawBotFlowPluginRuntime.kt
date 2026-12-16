package com.clawbot.ai.flow

import android.content.Context

object ClawBotFlowPluginRuntime {
    private val shared = ClawBotFlowPluginRuntimeController(DefaultClawBotFlowPluginBackend)

    fun install(
        platform: ClawBotFlowPlatform,
        runtimeProvider: ClawBotFlowRuntimeProvider = ClawBotFlowRuntimeProvider(),
    ) = shared.install(platform, runtimeProvider)

    suspend fun enable(context: Context) = shared.enable(context)

    suspend fun disable() = shared.disable()

    suspend fun uninstall() = shared.uninstall()

    fun isEnabled(): Boolean = shared.isEnabled()
}

internal class ClawBotFlowPluginRuntimeController(
    private val backend: ClawBotFlowPluginBackend,
) {
    @Volatile
    private var installed = false

    @Volatile
    private var enabled = false

    fun install(
        platform: ClawBotFlowPlatform,
        runtimeProvider: ClawBotFlowRuntimeProvider,
    ) {
        backend.configure(platform, runtimeProvider)
        installed = true
        enabled = false
    }

    suspend fun enable(context: Context) {
        check(installed) { "clawbot_flow_plugin_not_installed" }
        if (enabled) return
        backend.prepareAndStart(context)
        enabled = true
    }

    suspend fun disable() {
        if (!installed) return
        enabled = false
        backend.shutdown()
    }

    suspend fun uninstall() {
        disable()
        installed = false
    }

    fun isEnabled(): Boolean = installed && enabled
}

internal interface ClawBotFlowPluginBackend {
    fun configure(
        platform: ClawBotFlowPlatform,
        runtimeProvider: ClawBotFlowRuntimeProvider,
    )

    suspend fun prepareAndStart(context: Context)

    suspend fun shutdown()
}

private object DefaultClawBotFlowPluginBackend : ClawBotFlowPluginBackend {
    override fun configure(
        platform: ClawBotFlowPlatform,
        runtimeProvider: ClawBotFlowRuntimeProvider,
    ) = ClawBotFlow.configure(platform, runtimeProvider)

    override suspend fun prepareAndStart(context: Context) {
        // Plugin registration must not probe or repair Python.  The plugin is
        // installed and its ACP tool definitions are available immediately;
        // ClawBotFlow.callTool awaits the resident runtime only when a tool is
        // actually selected.  This keeps ordinary chat independent from
        // numpy/APKINDEX/network work during application startup.
    }

    override suspend fun shutdown() = ClawBotFlow.shutdown()
}
