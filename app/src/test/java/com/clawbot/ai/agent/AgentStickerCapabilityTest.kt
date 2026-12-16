package com.clawbot.ai.agent

import com.clawbot.ai.baselib.i18n.PromptLocale
import com.clawbot.ai.agent.runtime.toolResultAcpPayload
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentStickerCapabilityTest {
    @Test
    fun `sticker search is exposed with only a bounded keyword and optional format in both locales`() {
        for (locale in listOf(PromptLocale.ZH_CN, PromptLocale.EN_US)) {
            val definitions = AgentToolDefinitions.staticTools(locale)
            val definition = definitions.single {
                (it["function"] as JsonObject)["name"]?.jsonPrimitive?.content == "sticker_search"
            }
            val function = definition["function"] as JsonObject
            val parameters = function["parameters"] as JsonObject
            val properties = parameters["properties"] as JsonObject
            val keyword = properties["keyword"] as JsonObject
            val format = properties["format"] as JsonObject

            assertEquals(setOf("keyword", "format"), properties.keys)
            assertEquals(listOf("keyword"), (parameters["required"] as JsonArray).map { it.jsonPrimitive.content })
            assertEquals(false, parameters["additionalProperties"]?.jsonPrimitive?.booleanOrNull)
            assertEquals("string", keyword["type"]?.jsonPrimitive?.content)
            assertEquals(1, keyword["minLength"]?.jsonPrimitive?.intOrNull)
            assertEquals(24, keyword["maxLength"]?.jsonPrimitive?.intOrNull)
            assertEquals("auto", format["default"]?.jsonPrimitive?.content)
            assertEquals(listOf("auto", "static", "gif"), (format["enum"] as JsonArray).map { it.jsonPrimitive.content })
            assertFalse(function.containsKey("postToolRule"))
            assertTrue(AgentConversationModePolicy.filterToolDefinitionsForConversationMode(definitions, "chat_only").isEmpty())

            assertEquals("Find Chat Sticker", function["displayName"]?.jsonPrimitive?.content)
            assertTrue(function["description"]!!.jsonPrimitive.content.contains("has not been sent"))
            assertTrue(keyword["description"]!!.jsonPrimitive.content.contains("private information"))
        }
        assertTrue("sticker_search" in AgentToolDefinitions.reservedToolNames())
    }

    @Test
    fun `sticker image marker survives official ACP artifact projection without image bytes`() {
        val artifact = stickerArtifact()
        val markdown = "![\u5f00\u5fc3](clawbot://workspace/stickers/happy.gif \"sticker\")"
        assertEquals(markdown, artifact.renderMarkdown)
        assertEquals(markdown, artifact.toPayload()["renderMarkdown"])

        val result = ToolExecutionResult.ContextResult(
            toolName = "sticker_search",
            summaryText = "Found a sticker",
            previewJson = "{\"keyword\":\"\u5f00\u5fc3\"}",
            rawResultJson = "{\"keyword\":\"\u5f00\u5fc3\"}",
            artifacts = listOf(artifact),
        )
        val payload = toolResultAcpPayload(result)
        val projected = (payload["artifacts"] as JsonArray).single() as JsonObject
        assertEquals(markdown, projected["renderMarkdown"]?.jsonPrimitive?.content)
        assertEquals("image/gif", projected["mimeType"]?.jsonPrimitive?.content)
        assertEquals(artifact.id, projected["id"]?.jsonPrimitive?.content)
        assertFalse(payload.toString().contains("base64"))
    }

    @Test
    fun `sticker marker does not change ordinary images or non image artifacts`() {
        val artifact = stickerArtifact()
        assertEquals(
            "![\u5f00\u5fc3](clawbot://workspace/stickers/happy.gif)",
            artifact.copy(sourceTool = "image_generate").renderMarkdown,
        )
        assertEquals(
            "[\u5f00\u5fc3](clawbot://workspace/stickers/happy.gif)",
            artifact.copy(previewKind = "link", mimeType = "text/plain").renderMarkdown,
        )
        assertEquals(
            "![\u5f00\u5fc3\\[\u9f13\u638c\\]](clawbot://workspace/stickers/happy.gif \"sticker\")",
            artifact.copy(title = "\u5f00\u5fc3[\u9f13\u638c]").renderMarkdown,
        )
    }

    @Test
    fun `both prompt locales share English privacy and fallback guidance`() {
        val chinese = prompt(PromptLocale.ZH_CN)
        val english = prompt(PromptLocale.EN_US)
        assertEquals(english, chinese)
        for (text in listOf(chinese, english)) {
            assertTrue(text.contains("Proactively consider"))
            assertTrue(text.contains("at most one sticker per turn"))
            assertTrue(text.contains("previous assistant reply contained a sticker"))
            assertTrue(text.contains("Do not impose a fixed quota, random probability"))
            assertTrue(text.contains("take priority over these default frequency suggestions"))
            assertTrue(text.contains("serious discussions, emergencies, grief, or work deliverables"))
            assertTrue(text.contains("never user messages, names, contact details, or other private information"))
            assertTrue(text.contains("Do not loop searches or retries"))
            assertTrue(text.contains("artifact.renderMarkdown"))
            assertTrue(text.contains("only metadata is available"))
            assertTrue(text.contains("Keep your AI identity"))
            assertTrue(text.contains("USER_SOUL_PREFERENCE"))
        }
    }

    private fun stickerArtifact() = ArtifactRef(
        id = "happy-sticker",
        uri = "clawbot://workspace/stickers/happy.gif",
        title = "\u5f00\u5fc3",
        mimeType = "image/gif",
        size = 1024,
        sourceTool = "sticker_search",
        workspacePath = "/workspace/stickers/happy.gif",
        androidPath = "/data/user/0/test/workspace/stickers/happy.gif",
        previewKind = "image",
    )

    private fun prompt(locale: PromptLocale): String = AgentSystemPrompt.build(
        workspace = AgentWorkspaceDescriptor(
            id = "sticker-conversation",
            rootPath = "/workspace",
            androidRootPath = "/data/user/0/test/workspace",
            uriRoot = "clawbot://workspace",
            currentCwd = "/workspace",
            androidCurrentCwd = "/data/user/0/test/workspace",
            shellRootPath = "/workspace",
            retentionPolicy = "shared_root",
        ),
        installedSkills = emptyList(),
        skillsRootShellPath = "/workspace/.clawbot/skills",
        skillsRootAndroidPath = "/data/user/0/test/workspace/.clawbot/skills",
        resolvedSkills = emptyList(),
        memoryContext = WorkspaceMemoryPromptContext(
            soul = "USER_SOUL_PREFERENCE",
            longTermMemory = "",
            todayShortMemory = "",
        ),
        locale = locale,
    )
}
