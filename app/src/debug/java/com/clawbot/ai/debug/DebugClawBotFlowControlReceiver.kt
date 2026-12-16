package com.clawbot.ai.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Base64
import android.util.Log
import com.clawbot.ai.flow.ClawBotFlow
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DebugClawBotFlowControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (!DebugCommandGuard.isAuthorized(context, intent)) {
            android.util.Log.w("DebugCommandGuard", "Rejected unauthorized debug broadcast to ${javaClass.simpleName}")
            return
        }
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val requestId = intent?.getStringExtra("requestId").orEmpty()
        val resultFile = resultFileName(intent?.getStringExtra("resultFile"), requestId)
        scope.launch {
            val response = runCatching {
                require(requestId.isNotBlank()) { "control_request_id_required" }
                val operation = intent?.getStringExtra("operation")?.trim().orEmpty()
                require(operation in SUPPORTED_OPERATIONS) {
                    "control_operation_invalid:$operation"
                }
                val requestJson = intent?.getStringExtra("requestBase64")
                    ?.let { String(Base64.decode(it, Base64.DEFAULT), Charsets.UTF_8) }
                    .orEmpty()
                val payload = if (requestJson.isBlank()) {
                    emptyMap()
                } else {
                    gson.fromJson<Map<String, Any?>>(requestJson, mapType).orEmpty()
                }
                val result = ClawBotFlow.control(
                    context = appContext,
                    method = operation,
                    payload = payload,
                )
                linkedMapOf<String, Any?>(
                    "schema_version" to SCHEMA_VERSION,
                    "request_id" to requestId,
                    "operation" to operation,
                    "success" to true,
                    "result" to result,
                )
            }.getOrElse { error ->
                linkedMapOf<String, Any?>(
                    "schema_version" to SCHEMA_VERSION,
                    "request_id" to requestId,
                    "success" to false,
                    "error" to (error.message ?: error.javaClass.simpleName),
                )
            }
            File(appContext.filesDir, resultFile).writeText(gson.toJson(response))
            Log.i(TAG, "control_finished requestId=$requestId success=${response["success"]}")
            pendingResult.finish()
        }
    }

    private companion object {
        const val SCHEMA_VERSION = "oob.control.v1"
        const val RESULT_FILE = "debug-clawbot-flow-control-result.json"
        private val REQUEST_RESULT_FILE = Regex("debug-clawbot-flow-control-result-[A-Za-z0-9_-]+\\.json")
        const val TAG = "DebugClawBotFlowControlReceiver"
        val SUPPORTED_OPERATIONS = setOf("observe", "act", "reset")
        val gson = GsonBuilder().disableHtmlEscaping().create()
        val mapType = object : TypeToken<Map<String, Any?>>() {}.type
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun resultFileName(value: String?, requestId: String): String =
            value?.trim()?.takeIf { REQUEST_RESULT_FILE.matches(it) }
                ?: if (requestId.isNotBlank()) {
                    "debug-clawbot-flow-control-result-$requestId.json"
                } else {
                    RESULT_FILE
                }
    }
}
