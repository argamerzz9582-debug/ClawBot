package com.clawbot.ai.webchat

import android.content.Context
import com.clawbot.ai.agent.BrowserUseAction
import com.clawbot.ai.agent.BrowserUseOutcome
import com.clawbot.ai.agent.BrowserUseRequest
import com.clawbot.ai.agent.BrowserUserAgentProfile
import com.clawbot.ai.agent.LiveAgentBrowserSessionManager

class BrowserMirrorService(
    @Suppress("UNUSED_PARAMETER") context: Context
) {
    fun snapshot(): Map<String, Any?> {
        return LiveAgentBrowserSessionManager.currentSnapshot()
    }

    suspend fun frameBytes(): ByteArray? {
        return LiveAgentBrowserSessionManager.captureCurrentFramePng()
    }

    suspend fun executeAction(arguments: Map<String, Any?>): Map<String, Any?> {
        val request = buildRequest(arguments)
        val outcome = LiveAgentBrowserSessionManager.executeCurrent(request)
            ?: throw IllegalStateException("Browser session is currently unavailable")
        val snapshot = snapshot()
        val payload = outcome.toPayload() + mapOf("snapshot" to snapshot)
        RealtimeHub.publish(
            "browser_snapshot_updated",
            mapOf("snapshot" to snapshot, "result" to payload)
        )
        FlutterChatSyncBridge.dispatchBrowserSnapshotUpdated(snapshot)
        return payload
    }

    internal fun buildRequest(arguments: Map<String, Any?>): BrowserUseRequest {
        val action = BrowserUseAction.fromWire(arguments["action"]?.toString())
            ?: throw IllegalArgumentException("Lack of a legitimate browser action")
        val request = BrowserUseRequest(
            toolTitle = arguments["tool_title"]?.toString()?.trim()?.ifEmpty {
                "Web Chat Browser"
            } ?: "Web Chat Browser",
            action = action,
            text = arguments["text"]?.toString(),
            url = arguments["url"]?.toString(),
            userAgent = BrowserUserAgentProfile.fromWire(
                arguments["user_agent"]?.toString() ?: arguments["userAgent"]?.toString()
            ),
            script = arguments["script"]?.toString(),
            coordinateX = arguments.readInt("coordinate_x") ?: arguments.readInt("coordinateX"),
            coordinateY = arguments.readInt("coordinate_y") ?: arguments.readInt("coordinateY"),
            amount = arguments.readInt("amount"),
            keywords = arguments.readStringList("keywords"),
            itemSelector = arguments["item_selector"]?.toString() ?: arguments["itemSelector"]?.toString(),
            direction = arguments["direction"]?.toString(),
            tabId = arguments.readInt("tab_id") ?: arguments.readInt("tabId"),
            selector = arguments["selector"]?.toString(),
            fuzzy = arguments.readBoolean("fuzzy") ?: true,
            maxDepth = arguments.readInt("max_depth") ?: arguments.readInt("maxDepth"),
            scrollCount = arguments.readInt("scroll_count") ?: arguments.readInt("scrollCount")
        )
        validateRequest(request)
        return request
    }

    private fun validateRequest(request: BrowserUseRequest) {
        when (request.action) {
            BrowserUseAction.NAVIGATE -> require(!request.url.isNullOrBlank()) { "Lack of url" }
            BrowserUseAction.CLICK,
            BrowserUseAction.HOVER -> require(request.hasSelectorOrCoordinates()) {
                "${request.action.wireName} requires selector or coordinates"
            }
            BrowserUseAction.TYPE -> {
                require(!request.text.isNullOrBlank()) { "Lack of text" }
                require(request.hasSelectorOrCoordinates()) { "Type needs selector or coordinate" }
            }
            BrowserUseAction.EXECUTE_JS -> require(!request.script.isNullOrBlank()) { "execute_js Lack of script" }
            BrowserUseAction.SET_USER_AGENT -> require(request.userAgent != null) { "set_user_agent missing user_agent" }
            BrowserUseAction.FETCH -> require(!request.url.isNullOrBlank()) { "Fetch is missing URLs." }
            else -> Unit
        }
    }

    private fun BrowserUseOutcome.toPayload(): Map<String, Any?> {
        return linkedMapOf(
            "summaryText" to summaryText,
            "payload" to payload,
            "artifacts" to artifacts.map { it.toPayload() },
            "actions" to actions.map { it.toPayload() }
        )
    }

    private fun Map<String, Any?>.readInt(key: String): Int? {
        return when (val raw = this[key]) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull()
            else -> null
        }
    }

    private fun Map<String, Any?>.readBoolean(key: String): Boolean? {
        return when (val raw = this[key]) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> raw.trim().lowercase().let {
                when (it) {
                    "true" -> true
                    "false" -> false
                    else -> null
                }
            }
            else -> null
        }
    }

    private fun Map<String, Any?>.readStringList(key: String): List<String> {
        val raw = this[key] ?: return emptyList()
        return when (raw) {
            is List<*> -> raw.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            is String -> raw.split(Regex("\\s+"))
                .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
            else -> emptyList()
        }
    }
}
