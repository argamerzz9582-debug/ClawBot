package com.clawbot.ai.util

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.clawbot.ai.baselib.util.ClawBotLog
import com.clawbot.ai.App
import com.clawbot.ai.activity.MainActivity
import com.clawbot.ai.uikit.UIKit
import io.flutter.plugin.common.MethodChannel
import org.json.JSONObject

object TaskCompletionNavigator {
    private const val TAG = "[TaskCompletionNavigator]"
    private const val FLUTTER_SHARED_PREFS_NAME = "FlutterSharedPreferences"
    private const val KEY_LAST_VISIBLE_THREAD_TARGET =
        "flutter.last_visible_conversation_target"
    private const val KEY_CURRENT_CONVERSATION_ID = "flutter.current_conversation_id"

    private data class ResolvedChatTarget(
        val conversationId: Long?,
        val mode: String
    )

    fun buildChatRoute(conversationId: Long?, mode: String?): String {
        val normalizedMode = normalizeConversationMode(mode)
        return if (conversationId != null && conversationId > 0) {
            "/home/chat?conversationId=$conversationId&mode=$normalizedMode"
        } else {
            "/home/chat"
        }
    }

    fun navigateBackToChat(context: Context, conversationId: Long?, mode: String?) {
        val resolvedTarget = resolveConversationTarget(context, conversationId, mode)
        navigateToMainRoute(
            context = context,
            route = buildChatRoute(resolvedTarget.conversationId, resolvedTarget.mode),
            needClear = false
        )
    }

    fun navigateToMainRoute(context: Context, route: String, needClear: Boolean) {
        val targetRoute = route.ifBlank { "/home/chat" }
        UIKit.uiChatEvent?.closeChatBotBgInMain()

        val halfScreenApi = UIKit.halfScreenApi
        if (halfScreenApi != null) {
            try {
                halfScreenApi.onNeedOpenAppMainParam(targetRoute, needClear)
                ClawBotLog.d(
                    TAG,
                    "Adopted halfScreenApi Request to jump to the main page route=$targetRoute needClear=$needClear"
                )
                return
            } catch (e: Exception) {
                ClawBotLog.e(TAG, "halfScreenApi Jump failure, enable the bottom of the bonk jump: ${e.message}")
            }
        } else {
            ClawBotLog.w(TAG, "halfScreenApi unavailable, using fallback route navigation")
        }

        routeMainEngineFallback(targetRoute, needClear)
        bringMainActivityToFront(context, targetRoute, needClear)
    }

    private fun routeMainEngineFallback(route: String, needClear: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post {
                routeMainEngineFallback(route, needClear)
            }
            return
        }
        try {
            val routerChannel = MethodChannel(
                App.getCachedMainEngine().dartExecutor.binaryMessenger,
                "ui_router_channel"
            )
            val method = if (needClear) "clearAndNavigateTo" else "resetToHomeAndPush"
            val arguments = mapOf<String, Any>(
                "route" to route,
                "options" to mapOf("noAnim" to true)
            )
            routerChannel.invokeMethod(method, arguments)
            ClawBotLog.d(TAG, "The main engine routing call is successful: method=$method route=$route")
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "Failed routing call of the main engine: ${e.message}")
        }
    }

    private fun bringMainActivityToFront(context: Context, route: String, needClear: Boolean) {
        try {
            val intent = Intent(context.applicationContext, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
                putExtra("route", route)
                putExtra("needClear", needClear)
            }
            context.applicationContext.startActivity(intent)
            ClawBotLog.d(TAG, "Pupling MainActivity Success: route=$route needClear=$needClear")
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "The main-end pull-up failure: ${e.message}")
        }
    }

    private fun resolveConversationTarget(
        context: Context,
        preferredId: Long?,
        preferredMode: String?
    ): ResolvedChatTarget {
        val normalizedPreferredMode = normalizeConversationMode(preferredMode)
        if (preferredId != null && preferredId > 0) {
            return ResolvedChatTarget(preferredId, normalizedPreferredMode)
        }
        return try {
            val flutterPrefs = context.getSharedPreferences(
                FLUTTER_SHARED_PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val rawThreadTarget = flutterPrefs.getString(KEY_LAST_VISIBLE_THREAD_TARGET, null)
            if (!rawThreadTarget.isNullOrBlank()) {
                try {
                    val json = JSONObject(rawThreadTarget)
                    val conversationId = when (val rawId = json.opt("conversationId")) {
                        is Int -> rawId.toLong()
                        is Long -> rawId
                        is String -> rawId.toLongOrNull()
                        else -> null
                    }?.takeIf { it > 0 }
                    val mode = normalizeConversationMode(json.optString("mode", "agent"))
                    val isNewConversation = json.optBoolean("isNewConversation", false)
                    if (isNewConversation) {
                        ClawBotLog.d(TAG, "Use Flutter Last visible blank thread back to bottom: mode=$mode")
                        return ResolvedChatTarget(null, mode)
                    }
                    if (conversationId != null) {
                        ClawBotLog.d(TAG, "Use Flutter Last visible thread back to bottom: id=$conversationId mode=$mode")
                        return ResolvedChatTarget(conversationId, mode)
                    }
                } catch (e: Exception) {
                    ClawBotLog.e(TAG, "Analyze the last visible thread failure: ${e.message}")
                }
            }
            val raw = flutterPrefs.all[KEY_CURRENT_CONVERSATION_ID]
            val parsedId = when (raw) {
                is Int -> raw.toLong()
                is Long -> raw
                is String -> raw.toLongOrNull()
                else -> null
            }?.takeIf { it > 0 }
            if (parsedId != null) {
                ClawBotLog.d(TAG, "Use Flutter persistent session ID back and forth: $parsedId")
            }
            ResolvedChatTarget(parsedId, "agent")
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "Read Flutter Session ID Backpoint failure: ${e.message}")
            ResolvedChatTarget(null, normalizedPreferredMode)
        }
    }

    private fun normalizeConversationMode(mode: String?): String {
        return when (mode?.trim()?.lowercase()) {
            null, "", "normal", "codex", "acp", "coding" -> "agent"
            "chat", "chatonly", "chat-only" -> "chat_only"
            else -> mode.trim().lowercase()
        }
    }
}
