package com.clawbot.ai.ui.channel

import android.app.Activity
import android.content.Context
import com.clawbot.ai.baselib.i18n.AppLocaleManager
import com.clawbot.ai.baselib.util.ClawBotLog
import com.clawbot.ai.activity.AppIconManager
import com.clawbot.ai.activity.AppIconVariant
import com.clawbot.ai.activity.StartupThemeResolver
import com.clawbot.ai.agent.AgentWorkspaceManager
import com.clawbot.ai.quicklog.QuickLogWidgetUpdater
import com.clawbot.ai.share.SharedOpenDraftStore
import com.clawbot.ai.share.SharedOpenPreferenceStore
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel

/**
 * Application Status Channel - Handling communication between Flutter and Android app-level status
 */
class AppStateChannel {

    private val TAG = "AppStateChannel"
    private val CHANNEL = "com.clawbot.ai/app_state"

    private var context: Context? = null
    private var methodChannel: MethodChannel? = null


    fun onCreate(context: Context) {
        this.context = context
    }

    fun setChannel(flutterEngine: FlutterEngine) {
        methodChannel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
        methodChannel?.setMethodCallHandler { call, result ->
            handleMethodCall(call, result)
        }
    }

    private fun handleMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "getPendingShareDraft" -> {
                val appContext = context?.applicationContext
                if (appContext == null) {
                    result.error("INVALID_CONTEXT", "Context is null", null)
                    return
                }
                result.success(SharedOpenDraftStore.getPending(appContext))
            }
            "clearPendingShareDraft" -> {
                val appContext = context?.applicationContext
                if (appContext == null) {
                    result.error("INVALID_CONTEXT", "Context is null", null)
                    return
                }
                SharedOpenDraftStore.clearPending(appContext)
                result.success(true)
            }
            "getSharedOpenMode" -> {
                val appContext = context?.applicationContext
                if (appContext == null) {
                    result.error("INVALID_CONTEXT", "Context is null", null)
                    return
                }
                result.success(SharedOpenPreferenceStore.getOpenMode(appContext))
            }
            "getSharedOpenModes" -> {
                val appContext = context?.applicationContext
                if (appContext == null) {
                    result.error("INVALID_CONTEXT", "Context is null", null)
                    return
                }
                result.success(SharedOpenPreferenceStore.getOpenModes(appContext))
            }
            "setSharedOpenMode" -> {
                val appContext = context?.applicationContext
                val mode = call.argument<String>("mode")
                val target = call.argument<String>("target")?.trim()?.lowercase()
                if (appContext == null) {
                    result.error("INVALID_CONTEXT", "Context is null", null)
                    return
                }
                val saved = when (target) {
                    "image" -> SharedOpenPreferenceStore.setImageOpenMode(appContext, mode.orEmpty())
                    "file" -> SharedOpenPreferenceStore.setFileOpenMode(appContext, mode.orEmpty())
                    else -> SharedOpenPreferenceStore.setOpenMode(appContext, mode.orEmpty())
                }
                result.success(saved)
            }
            "applyLanguagePreference" -> {
                val appContext = context?.applicationContext
                if (appContext == null) {
                    result.error("INVALID_CONTEXT", "Context is null", null)
                    return
                }
                AppLocaleManager.applyAppLocale(appContext)
                runCatching {
                    AgentWorkspaceManager(appContext).ensureRuntimeDirectories()
                }.onFailure {
                    ClawBotLog.w(TAG, "Failed to refresh workspace defaults after language change: ${it.message}")
                }
                runCatching {
                    QuickLogWidgetUpdater.updateAll(appContext)
                }.onFailure {
                    ClawBotLog.w(TAG, "Failed to refresh quick log widget language: ${it.message}")
                }
                result.success(true)
            }
            "applyThemeMode" -> {
                val appContext = context?.applicationContext
                val mode = call.argument<String>("mode")
                if (appContext == null) {
                    result.error("INVALID_CONTEXT", "Context is null", null)
                    return
                }
                if (mode == null) {
                    result.error("INVALID_ARGUMENT", "mode is required", null)
                    return
                }
                StartupThemeResolver.applyApplicationNightMode(appContext, mode)
                result.success(true)
            }
            "getAppIconVariant" -> {
                val appContext = context?.applicationContext
                if (appContext == null) {
                    result.error("INVALID_CONTEXT", "Context is null", null)
                    return
                }
                result.success(AppIconManager.getActiveVariant(appContext).storageValue)
            }
            "setAppIconVariant" -> {
                val hostContext = context
                val appContext = hostContext?.applicationContext
                if (appContext == null) {
                    result.error("INVALID_CONTEXT", "Context is null", null)
                    return
                }
                val rawVariant = (call.arguments as? Map<*, *>)?.get("variant") as? String
                val variant = AppIconVariant.parseStorageValue(rawVariant)
                if (variant == null) {
                    result.error("INVALID_ARGUMENT", "Unknown app icon variant", null)
                    return
                }
                val applied = try {
                    AppIconManager.applyVariant(appContext, variant)
                } catch (error: RuntimeException) {
                    ClawBotLog.e(TAG, "Failed to change app icon variant", error)
                    result.error("APP_ICON_UPDATE_FAILED", "Could not change the launcher icon", null)
                    return
                }
                if (hostContext is Activity) {
                    AppIconManager.applyTaskDescription(hostContext, applied)
                }
                result.success(applied.storageValue)
            }
            else -> {
                result.notImplemented()
            }
        }
    }

    fun clear() {
        methodChannel?.setMethodCallHandler(null)
        methodChannel = null
    }
}
