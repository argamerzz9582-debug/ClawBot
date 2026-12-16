package com.clawbot.ai.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserUserscriptSupportTest {
    @Test
    fun parseSourceCollectsMetadataAndBlockedGrants() {
        val preview = BrowserUserscriptSupport.parseSource(
            source = """
                // ==UserScript==
                // @name Demo Script
                // @description For tests
                // @version 1.2.3
                // @match https://example.com/*
                // @include https://demo.example/*
                // @exclude https://example.com/private/*
                // @grant GM_getValue
                // @grant GM_xmlhttpRequest
                // @run-at document-end
                // ==/UserScript==
                console.log('hello');
            """.trimIndent(),
            sourceUrl = "https://example.com/demo.user.js"
        )

        assertEquals("Demo Script", preview.metadata.name)
        assertEquals("1.2.3", preview.metadata.version)
        assertEquals(listOf("https://example.com/*"), preview.metadata.matches)
        assertEquals(listOf("GM_xmlhttpRequest"), preview.blockedGrants)
        assertTrue(BrowserUserscriptSupport.isSupportedRunAt(preview.metadata.runAt))
    }

    @Test
    fun matchesUrlHonorsMatchAndExcludeRules() {
        val script = BrowserUserscriptRecord(
            id = 1L,
            name = "Demo",
            source = "console.log('demo')",
            matches = listOf("https://example.com/*"),
            excludes = listOf("https://example.com/private/*"),
            createdAt = 1L,
            updatedAt = 1L
        )

        assertTrue(
            BrowserUserscriptSupport.matchesUrl(
                script,
                "https://example.com/home"
            )
        )
        assertFalse(
            BrowserUserscriptSupport.matchesUrl(
                script,
                "https://example.com/private/settings"
            )
        )
    }

    private fun record(
        id: Long = 7L,
        enabled: Boolean = true,
        matches: List<String> = listOf("https://example.com/*")
    ) = BrowserUserscriptRecord(
        id = id,
        name = "Demo",
        source = "console.log('demo')",
        matches = matches,
        createdAt = 1L,
        updatedAt = 1L,
        enabled = enabled
    )

    @Test
    fun buildWrapperScriptEmbedsSessionTokenAndPassesItToBridge() {
        val wrapper = BrowserUserscriptSupport.buildWrapperScript(
            script = record(),
            sessionToken = "session-token-abc"
        )
        assertTrue(wrapper.contains("const sessionToken = \"session-token-abc\""))
        assertTrue(wrapper.contains("bridge.getValue(String(scriptId), String(sessionToken),"))
        assertTrue(wrapper.contains("bridge.setValue(String(scriptId), String(sessionToken),"))
        assertTrue(wrapper.contains("bridge.deleteValue(String(scriptId), String(sessionToken),"))
        assertTrue(wrapper.contains("bridge.listValues(String(scriptId), String(sessionToken))"))
        assertTrue(
            wrapper.contains(
                "bridge.registerMenuCommand(String(scriptId), String(sessionToken),"
            )
        )
    }

    @Test
    fun authorizeStorageAccessRequiresBoundTokenEnabledScriptAndMatchingUrl() {
        val script = record()
        // Happy path: bound token, enabled script, matching http(s) page.
        assertTrue(
            BrowserUserscriptSupport.authorizeStorageAccess(
                requestedScriptId = 7L,
                boundScriptId = 7L,
                sessionToken = "tok",
                pageUrl = "https://example.com/page",
                script = script
            )
        )
        // Unbound or mismatched session token.
        assertFalse(
            BrowserUserscriptSupport.authorizeStorageAccess(
                requestedScriptId = 7L,
                boundScriptId = null,
                sessionToken = "tok",
                pageUrl = "https://example.com/page",
                script = script
            )
        )
        assertFalse(
            BrowserUserscriptSupport.authorizeStorageAccess(
                requestedScriptId = 7L,
                boundScriptId = 8L,
                sessionToken = "tok",
                pageUrl = "https://example.com/page",
                script = script
            )
        )
        // Blank token never authorizes.
        assertFalse(
            BrowserUserscriptSupport.authorizeStorageAccess(
                requestedScriptId = 7L,
                boundScriptId = 7L,
                sessionToken = "  ",
                pageUrl = "https://example.com/page",
                script = script
            )
        )
        // Disabled or missing script.
        assertFalse(
            BrowserUserscriptSupport.authorizeStorageAccess(
                requestedScriptId = 7L,
                boundScriptId = 7L,
                sessionToken = "tok",
                pageUrl = "https://example.com/page",
                script = record(enabled = false)
            )
        )
        assertFalse(
            BrowserUserscriptSupport.authorizeStorageAccess(
                requestedScriptId = 7L,
                boundScriptId = 7L,
                sessionToken = "tok",
                pageUrl = "https://example.com/page",
                script = null
            )
        )
        // Non-http(s) pages and cross-origin callers.
        assertFalse(
            BrowserUserscriptSupport.authorizeStorageAccess(
                requestedScriptId = 7L,
                boundScriptId = 7L,
                sessionToken = "tok",
                pageUrl = "about:blank",
                script = script
            )
        )
        assertFalse(
            BrowserUserscriptSupport.authorizeStorageAccess(
                requestedScriptId = 7L,
                boundScriptId = 7L,
                sessionToken = "tok",
                pageUrl = "https://evil.example.org/page",
                script = script
            )
        )
        // Null ids never authorize.
        assertFalse(
            BrowserUserscriptSupport.authorizeStorageAccess(
                requestedScriptId = null,
                boundScriptId = 7L,
                sessionToken = "tok",
                pageUrl = "https://example.com/page",
                script = script
            )
        )
    }
}
