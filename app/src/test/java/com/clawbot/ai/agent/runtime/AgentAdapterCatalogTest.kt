package com.clawbot.ai.agent.runtime

import com.clawbot.ai.baselib.llm.ProviderModelOption
import com.google.gson.JsonParser
import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** Exercise the actual shipped catalog, so a new profile cannot bypass mapping coverage. */
class AgentAdapterCatalogTest {
    @Test
    fun shippedCatalogUsesCanonicalEnglishAcrossCompatibilityLocales() {
        val source = File("src/main/assets/acp/agents.json").readText()
        val assetReader = { path: String -> File("src/main/assets/$path").readText() }
        val english = AcpAgentCatalog.parse(source, isEnglishLocale = true, assetReader = assetReader)
        val compatibility = AcpAgentCatalog.parse(source, isEnglishLocale = false, assetReader = assetReader)

        assertEquals(english, compatibility)
        val clawbot = requireNotNull(english.definition("clawbot-acp"))
        assertEquals("ClawBot", clawbot.name)
        assertEquals(
            "ClawBot's built-in capabilities through the official ACP Agent interface",
            clawbot.description,
        )
        val na = requireNotNull(english.definition("na-cloud"))
        assertEquals("Na", na.name)
        assertEquals(
            "Cloud personal assistant with its own models, long-term memory, and tasks",
            na.description,
        )
        assertEquals(compatibility.officialIds, english.officialIds)
        assertEquals(compatibility.retiredAgentIds, english.retiredAgentIds)
    }

    @Test
    fun everyShippedHarnessHasAnExplicitConfigurationOwner() {
        val evidenceDirectory = File("build/reports/harness-adapters")
        evidenceDirectory.mkdirs()
        // This owner publishes a complete snapshot. Retired adapters must not
        // survive in old reports consumed by the installed-Harness verifiers.
        evidenceDirectory.listFiles { file -> file.isFile && file.extension == "json" }
            .orEmpty().forEach { file ->
                check(file.delete()) { "Unable to remove stale adapter report: ${file.name}" }
            }
        val profiles = AcpAgentCatalog.parse(File("src/main/assets/acp/agents.json").readText()) {
            File("src/main/assets/$it").readText()
        }.agents
        assertEquals(8, profiles.size)
        for (profile in profiles) {
            val runtime = requireNotNull(AcpAgentProfileStore.officialRuntime(profile))
            val adapter = runtime.harnessAdapter
            if (profile.id == AcpAgentProfileStore.CLAWBOT_AGENT_ID || profile.id == NA_AGENT_ID) {
                // Embedded agents own configuration in-process (ClawBot) or in the cloud (Na).
                assertTrue(profile.id, runtime.embedded)
                assertNull(profile.id, adapter.configAdapterId)
                assertEquals(
                    profile.id,
                    profile.id == AcpAgentProfileStore.CLAWBOT_AGENT_ID,
                    runtime.usesSharedProvider,
                )
                continue
            }
            assertNotNull(profile.id, adapter.configAdapterId)
            if (profile.id == ANTIGRAVITY_AGENT_ID) {
                assertFalse(profile.id, runtime.embedded)
                assertFalse(profile.id, runtime.usesSharedProvider)
                assertEquals("antigravity", adapter.configAdapterId)
                val mapping = AgentConfigAdapterRegistry.map(
                    AgentProviderMappingInput(
                        agentId = profile.id,
                        provider = null,
                        model = null,
                        harnessAdapter = adapter,
                    ),
                )
                assertEquals(ANTIGRAVITY_GEMINI_HOME, mapping.environment["GEMINI_HOME"])
                assertEquals("1", mapping.environment["AGY_ACP_FORCE_FILE_STORAGE"])
                assertEquals(ANTIGRAVITY_SETTINGS_JSON_PATH, mapping.launchConfigPath)
                continue
            }
            for ((protocol, wire) in listOf(
                "openai_compatible" to "chat_completions",
                "openai_compatible" to "responses",
                "anthropic" to "chat_completions",
            )) {
                val input = AgentProviderMappingInput(
                    agentId = profile.id, harnessAdapter = adapter,
                    provider = AgentProviderCredentials("https://fixture.invalid/v1", "fixture-key",
                        protocolType = protocol, wireApi = wire), model = "org/test-model",
                )
                // Claude selects the Anthropic wire itself; a shared gateway
                // may expose it even when its saved default is OpenAI-compatible.
                val incompatible = adapter.configAdapterId == "codex" && protocol == "anthropic"
                if (incompatible) {
                    val failure = runCatching { AgentConfigAdapterRegistry.map(input) }.exceptionOrNull()
                    assertTrue("${profile.id}/$protocol must reject incompatible configuration", failure is IllegalArgumentException)
                    continue
                }
                val mapping = AgentConfigAdapterRegistry.map(input)
                val catalog = listOf(ProviderModelOption(id = "org/test-model"), ProviderModelOption(id = "org/second-model"))
                val files = AgentConfigAdapterRegistry.launchConfigWrites(input, mapping, catalog, "{}")
                val refreshFiles = AgentConfigAdapterRegistry.launchConfigWrites(input, mapping,
                    catalog + ProviderModelOption(id = "org/new-model"), "{}")
                val evidence = File(evidenceDirectory, "${adapter.configAdapterId}-$protocol-$wire.json")
                evidence.writeText(com.google.gson.Gson().toJson(mapOf(
                    "harness" to adapter.configAdapterId, "protocol" to protocol, "wire" to wire,
                    "environment" to mapping.environment, "files" to files, "refreshFiles" to refreshFiles,
                    "clientCapabilityMeta" to com.google.gson.Gson().fromJson(
                        input.harnessAdapter.clientCapabilityMeta(kotlinx.serialization.json.buildJsonObject {}).toString(),
                        Map::class.java,
                    ),
                )))
                assertTrue("${profile.id} dropped selected model",
                    mapping.environment.values.any { it == "org/test-model" } ||
                        files.any { it.content.contains("org/test-model") })
                when (adapter.configAdapterId) {
                    "open-code" -> {
                        val sdk = JsonParser.parseString(files.single().content).asJsonObject
                            .getAsJsonObject("providers").getAsJsonObject("clawbot")["package"].asString
                        assertEquals(when {
                            protocol == "anthropic" -> "@opencode/ai/providers/anthropic-compatible"
                            wire == "responses" -> "@opencode/ai/providers/openai-compatible/responses"
                            else -> "@opencode/ai/providers/openai-compatible"
                        }, sdk)
                    }
                    "kimi-code" -> {
                        val type = when {
                            protocol == "anthropic" -> "anthropic"
                            wire == "responses" -> "openai_responses"
                            else -> "openai"
                        }
                        assertTrue(files.single().content.contains("type = \"$type\""))
                        assertFalse(mapping.environment.containsKey("KIMI_MODEL_NAME"))
                    }
                    "claude-code" -> assertEquals("fixture-key", mapping.environment["ANTHROPIC_API_KEY"])
                    "codex" -> assertEquals("responses", mapping.codexWireApi)
                    "pi" -> assertTrue(files.single().content.contains(when {
                        protocol == "anthropic" -> "anthropic-messages"
                        wire == "responses" -> "openai-responses"
                        else -> "openai-completions"
                    }))
                    else -> fail("Add assertions for new adapter ${adapter.configAdapterId}")
                }
            }
        }
    }

    @Test
    fun unknownAdapterFailsClearlyInsteadOfLaunchingWithEmptyConfiguration() {
        val adapter = object : AcpHarnessAdapter { override val configAdapterId = "missing-adapter" }
        val failure = runCatching {
            AgentConfigAdapterRegistry.map(AgentProviderMappingInput("custom", null, null, adapter))
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertTrue(failure!!.message!!.contains("missing-adapter"))
        assertEquals(emptyMap<String, String>(), AgentConfigAdapterRegistry.map(
            AgentProviderMappingInput("custom", null, null, AcpHarnessAdapters.standard)).environment)
    }
}
