package com.clawbot.ai.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistsCoreManagerAgentFinalizationTest {
    @Test
    fun `keeps streamed assistant text when agent errors after visible output`() {
        val resolution = resolveAgentFinalErrorResolution(
            streamed = "\u5df2\u751f\u6210\u6b63\u6587😀",
            error = "Agent execution failed: length=140; regionStart=0; bytePairLength=138",
            localizedFallback = "I could not generate a reply. Please try again."
        )

        assertEquals("\u5df2\u751f\u6210\u6b63\u6587😀", resolution.text)
        assertFalse(resolution.persistAsError)
    }

    @Test
    fun `falls back to error details when no assistant text was streamed`() {
        val resolution = resolveAgentFinalErrorResolution(
            streamed = "",
            error = "Agent execution failed: length=140; regionStart=0; bytePairLength=138",
            localizedFallback = "I could not generate a reply. Please try again."
        )

        assertEquals(
            "Agent execution failed: length=140; regionStart=0; bytePairLength=138",
            resolution.text
        )
        assertTrue(resolution.persistAsError)
    }

    @Test
    fun `uses localized fallback when streamed text and error details are blank`() {
        val resolution = resolveAgentFinalErrorResolution(
            streamed = "",
            error = "",
            localizedFallback = "I could not generate a reply. Please try again."
        )

        assertEquals("I could not generate a reply. Please try again.", resolution.text)
        assertTrue(resolution.persistAsError)
    }

}
