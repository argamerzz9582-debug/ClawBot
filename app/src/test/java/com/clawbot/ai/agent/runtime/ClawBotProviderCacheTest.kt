package com.clawbot.ai.agent.runtime

import com.clawbot.ai.baselib.llm.ModelProviderProfile
import com.clawbot.ai.baselib.llm.ProviderModelOption
import com.clawbot.ai.baselib.llm.SceneModelBindingEntry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClawBotProviderCacheTest {
    private val binding = SceneModelBindingEntry(
        sceneId = "scene.dispatch.model",
        providerProfileId = "provider-1",
        modelId = "model-1",
    )

    @Test
    fun `cached models are invalidated when provider credentials change`() {
        val originalProfile = providerProfile(revision = 1L, apiKey = "old-key")
        val cached = requireNotNull(buildClawBotModelsFromBinding(binding)).copy(
            providerProfile = originalProfile,
        )

        assertTrue(canReuseClawBotModels(binding, originalProfile, cached))
        assertFalse(
            canReuseClawBotModels(
                binding = binding,
                profile = providerProfile(revision = 2L, apiKey = "new-key"),
                cached = cached,
            )
        )
    }

    @Test
    fun `keyless local provider remains a usable ACP binding`() {
        val profile = providerProfile(revision = 1L, apiKey = "")

        assertTrue(hasUsableSharedProviderBinding(binding, profile))
    }

    @Test
    fun `provider catalog is retained after the bound model`() {
        val models = requireNotNull(
            buildClawBotModelsFromBinding(
                binding,
                catalog = listOf(
                    ProviderModelOption(id = "model-1", displayName = "Primary"),
                    ProviderModelOption(id = "model-2", displayName = "Alternative"),
                ),
            )
        )

        assertTrue(models.available.map { it.modelId.value } == listOf("model-1", "model-2"))
        assertTrue(models.available[1].name == "Alternative")
    }

    private fun providerProfile(revision: Long, apiKey: String) = ModelProviderProfile(
        id = "provider-1",
        name = "Provider",
        baseUrl = "https://gateway.example/v1",
        apiKey = apiKey,
        revision = revision,
    )
}
