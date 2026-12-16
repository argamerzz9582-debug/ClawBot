package com.clawbot.ai.vlm

import com.clawbot.ai.baselib.llm.OfficialVlmOperationConfig
import com.clawbot.ai.baselib.llm.OpenAiWireApi

object BundledVlmOperationConfig {
    internal fun create(
        apiBase: String,
        model: String,
    ): OfficialVlmOperationConfig? {
        return OfficialVlmOperationConfig(
            enabled = true,
            apiBase = apiBase,
            model = model,
            wireApi = OpenAiWireApi.CHAT_COMPLETIONS,
        ).takeIf(OfficialVlmOperationConfig::isConfigured)
    }
}
