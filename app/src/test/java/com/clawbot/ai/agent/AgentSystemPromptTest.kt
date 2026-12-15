package com.clawbot.ai.agent

import com.clawbot.ai.baselib.i18n.PromptLocale
import com.rk.terminal.runtime.TerminalDistribution
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class AgentSystemPromptTest {
    @Test
    fun buildUsesCanonicalEnglishPromptForChineseCompatibilityLocale() {
        val prompt = AgentSystemPrompt.build(
            workspace = AgentWorkspaceDescriptor(
                id = "conversation-1",
                rootPath = "/workspace",
                androidRootPath = "/data/user/0/com.clawbot.ai/workspace",
                uriRoot = "clawbot://workspace",
                currentCwd = "/workspace/demo",
                androidCurrentCwd = "/data/user/0/com.clawbot.ai/workspace/demo",
                shellRootPath = "/workspace",
                retentionPolicy = "shared_root"
            ),
            installedSkills = emptyList(),
            skillsRootShellPath = "/workspace/.clawbot/skills",
            skillsRootAndroidPath = "/data/user/0/com.clawbot.ai/workspace/.clawbot/skills",
            resolvedSkills = emptyList(),
            memoryContext = null,
            locale = PromptLocale.ZH_CN,
            terminalDistribution = TerminalDistribution.alpine
        )

        assertTrue(prompt.contains(".venv"))
        assertTrue(prompt.contains("uv"))
        assertTrue(prompt.contains("--copies"))
        assertTrue(prompt.contains("Do not use `--break-system-packages`"))
        assertTrue(!prompt.contains("tools_search"))
        assertTrue(prompt.contains("complete capability catalog"))
        assertTrue(prompt.contains("complete schemas for installed capabilities"))
        assertTrue(prompt.contains("workspace files and artifacts"))
        assertTrue(prompt.contains("phone and Android-native operations"))
        assertTrue(prompt.contains("device-native capability"))
        assertTrue(prompt.contains("current request already includes"))
        assertTrue(prompt.contains("Proactively delegate independent research"))
        assertTrue(prompt.contains("complete, self-contained instructions"))
        assertTrue(prompt.contains("only when the user explicitly asks to persist information"))
        assertTrue(prompt.contains("without shortening, deduplicating, or summarizing it"))
        assertTrue(prompt.contains("Personal and device context awareness"))
        assertTrue(prompt.contains("proactively batch relevant read-only personal context calls"))
        assertTrue(prompt.contains("do not mechanically recite or announce"))
        assertTrue(!prompt.contains("keep notes concrete, short, reusable, and non-duplicative"))
        assertTrue(!prompt.contains("Proactively use a listed"))
    }

    @Test
    fun buildCachedSystemPromptContentUsesStandardTextContent() {
        val content = ClawBotAgentExecutor.buildCachedSystemPromptContent("system prompt")
        assertEquals(JsonPrimitive("system prompt"), content)
    }

    @Test
    fun exactTimeIsExposedAsAZeroArgumentTool() {
        val function = AgentToolDefinitions.contextTimeNowTool["function"] as JsonObject
        val parameters = function["parameters"] as JsonObject

        assertEquals("context_time_now", function["name"]?.jsonPrimitive?.content)
        assertEquals("object", parameters["type"]?.jsonPrimitive?.content)
        assertTrue((parameters["properties"] as JsonObject).isEmpty())
    }

    @Test
    fun buildUsesEnglishPromptWhenLocaleIsEnglish() {
        val prompt = AgentSystemPrompt.build(
            workspace = AgentWorkspaceDescriptor(
                id = "conversation-1",
                rootPath = "/workspace",
                androidRootPath = "/data/user/0/com.clawbot.ai/workspace",
                uriRoot = "clawbot://workspace",
                currentCwd = "/workspace/demo",
                androidCurrentCwd = "/data/user/0/com.clawbot.ai/workspace/demo",
                shellRootPath = "/workspace",
                retentionPolicy = "shared_root"
            ),
            installedSkills = emptyList(),
            skillsRootShellPath = "/workspace/.clawbot/skills",
            skillsRootAndroidPath = "/data/user/0/com.clawbot.ai/workspace/.clawbot/skills",
            resolvedSkills = emptyList(),
            memoryContext = null,
            locale = PromptLocale.EN_US,
            terminalDistribution = TerminalDistribution.alpine
        )

        assertTrue(prompt.contains("You are an AI Agent operating inside the Alpine environment"))
        assertTrue(prompt.contains("File and artifact rules"))
        assertTrue(prompt.contains("Skills:"))
        assertTrue(!prompt.contains("tools_search"))
        assertTrue(prompt.contains("complete capability catalog"))
        assertTrue(prompt.contains("complete schemas for installed capabilities"))
        assertTrue(prompt.contains("workspace files and artifacts"))
        assertTrue(prompt.contains("phone and Android-native operations"))
        assertTrue(prompt.contains("device-native capability"))
        assertTrue(prompt.contains("Proactively delegate independent research"))
        assertTrue(prompt.contains("complete, self-contained instructions"))
        assertTrue(prompt.contains("only when the user explicitly asks to persist information"))
        assertTrue(prompt.contains("without shortening, deduplicating, or summarizing it"))
        assertTrue(prompt.contains("Personal and device context awareness"))
        assertTrue(prompt.contains("proactively batch relevant read-only personal context calls"))
        assertTrue(prompt.contains("do not mechanically recite or announce"))
        assertTrue(!prompt.contains("keep notes concrete, short, reusable, and non-duplicative"))
        assertTrue(!prompt.contains("Proactively use a listed"))
    }

    @Test
    fun buildUsesOnlySelectedUbuntuNameInModelFacingEnvironmentText() {
        val prompt = AgentSystemPrompt.build(
            workspace = AgentWorkspaceDescriptor(
                id = "conversation-ubuntu",
                rootPath = "/workspace",
                androidRootPath = "/data/user/0/com.clawbot.ai/workspace",
                uriRoot = "clawbot://workspace",
                currentCwd = "/workspace/demo",
                androidCurrentCwd = "/data/user/0/com.clawbot.ai/workspace/demo",
                shellRootPath = "/workspace",
                retentionPolicy = "shared_root"
            ),
            installedSkills = listOf(
                SkillIndexEntry(
                    id = "dynamic-skill",
                    name = "dynamic-skill",
                    description = "Runs in {{CLAWBOT_TERMINAL_DISTRIBUTION}}.",
                    rootPath = "/workspace/.clawbot/skills/dynamic-skill",
                    shellRootPath = "/workspace/.clawbot/skills/dynamic-skill",
                    skillFilePath = "/workspace/.clawbot/skills/dynamic-skill/SKILL.md",
                    shellSkillFilePath = "/workspace/.clawbot/skills/dynamic-skill/SKILL.md",
                    hasScripts = false,
                    hasReferences = false,
                    hasAssets = false,
                    hasEvals = false
                )
            ),
            skillsRootShellPath = "/workspace/.clawbot/skills",
            skillsRootAndroidPath = "/data/user/0/com.clawbot.ai/workspace/.clawbot/skills",
            resolvedSkills = emptyList(),
            memoryContext = null,
            locale = PromptLocale.EN_US,
            terminalDistribution = TerminalDistribution.ubuntu
        )

        assertTrue(prompt.contains("inside the Ubuntu environment"))
        assertTrue(prompt.contains("description=Runs in Ubuntu."))
        assertTrue(!prompt.contains("Alpine"))
        assertTrue(!prompt.contains("{{CLAWBOT_TERMINAL_DISTRIBUTION}}"))
    }

    @Test
    fun buildKeepsCompleteInstalledSkillDescriptionsAndDoesNotRequirePrivateToolTitles() {
        val longDescription = buildString {
            repeat(220) { append(('a'.code + it % 26).toChar()) }
            append(" COMPLETE_SKILL_DESCRIPTION")
        }
        val prompt = AgentSystemPrompt.build(
            workspace = AgentWorkspaceDescriptor(
                id = "conversation-skill-description",
                rootPath = "/workspace",
                androidRootPath = "/data/user/0/com.clawbot.ai/workspace",
                uriRoot = "clawbot://workspace",
                currentCwd = "/workspace",
                androidCurrentCwd = "/data/user/0/com.clawbot.ai/workspace",
                shellRootPath = "/workspace",
                retentionPolicy = "shared_root"
            ),
            installedSkills = listOf(
                SkillIndexEntry(
                    id = "complete-description",
                    name = "complete-description",
                    description = longDescription,
                    rootPath = "/workspace/.clawbot/skills/complete-description",
                    shellRootPath = "/workspace/.clawbot/skills/complete-description",
                    skillFilePath = "/workspace/.clawbot/skills/complete-description/SKILL.md",
                    shellSkillFilePath = "/workspace/.clawbot/skills/complete-description/SKILL.md",
                    hasScripts = false,
                    hasReferences = false,
                    hasAssets = false,
                    hasEvals = false
                )
            ),
            skillsRootShellPath = "/workspace/.clawbot/skills",
            skillsRootAndroidPath = "/data/user/0/com.clawbot.ai/workspace/.clawbot/skills",
            resolvedSkills = emptyList(),
            memoryContext = null,
            locale = PromptLocale.EN_US,
            terminalDistribution = TerminalDistribution.alpine
        )

        assertTrue(prompt.contains(longDescription))
        assertTrue(!prompt.contains("tool_title"))
        assertTrue(!prompt.contains("4-12 word"))
    }

    @Test
    fun buildKeepsTurnMemoryAndSkillBodiesOutOfCachedSystemPrompt() {
        val prompt = AgentSystemPrompt.build(
            workspace = AgentWorkspaceDescriptor(
                id = "conversation-harness",
                rootPath = "/workspace",
                androidRootPath = "/data/user/0/com.clawbot.ai/workspace",
                uriRoot = "clawbot://workspace",
                currentCwd = "/workspace",
                androidCurrentCwd = "/data/user/0/com.clawbot.ai/workspace",
                shellRootPath = "/workspace",
                retentionPolicy = "shared_root"
            ),
            installedSkills = emptyList(),
            skillsRootShellPath = "/workspace/.clawbot/skills",
            skillsRootAndroidPath = "/data/user/0/com.clawbot.ai/workspace/.clawbot/skills",
            resolvedSkills = listOf(
                ResolvedSkillContext(
                    skillId = "turn-only",
                    frontmatter = mapOf("name" to "turn-only"),
                    bodyMarkdown = "TURN_ONLY_SKILL_BODY",
                    triggerReason = "test"
                )
            ),
            memoryContext = WorkspaceMemoryPromptContext(
                soul = "SOUL_STAYS_STABLE",
                longTermMemory = "VOLATILE_LONG_TERM_MEMORY",
                todayShortMemory = "VOLATILE_DAILY_MEMORY",
            ),
            locale = PromptLocale.EN_US,
            terminalDistribution = TerminalDistribution.alpine
        )

        assertTrue(prompt.contains("SOUL_STAYS_STABLE"))
        assertTrue(prompt.contains("Before answering about prior work, decisions, preferences, or pending tasks"))
        assertTrue(!prompt.contains("Use a listed memory capability only when"))
        assertTrue(!prompt.contains("tools_search"))
        assertTrue(prompt.contains("memory write or modification capabilities"))
        assertTrue(!prompt.contains("skills_read"))
        assertTrue(!prompt.contains("memory_search"))
        assertTrue(!prompt.contains("memory_load"))
        assertTrue(!prompt.contains("[skills.loaded]"))
        assertTrue(!prompt.contains("[memory.context]"))
        assertTrue(!prompt.contains("TURN_ONLY_SKILL_BODY"))
        assertTrue(!prompt.contains("VOLATILE_LONG_TERM_MEMORY"))
        assertTrue(!prompt.contains("VOLATILE_DAILY_MEMORY"))
    }
}
