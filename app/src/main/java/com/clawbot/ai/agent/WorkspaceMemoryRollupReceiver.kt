package com.clawbot.ai.agent

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.clawbot.ai.baselib.util.ClawBotLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WorkspaceMemoryRollupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action.orEmpty()
        if (action != WorkspaceMemoryRollupScheduler.ACTION_MEMORY_ROLLUP) {
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                WorkspaceMemoryRollupScheduler(context).onAlarmTriggered()
            } catch (t: Throwable) {
                ClawBotLog.e(
                    "WorkspaceMemoryRollupReceiver",
                    "nightly rollup failed: ${t.message}"
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
