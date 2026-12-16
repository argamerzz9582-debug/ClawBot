package com.clawbot.ai.plugin.official

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClawBotFlowManagementToolsTest {
    @Test
    fun `plugin exposes the complete Function and RunLog management surface`() {
        val definitions = ClawBotFlowManagementTools.definitions()

        assertEquals(ClawBotFlowManagementTools.TOOL_NAMES, definitions.mapTo(linkedSetOf()) { it.name })
        assertEquals(ClawBotFlowManagementTools.TOOL_NAMES.size, definitions.size)
        definitions.forEach { definition ->
            assertFalse(definition.description.isBlank())
            assertEquals("object", definition.parameters["type"]?.toString()?.trim('"'))
        }
    }

    @Test
    fun `enhancement uses the official save function contract`() {
        val names = ClawBotFlowManagementTools.definitions().map { it.name }
        assertFalse(names.contains("create_function"))
        assertFalse(names.contains("update_function"))

        val save = ClawBotFlowManagementTools.definitions()
            .first { it.name == ClawBotFlowManagementTools.SAVE_FUNCTION }
        val properties = save.parameters["properties"].toString()
        assertTrue(properties.contains("functions"))
        assertTrue(properties.contains("enhance"))
        assertTrue(properties.contains("instruction"))
        assertFalse(properties.contains("agent_visible"))
    }
}
