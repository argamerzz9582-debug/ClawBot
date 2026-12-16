package com.clawbot.ai.agent

import com.clawbot.ai.baselib.i18n.PromptLocale
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentToolDefinitionsSubagentTest {

    @Test
    fun `subagent schema makes delegation explicit and profile guidance optional`() {
        val function = subagentFunction(PromptLocale.ZH_CN)
        assertEquals(function, subagentFunction(PromptLocale.EN_US))
        val parameters = function["parameters"] as JsonObject
        val properties = parameters["properties"] as JsonObject
        val tasks = properties["tasks"] as JsonObject
        val item = tasks["items"] as JsonObject
        val itemProperties = item["properties"] as JsonObject
        val profile = itemProperties["profileId"] as JsonObject
        val defaultProfile = properties["defaultProfileId"] as JsonObject
        val profileIds = (profile["enum"] as JsonArray).map {
            it.jsonPrimitive.contentOrNull
        }

        assertEquals("object", item["type"]?.jsonPrimitive?.contentOrNull)
        assertEquals(listOf("instruction"), (item["required"] as JsonArray).map {
            it.jsonPrimitive.contentOrNull
        })
        assertEquals(
            listOf("general", "explorer", "memory-curator", "planner"),
            profileIds
        )
        assertEquals(profile["enum"], defaultProfile["enum"])
        assertTrue(
            function["description"]?.jsonPrimitive?.contentOrNull
                ?.contains("isolated subagents") == true
        )
        assertTrue(
            function["description"]?.jsonPrimitive?.contentOrNull
                ?.contains("materially saves time") == true
        )
        assertTrue(
            profile["description"]?.jsonPrimitive?.contentOrNull
                ?.contains("planner creates plans without executing tools") == true
        )
    }

    @Test
    fun `english subagent schema explains delegation boundaries`() {
        val function = subagentFunction(PromptLocale.EN_US)
        val parameters = function["parameters"] as JsonObject
        val properties = parameters["properties"] as JsonObject
        val tasks = properties["tasks"] as JsonObject
        val item = tasks["items"] as JsonObject
        val itemProperties = item["properties"] as JsonObject
        val instruction = itemProperties["instruction"] as JsonObject
        val profile = itemProperties["profileId"] as JsonObject

        assertTrue(
            function["description"]?.jsonPrimitive?.contentOrNull
                ?.contains("isolated subagents") == true
        )
        assertTrue(
            instruction["description"]?.jsonPrimitive?.contentOrNull
                ?.contains("self-contained") == true
        )
        assertTrue(
            profile["description"]?.jsonPrimitive?.contentOrNull
                ?.contains("planner creates plans without executing tools") == true
        )
    }

    private fun subagentFunction(locale: PromptLocale): JsonObject {
        val definition = AgentToolDefinitions.subagentTools(locale).single()
        return definition["function"] as JsonObject
    }
}
