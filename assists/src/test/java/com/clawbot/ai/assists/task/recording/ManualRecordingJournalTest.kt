package com.clawbot.ai.assists.task.recording

import com.clawbot.ai.baselib.runlog.actionOf
import org.junit.Assert.assertEquals
import org.junit.Test

class ManualRecordingJournalTest {
    @Test
    fun appendKeepsStableOneBasedOrder() {
        val journal = ManualRecordingJournal()

        assertEquals(1, journal.append(action("click", "点击搜索")))
        assertEquals(2, journal.append(action("swipe", "向上滑动")))
        assertEquals(listOf("click", "swipe"), journal.snapshot().map { it.action.tool })
    }

    @Test
    fun summaryUsesSingleJournalSnapshot() {
        val journal = ManualRecordingJournal()
        journal.append(action("click", "点击搜索"))
        journal.append(action("input_text", "输入关键词"))

        assertEquals(
            "The user manually completed the 2 step operation during the takeover: 点击搜索；输入关键词. " +
                "Please continue the original task based on the current screen.",
            journal.summary(),
        )
    }

    private fun action(name: String, summary: String) = ManualRecordedAction(
        action = actionOf(name),
        title = summary,
        beforeState = null,
        afterState = null,
        startedAtMs = 1L,
        finishedAtMs = 2L,
        summary = summary,
    )
}
