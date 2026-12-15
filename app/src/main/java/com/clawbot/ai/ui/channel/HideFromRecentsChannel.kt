package com.clawbot.ai.ui.channel

import android.app.ActivityManager
import android.content.Context
import com.clawbot.ai.baselib.util.ClawBotLog
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

/**
 * Background hidden function channel
 * Used to handle ActivityManager.setExcludeFromRecents() calls
 */
class HideFromRecentsChannel {
    companion object {
        private const val CHANNEL_NAME = "hide_from_recents"
        private const val TAG = "HideFromRecentsChannel"
    }

    private var methodChannel: MethodChannel? = null
    private var context: Context? = null

    fun setChannel(flutterEngine: FlutterEngine) {
        methodChannel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL_NAME)
        methodChannel?.setMethodCallHandler { call, result ->
            when (call.method) {
                "setExcludeFromRecents" -> {
                    try {
                        val exclude = call.argument<Boolean>("exclude") ?: false
                        setExcludeFromRecents(exclude)
                        result.success(true)
                    } catch (e: Exception) {
                        ClawBotLog.e(TAG, "Failed to set exclude from recents", e)
                        result.error("ERROR", "Failed to set exclude from recents: ${e.message}", null)
                    }
                }
                else -> {
                    result.notImplemented()
                }
            }
        }
    }

    fun onCreate(context: Context) {
        this.context = context
    }

    /**
     * Sets if the app is excluded from a recent task
     * @param exclude true - excluded, false - not excluded
     */
    private fun setExcludeFromRecents(exclude: Boolean) {
        try {
            val activityManager = context?.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (activityManager != null) {
                // Get all the tasks of your current application
                val appTasks = activityManager.appTasks
                for (appTask in appTasks) {
                    appTask.setExcludeFromRecents(exclude)
                }

                ClawBotLog.d(TAG, "Setup application excludes from recent task: $exclude")
            } else {
                ClawBotLog.e(TAG, "Unable to get ActivityManager")
            }
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "Setup excludeFromRecents Failed", e)
            throw e
        }
    }

    fun clear() {
        methodChannel?.setMethodCallHandler(null)
        methodChannel = null
        context = null
    }
}
