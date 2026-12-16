package com.clawbot.ai.plugin.official

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClawBotLinkAgentToolsTest {
    @Test
    fun `plugin exposes generic collaboration primitives`() {
        val definitions = ClawBotLinkAgentTools.definitions()

        assertEquals(ClawBotLinkAgentTools.TOOL_NAMES, definitions.mapTo(linkedSetOf()) { it.name })
        assertEquals(3, definitions.size)
        assertTrue(
            definitions.first { it.name == ClawBotLinkAgentTools.DEVICES }
                .description.contains("battery"),
        )
        val controlTool = definitions.first {
            it.name == ClawBotLinkAgentTools.CONTROL
        }
        assertTrue(controlTool.parameters["required"].toString().contains("action"))
        assertTrue(controlTool.parameters.toString().contains("input"))
        val eventTool = definitions.first { it.name == ClawBotLinkAgentTools.EVENTS }
        assertTrue(eventTool.parameters.toString().contains("subscribe"))
        assertTrue(eventTool.parameters.toString().contains("stop"))
    }
}
