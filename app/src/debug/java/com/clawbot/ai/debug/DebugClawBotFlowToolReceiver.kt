package com.clawbot.ai.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Base64
import android.util.Log
import com.clawbot.ai.agent.HttpAgentLlmClient
import com.clawbot.ai.flow.ClawBotFlow
import com.clawbot.ai.flow.ClawBotFlowPluginRuntime
import com.clawbot.ai.flow.asClawBotFlowModelClient
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

class DebugClawBotFlowToolReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (!DebugCommandGuard.isAuthorized(context, intent)) {
            android.util.Log.w("DebugCommandGuard", "Rejected unauthorized debug broadcast to ${javaClass.simpleName}")
            return
        }
        val appContext = context.applicationContext
        Log.i(TAG, "tool_call_received")
        scope.launch {
            val payload = runCatching {
                    val name = intent?.getStringExtra("name")?.trim().orEmpty()
                    require(name.isNotEmpty()) { "tool name is required" }
                    Log.i(TAG, "tool_call_execute name=$name")
                    val argumentsJson = intent?.getStringExtra("argumentsBase64")
                        ?.let { String(Base64.decode(it, Base64.DEFAULT), Charsets.UTF_8) }
                    val arguments = argumentsJson?.let {
                        gson.fromJson<Map<String, Any?>>(it, mapType)
                    }.orEmpty()
                    ClawBotFlow.callTool(
                        context = appContext,
                        toolCall = ClawBotFlow.ToolCall(name, arguments),
                        modelClient = if (ClawBotFlowPluginRuntime.isEnabled()) {
                            HttpAgentLlmClient(CoroutineScope(currentCoroutineContext()))
                                .asClawBotFlowModelClient()
                        } else {
                            null
                        },
                    ).payload
                }.getOrElse { error ->
                    linkedMapOf(
                        "success" to false,
                        "error_message" to (error.message ?: error.javaClass.simpleName),
                        "error_type" to error.javaClass.name,
                    )
                }
            File(appContext.filesDir, RESULT_FILE).writeText(gson.toJson(payload))
            Log.i(TAG, "tool_call_finished success=${payload["success"]}")
        }
    }

    private companion object {
        const val RESULT_FILE = "debug-clawbot-flow-tool-result.json"
        const val TAG = "DebugClawBotFlowToolReceiver"
        val gson = GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create()
        val mapType = object : TypeToken<Map<String, Any?>>() {}.type
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
