package com.clawbot.ai.plugin.official

import android.content.Context
import com.clawbot.ai.BuildConfig
import com.clawbot.ai.plugin.ClawBotPluginProviderRegistry
import com.clawbot.ai.plugin.runtime.RuntimeBundleAdapterRegistry
import com.clawbot.ai.plugin.runtime.RemoteRuntimeBundleCatalogStore
import com.clawbot.ai.plugin.official.agentweb.AgentWebPluginProvider
import com.clawbot.ai.plugin.sandbox.SandboxPluginPool
import com.clawbot.ai.plugin.sandbox.SandboxRuntimeBundleAdapter
import java.util.concurrent.atomic.AtomicBoolean

object OfficialClawBotPluginProviders {
    private val registered = AtomicBoolean(false)
    private val remoteCatalog = RemoteRuntimeBundleCatalogStore()

    fun register() {
        if (!registered.compareAndSet(false, true)) return
        ClawBotPluginProviderRegistry.register(AgentWebPluginProvider.ID) { context ->
            AgentWebPluginProvider(context)
        }
        RuntimeBundleAdapterRegistry.register(ClawBotVlmLiteProvider.ADAPTER_ID) { context, definition ->
            ClawBotVlmLiteProvider(context, definition)
        }
        RuntimeBundleAdapterRegistry.register(ClawBotLinkAgentProvider.ADAPTER_ID) { context, definition ->
            ClawBotLinkAgentProvider(context, definition)
        }
        RuntimeBundleAdapterRegistry.register(SandboxRuntimeBundleAdapter.ADAPTER_ID) { context, definition ->
            SandboxRuntimeBundleAdapter(context, definition)
        }
        ClawBotPluginProviderRegistry.registerSource(RUNTIME_BUNDLE_SOURCE) { context ->
            RuntimeBundleAdapterRegistry.createProviders(
                context = context,
                catalog = remoteCatalog.current(context, BuildConfig.CLAWBOT_PROFILE),
            )
        }
        ClawBotPluginProviderRegistry.registerSource(SANDBOX_USER_POOL_SOURCE) { context ->
            SandboxPluginPool(context).createProviders()
        }
    }

    suspend fun refreshCatalog(context: Context, force: Boolean = false) {
        remoteCatalog.refresh(
            context = context.applicationContext,
            profile = BuildConfig.CLAWBOT_PROFILE,
            force = force,
        )
    }

    private const val RUNTIME_BUNDLE_SOURCE = "official-runtime-bundles"
    private const val SANDBOX_USER_POOL_SOURCE = "sandbox-user-plugin-pool"
}
