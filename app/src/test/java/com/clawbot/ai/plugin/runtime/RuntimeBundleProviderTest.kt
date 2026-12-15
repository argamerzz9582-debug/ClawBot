package com.clawbot.ai.plugin.runtime

import com.clawbot.ai.plugin.ClawBotPlugin
import com.clawbot.ai.plugin.ClawBotPluginDescriptor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RuntimeBundleProviderTest {
    @Test
    fun `provider delegates lifecycle through one runtime adapter`() = runBlocking {
        val plugin = object : ClawBotPlugin {}
        val adapter = RecordingAdapter(plugin)
        val definition = RuntimeBundleDefinition(
            descriptor = ClawBotPluginDescriptor(
                id = "com.clawbot.test-runtime",
                name = "Test Runtime",
                version = "1.0.0",
                description = "test",
                publisher = "ClawBot",
            ),
            adapterId = "test",
            runtimeSkill = RuntimeSkillSpec(
                componentId = "com.clawbot.test-runtime",
                componentVersion = "1.0.0",
                id = "test-runtime",
                packagedAssetPath = "plugins/test-runtime",
            ),
        )
        val provider = RuntimeBundleProvider(definition, adapter)

        provider.install()
        provider.update()
        assertSame(plugin, provider.create())
        provider.uninstall()

        assertEquals(
            listOf(
                "prepare:INSTALL",
                "prepare:UPDATE",
                "open",
                "remove",
            ),
            adapter.calls,
        )
    }

    private class RecordingAdapter(
        private val plugin: ClawBotPlugin,
    ) : RuntimeBundleAdapter {
        val calls = mutableListOf<String>()

        override suspend fun prepare(mode: RuntimeBundlePrepareMode) {
            calls += "prepare:$mode"
        }

        override suspend fun remove() {
            calls += "remove"
        }

        override fun open(): ClawBotPlugin {
            calls += "open"
            return plugin
        }
    }
}
