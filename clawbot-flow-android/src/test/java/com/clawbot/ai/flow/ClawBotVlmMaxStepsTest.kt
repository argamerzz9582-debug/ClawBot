package com.clawbot.ai.flow

import org.junit.Assert.assertEquals
import org.junit.Test

class ClawBotVlmMaxStepsTest {
    @Test
    fun `VLM does not inject a host step limit by default`() {
        val request = ClawBotVlmPlugin.Request(goal = "open settings")

        assertEquals(null, request.maxSteps)
        assertEquals(false, request.runGuiArguments().containsKey("max_steps"))
    }
}
