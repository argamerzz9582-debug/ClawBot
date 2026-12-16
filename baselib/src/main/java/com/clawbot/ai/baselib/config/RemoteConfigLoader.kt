package com.clawbot.ai.baselib.config

import android.content.Context
import com.clawbot.ai.baselib.util.ClawBotLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Open source configuration loader: Only retains the local built-in scene configuration, without any remote pull or cache backfilling.
 */
object RemoteConfigLoader {
    private const val TAG = "RemoteConfigLoader"

    suspend fun loadIfNeeded(context: Context) {
        ClawBotLog.d(TAG, "OSS build: skip remote config loading, use builtin scene config only")
    }

    /**
     * @deprecated Open Source does not support remote configuration loading
     */
    @Deprecated("OSS build does not support remote config loading")
    fun loadConfigAsync(scope: CoroutineScope = CoroutineScope(Dispatchers.IO)) {
        scope.launch {
            ClawBotLog.d(TAG, "OSS build: loadConfigAsync ignored")
        }
    }

    suspend fun loadConfig(context: Context) {
        ClawBotLog.d(TAG, "OSS build: loadConfig ignored")
    }
}
