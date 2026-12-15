package com.clawbot.ai.ui.channel

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.clawbot.ai.baselib.util.ClawBotLog
import com.clawbot.ai.agent.AgentWorkspaceManager
import com.clawbot.ai.uikit.loader.cat.DraggableBallInstance
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel

/**
 * Overlay Channel - Handling communication between Flutter and Android Overlay
 * !! Not used yet!!
 */
class OverlayChannel {

    private val TAG = "OverlayChannel"
    private val CHANNEL = "com.clawbot.ai/overlay"
    private val PREFS_NAME = "ClawBotSettings"
    private val KEY_PET_OVERLAY_IMAGE_PATH = "pet_overlay_image_path"
    private val KEY_PET_OVERLAY_SELECTED_ID = "pet_overlay_selected_id"
    private val KEY_PET_OVERLAY_VISIBLE = "pet_overlay_visible"

    private var methodChannel: MethodChannel? = null
    private var appContext: Context? = null

    fun onCreate(context: Context) {
        appContext = context.applicationContext
        DraggableBallInstance.initialize(context)
    }

    fun setChannel(flutterEngine: FlutterEngine) {
        methodChannel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
        methodChannel?.setMethodCallHandler { call, result ->
            handleMethodCall(call, result)
        }
    }

    private fun handleMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "showMessage" -> {
                try {
                    val message = call.argument<String>("message") ?: ""
                    // Try to display a message, and if the control is not initialized, wait and try again
                    showMessageWithRetry(message, result, maxRetries = 5, retryDelayMs = 100L)
                } catch (e: Exception) {
                    ClawBotLog.e(TAG, "showMessage failed: ${e.message}", e)
                    result.error("SHOW_MESSAGE_FAILED", e.message, null)
                }
            }
            "setPetOverlayImagePath" -> {
                try {
                    val path = call.argument<String>("path")?.trim().orEmpty()
                    val selectedId = call.argument<String>("selectedId")?.trim().orEmpty()
                    setPetOverlayImagePath(path, selectedId)
                    result.success(true)
                } catch (e: Exception) {
                    ClawBotLog.e(TAG, "setPetOverlayImagePath failed: ${e.message}", e)
                    result.error("SET_PET_IMAGE_FAILED", e.message, null)
                }
            }
            "playPetAction" -> {
                val action = call.argument<String>("action")?.trim().orEmpty()
                val loop = call.argument<Boolean>("loop") ?: true
                result.success(DraggableBallInstance.playPetAction(action, loop))
            }
            "showPetOverlay" -> {
                showPetOverlay(result)
            }
            "hidePetOverlay" -> {
                hidePetOverlay(result)
            }
            "isPetOverlayShowing" -> {
                result.success(DraggableBallInstance.isShowing())
            }
            "getPetOverlayState" -> {
                result.success(getPetOverlayState())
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

    private fun setPetOverlayImagePath(path: String, selectedId: String) {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_PET_OVERLAY_IMAGE_PATH, path)
            .putString(KEY_PET_OVERLAY_SELECTED_ID, selectedId)
            .apply()
        DraggableBallInstance.refreshPetAppearance()
    }

    private fun showPetOverlay(result: MethodChannel.Result) {
        val context = appContext
        Handler(Looper.getMainLooper()).post {
            try {
                val shown = DraggableBallInstance.loadBall()
                context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    ?.edit()
                    ?.putBoolean(KEY_PET_OVERLAY_VISIBLE, shown)
                    ?.apply()
                result.success(shown)
            } catch (e: Exception) {
                ClawBotLog.e(TAG, "showPetOverlay failed: ${e.message}", e)
                result.error("SHOW_PET_FAILED", e.message, null)
            }
        }
    }

    private fun hidePetOverlay(result: MethodChannel.Result) {
        val context = appContext
        Handler(Looper.getMainLooper()).post {
            try {
                DraggableBallInstance.destroy()
                context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    ?.edit()
                    ?.putBoolean(KEY_PET_OVERLAY_VISIBLE, false)
                    ?.apply()
                result.success(true)
            } catch (e: Exception) {
                ClawBotLog.e(TAG, "hidePetOverlay failed: ${e.message}", e)
                result.error("HIDE_PET_FAILED", e.message, null)
            }
        }
    }

    private fun getPetOverlayState(): Map<String, Any?> {
        val context = appContext ?: return mapOf(
            "showing" to DraggableBallInstance.isShowing(),
            "selectedPath" to "",
            "selectedId" to "builtin:clawbot"
        )
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val workspaceManager = AgentWorkspaceManager(context)
        workspaceManager.ensureRuntimeDirectories()
        return mapOf(
            "showing" to DraggableBallInstance.isShowing(),
            "selectedPath" to (prefs.getString(KEY_PET_OVERLAY_IMAGE_PATH, "") ?: ""),
            "selectedId" to (prefs.getString(KEY_PET_OVERLAY_SELECTED_ID, "builtin:clawbot") ?: "builtin:clawbot"),
            "visiblePreference" to prefs.getBoolean(KEY_PET_OVERLAY_VISIBLE, false),
            "workspaceRootPath" to AgentWorkspaceManager.androidRootPath(context),
            "shellWorkspaceRootPath" to AgentWorkspaceManager.SHELL_ROOT_PATH,
            "petsDirectoryPath" to workspaceManager.petsRoot().absolutePath
        )
    }

    /**
     * Message with retry mechanism
     */
    private fun showMessageWithRetry(
        message: String,
        result: MethodChannel.Result,
        maxRetries: Int,
        retryDelayMs: Long,
        currentRetry: Int = 0
    ) {
        val instance = DraggableBallInstance.getInstance()
        if (instance == null) {
            if (currentRetry < maxRetries) {
                Handler(Looper.getMainLooper()).postDelayed({
                    showMessageWithRetry(message, result, maxRetries, retryDelayMs, currentRetry + 1)
                }, retryDelayMs)
            } else {
                //A 1-second retry is set here, and if the 1-second control is not initialized, it is recorded. And throw an exception.
                ClawBotLog.e(TAG, "DraggableBallInstance is null after $maxRetries retries, overlay may not be initialized")
                result.error("OVERLAY_NOT_INITIALIZED", "Overlay is not initialized after retries", null)
            }
            return
        }
        //When it ends and starts quickly in 4 seconds, in order to prevent the last asynchronous timer and animation from being hidden when the last asynchronous timer and animation are not played, call the method to stop the timer and animation directly.
        instance.collapseNotChangeState()
        // overlay Initialized to display message
        Handler(Looper.getMainLooper()).post {
            try {
                DraggableBallInstance.message(message)
                result.success(true)
            } catch (e: Exception) {
                ClawBotLog.e(TAG, "Failed to show message: ${e.message}", e)
                result.error("SHOW_MESSAGE_FAILED", e.message, null)
            }
        }
    }
}
