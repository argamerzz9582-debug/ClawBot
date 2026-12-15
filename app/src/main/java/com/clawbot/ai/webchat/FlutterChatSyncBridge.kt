package com.clawbot.ai.webchat

import android.os.Handler
import android.os.Looper
import com.clawbot.ai.baselib.util.ClawBotLog
import io.flutter.plugin.common.MethodChannel

object FlutterChatSyncBridge {
    private const val TAG = "[FlutterChatSyncBridge]"
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    @Volatile
    private var currentChannel: MethodChannel? = null

    @Volatile
    private var mainChannel: MethodChannel? = null

    fun bindCurrentChannel(channel: MethodChannel?) {
        currentChannel = channel
    }

    fun bindMainChannel(channel: MethodChannel?) {
        mainChannel = channel
    }

    fun dispatchConversationListChanged(
        reason: String,
        conversation: Map<String, Any?>? = null
    ) {
        dispatch(
            method = "onConversationListChanged",
            arguments = linkedMapOf<String, Any?>(
                "reason" to reason,
                "conversation" to conversation
            )
        )
    }

    fun dispatchNaHistoryOwnerChanged(context: android.content.Context) {
        // Reuse the existing metadata notification; this is not an ACP state.
        RealtimeHub.publish("conversation_updated", mapOf("reason" to "na_history_owner_changed"))
        dispatch("onConversationListChanged", mapOf(
            "reason" to "na_history_owner_changed",
            "naOwnerPrefix" to com.clawbot.ai.agent.runtime.NaConversationAccess.currentOwnerPrefix(context),
        ))
    }

    fun dispatchNaCloudHistoryChanged(ownerPrefix: String) {
        dispatch("onConversationListChanged", mapOf(
            "reason" to "na_cloud_history_changed",
            "naOwnerPrefix" to ownerPrefix,
        ))
    }

    fun dispatchConversationMessagesChanged(
        conversationId: Long,
        mode: String,
        reason: String
    ) {
        dispatch(
            method = "onConversationMessagesChanged",
            arguments = mapOf(
                "conversationId" to conversationId,
                "mode" to mode,
                "reason" to reason
            )
        )
    }

    fun dispatchBrowserSnapshotUpdated(snapshot: Map<String, Any?>) {
        dispatch(
            method = "onBrowserSessionSnapshotUpdated",
            arguments = snapshot
        )
    }

    /**
     * Push an external user message (IM/WeChat/Telegram, etc.) directly to the Flutter side,
     * Let the runtime be inserted into the messages list immediately.
     *
     * Why you need to push directly:
     * - onConversationMessagesChanged on the end of Flutter is the StreamController microtask,
     *   The old agent callback is a synchronous callback that often arrives first and turns hasInFlightTask to true.
     *   Causes subsequent messagesChanged to go in-memory branch to swallow the user message;
     * - Even if it is forced to overload DB, replaceConversationSnapshot will clear the agent flow state, causing
     *   The chain problem. Direct push can be the user bubble determined to insert runtime.messages,
     *   Do not rely on the order of events and do not touch other runtime states.
     */
    fun dispatchExternalUserMessageAppended(
        conversationId: Long,
        mode: String,
        entryId: String,
        text: String,
        attachments: List<Map<String, Any?>>,
        createdAt: Long
    ) {
        dispatch(
            method = "onExternalUserMessageAppended",
            arguments = mapOf(
                "conversationId" to conversationId,
                "mode" to mode,
                "entryId" to entryId,
                "text" to text,
                "attachments" to attachments,
                "createdAt" to createdAt
            )
        )
    }

    private fun dispatch(method: String, arguments: Any?) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post {
                dispatchToBoundChannels(method, arguments)
            }
            return
        }
        dispatchToBoundChannels(method, arguments)
    }

    private fun dispatchToBoundChannels(method: String, arguments: Any?) {
        val channels = listOfNotNull(currentChannel, mainChannel).distinct()
        channels.forEach { target ->
            runCatching {
                target.invokeMethod(method, arguments)
            }.onFailure {
                ClawBotLog.w(TAG, "dispatch $method failed: ${it.message}")
            }
        }
    }
}
