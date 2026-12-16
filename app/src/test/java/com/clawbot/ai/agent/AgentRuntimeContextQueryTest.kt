package com.clawbot.ai.agent

import com.clawbot.ai.baselib.llm.ChatCompletionMessage
import com.clawbot.ai.agent.runtime.AgentHandoffContext
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentRuntimeContextQueryTest {
    private companion object {
        // Escaped CJK fixtures deliberately verify Chinese app aliases and
        // preservation of user-authored content; they are not UI prose.
        const val MEITUAN = "\u7f8e\u56e2"
        const val ELE = "\u997f\u4e86\u4e48"
        const val TAOBAO = "\u6dd8\u5b9d"
        const val GOOGLE_PLAY = "Google Play \u5546\u5e97"
        const val SETTINGS = "\u8bbe\u7f6e"
        const val CHECK_CONFIG = "\u5148\u68c0\u67e5\u914d\u7f6e"
        const val CONFIG_CHECKED = "\u914d\u7f6e\u5df2\u68c0\u67e5"
        const val PREVIOUS_QUESTION = "\u4e4b\u524d\u7684\u95ee\u9898"
        const val PREVIOUS_ANSWER = "\u4e4b\u524d\u7684\u56de\u7b54"
        const val CURRENT_QUESTION = "\u5f53\u524d\u95ee\u9898"
    }

    private val installedApps = linkedMapOf(
        MEITUAN to "com.sankuai.meituan",
        ELE to "me.ele",
        TAOBAO to "com.taobao.taobao",
        "Google Maps" to "com.google.android.apps.maps",
        GOOGLE_PLAY to "com.android.vending",
        SETTINGS to "com.android.settings"
    )

    @Test
    fun `matches multiple app names from one query in query order`() {
        val result = AgentRuntimeContextQuery.filterApps(
            apps = installedApps,
            query = "$MEITUAN $ELE $TAOBAO",
            limit = 20
        )

        assertEquals(listOf(MEITUAN, ELE, TAOBAO), result.map { it.appName })
    }

    @Test
    fun `matches multiple app names separated by Chinese punctuation`() {
        val result = AgentRuntimeContextQuery.filterApps(
            apps = installedApps,
            query = "$TAOBAO\u3001$MEITUAN\uff0c$ELE",
            limit = 20
        )

        assertEquals(listOf(TAOBAO, MEITUAN, ELE), result.map { it.appName })
    }

    @Test
    fun `applies limit after combining and deduplicating matches`() {
        val result = AgentRuntimeContextQuery.filterApps(
            apps = installedApps,
            query = "$MEITUAN com.sankuai.meituan $TAOBAO",
            limit = 2
        )

        assertEquals(listOf(MEITUAN, TAOBAO), result.map { it.appName })
    }

    @Test
    fun `preserves single query partial matching`() {
        val result = AgentRuntimeContextQuery.filterApps(
            apps = installedApps,
            query = "sankuai",
            limit = 20
        )

        assertEquals(listOf(MEITUAN), result.map { it.appName })
    }

    @Test
    fun `preserves an app name that contains spaces as one query`() {
        val result = AgentRuntimeContextQuery.filterApps(
            apps = installedApps,
            query = "Google Maps",
            limit = 20
        )

        assertEquals(listOf("Google Maps"), result.map { it.appName })
    }

    @Test
    fun `formats persisted conversation context for ACP handoff`() {
        val handoff = AgentHandoffContext.format(
            conversationId = 42L,
            messages = listOf(
                ChatCompletionMessage("user", JsonPrimitive(CHECK_CONFIG)),
                ChatCompletionMessage("assistant", JsonPrimitive(CONFIG_CHECKED))
            )
        )

        assertTrue(handoff!!.contains("Conversation ID: 42"))
        assertTrue(handoff.contains("user: $CHECK_CONFIG"))
        assertTrue(handoff.contains("assistant: $CONFIG_CHECKED"))
    }

    @Test
    fun `removes the current persisted user message from ACP handoff`() {
        val handoff = AgentHandoffContext.format(
            conversationId = 42L,
            messages = listOf(
                ChatCompletionMessage("user", JsonPrimitive(PREVIOUS_QUESTION)),
                ChatCompletionMessage("assistant", JsonPrimitive(PREVIOUS_ANSWER)),
                ChatCompletionMessage("user", JsonPrimitive(CURRENT_QUESTION))
            ),
            currentPrompt = CURRENT_QUESTION
        )

        assertTrue(handoff!!.contains("user: $PREVIOUS_QUESTION"))
        assertFalse(handoff.contains("user: $CURRENT_QUESTION"))
    }

    @Test
    fun `handoff keeps complete persisted context beyond the former character cap`() {
        val oldestFact = "oldest-fact-" + "a".repeat(100_000)
        val newestFact = "newest-fact-" + "z".repeat(10_000)

        val handoff = AgentHandoffContext.format(
            conversationId = 42L,
            messages = listOf(
                ChatCompletionMessage("user", JsonPrimitive(oldestFact)),
                ChatCompletionMessage("assistant", JsonPrimitive(newestFact))
            )
        )

        assertTrue(handoff!!.contains(oldestFact))
        assertTrue(handoff.contains(newestFact))
        assertFalse(handoff.contains("Older context was omitted"))
    }
}
