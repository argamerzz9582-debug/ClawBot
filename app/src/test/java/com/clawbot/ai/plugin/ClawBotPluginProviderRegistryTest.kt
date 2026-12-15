package com.clawbot.ai.plugin

import android.content.ContextWrapper
import org.junit.Assert.assertSame
import org.junit.Test

class ClawBotPluginProviderRegistryTest {
    @Test
    fun `provider sources contribute manifest discovered plugins`() {
        val provider = object : ClawBotPluginProvider {
            override val descriptor = ClawBotPluginDescriptor(
                id = "com.clawbot.registry-test",
                name = "Registry Test",
                version = "1.0.0",
                description = "test",
                publisher = "ClawBot",
            )

            override fun create(): ClawBotPlugin = object : ClawBotPlugin {}
        }
        ClawBotPluginProviderRegistry.registerSource("registry-test-source") {
            listOf(provider)
        }

        val discovered = ClawBotPluginProviderRegistry.createProviders(TestContext)

        assertSame(
            provider,
            discovered.single { it.descriptor.id == provider.descriptor.id },
        )
    }

    private object TestContext : ContextWrapper(null)
}
