package com.clawbot.ai.agent

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineDataUrlGuardTest {
    @Test
    fun gestureRequiresARealRecentTouch() {
        val now = 1_000_000L
        assertFalse(InlineDataUrlGuard.gestureFresh(0L, now)) // never touched
        assertFalse(InlineDataUrlGuard.gestureFresh(now - InlineDataUrlGuard.GESTURE_WINDOW_MS - 1, now))
        assertTrue(InlineDataUrlGuard.gestureFresh(now - 500L, now))
        assertTrue(InlineDataUrlGuard.gestureFresh(now, now))
        // Clock skew backwards never grants access.
        assertFalse(InlineDataUrlGuard.gestureFresh(now + 10_000L, now))
    }

    @Test
    fun encodedCapBoundsBase64AndUrlEncodedBodies() {
        val maxBytes = 8L * 1024 * 1024
        // Base64: 4 chars per 3 bytes (+ slack for padding).
        val base64Limit = (maxBytes * 4 / 3 + 4).toInt()
        assertTrue(InlineDataUrlGuard.encodedLengthWithinCap(true, base64Limit, maxBytes))
        assertFalse(InlineDataUrlGuard.encodedLengthWithinCap(true, base64Limit + 1, maxBytes))
        // URL-encoded never expands past 1:1 after decoding.
        assertTrue(InlineDataUrlGuard.encodedLengthWithinCap(false, maxBytes.toInt(), maxBytes))
        assertFalse(InlineDataUrlGuard.encodedLengthWithinCap(false, maxBytes.toInt() + 1, maxBytes))
        assertFalse(InlineDataUrlGuard.encodedLengthWithinCap(true, -1, maxBytes))
    }

    @Test
    fun base64AlphabetRejectsGarbageAndAllowsWhitespace() {
        assertTrue(InlineDataUrlGuard.base64AlphabetValid("aGVsbG8="))
        assertTrue(InlineDataUrlGuard.base64AlphabetValid("aGVs\nbG8g="))
        assertFalse(InlineDataUrlGuard.base64AlphabetValid(""))
        assertFalse(InlineDataUrlGuard.base64AlphabetValid("abc\$def"))
        assertFalse(InlineDataUrlGuard.base64AlphabetValid("<script>"))
        assertFalse(InlineDataUrlGuard.base64AlphabetValid("data:text/html,x"))
    }
}
