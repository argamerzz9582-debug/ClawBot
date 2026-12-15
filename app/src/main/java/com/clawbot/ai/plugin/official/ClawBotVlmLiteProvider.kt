package com.clawbot.ai.plugin.official

import android.content.Context
import com.clawbot.ai.BuildConfig
import com.clawbot.ai.flow.ClawBotFlowAppPlatform
import com.clawbot.ai.flow.ClawBotFlow
import com.clawbot.ai.flow.ClawBotFlowPluginRuntime
import com.clawbot.ai.flow.ClawBotFlowRuntimeProvider
import com.clawbot.ai.plugin.ClawBotPlugin
import com.clawbot.ai.plugin.ClawBotPluginContribution
import com.clawbot.ai.plugin.ClawBotPluginToolGroup
import com.clawbot.ai.plugin.runtime.RuntimeBundleAdapter
import com.clawbot.ai.plugin.runtime.RuntimeBundleDefinition
import com.clawbot.ai.plugin.runtime.RuntimeBundlePrepareMode
import com.clawbot.ai.plugin.runtime.RuntimeSkillBundleManager

class ClawBotVlmLiteProvider(
    context: Context,
    definition: RuntimeBundleDefinition,
) : RuntimeBundleAdapter {
    private val appContext = context.applicationContext
    private val runtimeProvider = ClawBotFlowRuntimeProvider()
    private val platform = ClawBotFlowAppPlatform(
        RuntimeSkillBundleManager(
            context = appContext,
            spec = definition.runtimeSkill,
            allowPackagedFallback = BuildConfig.ALLOW_PACKAGED_PLUGIN_FALLBACK,
            preferPackagedFallback = BuildConfig.PREFER_PACKAGED_CLAWBOT_FLOW_RUNTIME,
        )
    )

    override suspend fun prepare(mode: RuntimeBundlePrepareMode) {
        ClawBotFlowPluginRuntime.install(platform, runtimeProvider)
        when (mode) {
            RuntimeBundlePrepareMode.INSTALL -> runtimeProvider.install(appContext, platform)
            RuntimeBundlePrepareMode.UPDATE -> {
                // The component directory is replaced atomically, but the
                // resident Python bridge is a long-lived process.  Stop it
                // before switching the runtime files so an update cannot
                // continue executing modules/checkpoints from the previous
                // ClawBotFlow/OmniTransfer bundle.
                ClawBotFlow.shutdown()
                runtimeProvider.update(appContext, platform)
            }
        }
    }

    override suspend fun remove() {
        ClawBotFlowPluginRuntime.uninstall()
        runtimeProvider.reclaim(appContext, platform)
    }

    override fun open(): ClawBotPlugin {
        ClawBotFlowPluginRuntime.install(platform, runtimeProvider)
        return object : ClawBotPlugin {
            override fun contribution(): ClawBotPluginContribution =
                ClawBotPluginContribution(
                    toolGroups = listOf(
                        ClawBotPluginToolGroup(
                            definitions = ClawBotFlowManagementTools.definitions(),
                            handlerFactory = { ClawBotFlowManagementToolHandler(appContext) },
                        ),
                    )
                )

            override suspend fun onEnable() {
                ClawBotFlowPluginRuntime.enable(appContext)
                // MCP is started lazily by the official ACP adapter or by the
                // local-service settings page.  Starting a Ktor socket while
                // the application is restoring plugins can race a previous
                // process and take down the whole Android process on bind
                // failure.
            }

            override suspend fun onDisable() {
                ClawBotFlowPluginRuntime.disable()
            }
        }
    }

    companion object {
        const val ID = "com.clawbot.ai.flow"
        const val ADAPTER_ID = "clawbot_flow_android_gui"
    }
}
