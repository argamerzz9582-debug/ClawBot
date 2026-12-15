package com.clawbot.ai.activity

import android.app.ActivityManager
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.clawbot.ai.baselib.account.ClawBotAccount
import com.clawbot.ai.baselib.util.ClawBotLog
import com.clawbot.ai.App
import com.clawbot.ai.terminal.EmbeddedTerminalAutoStartManager
import com.clawbot.ai.terminal.EmbeddedTerminalInitCoordinator
import com.clawbot.ai.terminal.EmbeddedTerminalInstallService
import com.clawbot.ai.quicklog.QuickLogWidgetActionRouter
import com.clawbot.ai.ui.channel.ChannelManager
import com.clawbot.ai.ui.channel.FileSaveChannel
import com.clawbot.ai.ui.channel.SpeechInputChannel
import com.clawbot.ai.ui.platformview.AgentBrowserPlatformViewFactory
import com.clawbot.ai.ui.platformview.EmbeddedTerminalPlatformViewFactory
import com.clawbot.ai.update.AppUpdateManager
import com.clawbot.ai.util.SchemeUtil
import com.clawbot.ai.util.TaskRuntimeSettings
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.platform.PlatformPlugin
import kotlinx.coroutines.launch

class MainActivity : FlutterActivity() {
    companion object {
        const val TAG = "AppStartup"
    }

    private var channelManager: ChannelManager = ChannelManager()
    private val speechInputChannel = SpeechInputChannel(this)
    private val embeddedTerminalAutoStartManager by lazy {
        EmbeddedTerminalAutoStartManager(this)
    }

    override fun provideFlutterEngine(context: android.content.Context): FlutterEngine {
        val provideStart = System.currentTimeMillis()
        ClawBotLog.d(TAG, "MainActivity provideFlutterEngine start")

        val engine = App.getCachedMainEngine()

        ClawBotLog.d(TAG, "MainActivity provideFlutterEngine cost: ${System.currentTimeMillis() - provideStart}ms")
        return engine
    }

    override fun shouldDestroyEngineWithHost(): Boolean {
        return false
    }

    override fun providePlatformPlugin(activity: Activity?, flutterEngine: FlutterEngine): PlatformPlugin {
        val channel = App.getMainPlatformChannel()
        return PlatformPlugin(this, channel, this).also { channel.replaySystemUi() }
    }

    override fun onFlutterUiDisplayed() {
        super.onFlutterUiDisplayed()
        // The shared installer owns this work beyond the Activity lifetime.
        // Start after the first frame so setup never holds the launch screen.
        EmbeddedTerminalInitCoordinator.startInBackground(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val mainActivityStart = System.currentTimeMillis()
        ClawBotLog.d(TAG, "MainActivity onCreate start")
        setTheme(StartupThemeResolver.resolveSplashTheme(this))
        applyResponsiveOrientation()
        applySoftInputResizeMode()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Flutter's pre-draw gate keeps the splash until its first frame.
            // Reveal that frame immediately instead of playing another exit animation.
            splashScreen.setOnExitAnimationListener { splashView -> splashView.remove() }
        }
        applyEdgeToEdgeWindow()
        AppIconManager.applyTaskDescription(this)
        TaskRuntimeSettings.attachActivity(this)
        TaskRuntimeSettings.consumeTaskCompletionNotificationIntent(this, intent)

        if (QuickLogWidgetActionRouter.consumeInto(this, intent)) {
            finish()
            return
        }

        val channelStart = System.currentTimeMillis()
        channelManager.onCreate(this)
        ClawBotLog.d(TAG, "MainActivity channelManager.onCreate cost: ${System.currentTimeMillis() - channelStart}ms")

        SchemeUtil.pushRoute(intent, channelManager, null)

        applyHideFromRecentsSetting()
        lifecycleScope.launch {
            runCatching {
                embeddedTerminalAutoStartManager.runEnabledTasksOnAppOpen()
            }.onFailure { error ->
                ClawBotLog.e(TAG, "MainActivity auto-start Alpine tasks failed", error)
            }
        }
        ClawBotLog.d(TAG, "MainActivity onCreate total cost: ${System.currentTimeMillis() - mainActivityStart}ms")
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        val configStart = System.currentTimeMillis()
        ClawBotLog.d(TAG, "MainActivity configureFlutterEngine start")

        super.configureFlutterEngine(flutterEngine)
        channelManager.configureFlutterEngine(flutterEngine)
        speechInputChannel.bind(flutterEngine)
        AgentBrowserPlatformViewFactory.registerWith(flutterEngine = flutterEngine)
        EmbeddedTerminalPlatformViewFactory.registerWith(flutterEngine = flutterEngine)

        ClawBotLog.d(TAG, "MainActivity configureFlutterEngine cost: ${System.currentTimeMillis() - configStart}ms")
    }

    override fun shouldHandleDeeplinking(): Boolean {
        return false
    }

    private fun applyResponsiveOrientation() {
        val allowRotation = resources.configuration.smallestScreenWidthDp >= 600 || isInMultiWindowMode
        val orientation = if (allowRotation) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != orientation) requestedOrientation = orientation
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // A fold/unfold or split-window resize can change the available layout
        // without recreating the cached Flutter engine or its conversation.
        applyResponsiveOrientation()
    }

    private fun applySoftInputResizeMode() {
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }

    private fun applyEdgeToEdgeWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        TaskRuntimeSettings.consumeTaskCompletionNotificationIntent(this, intent)

        if (QuickLogWidgetActionRouter.consumeInto(this, intent)) {
            finish()
            return
        }

        SchemeUtil.pushRoute(intent, channelManager, null)

    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (FileSaveChannel.onActivityResult(this, requestCode, resultCode, data)) {
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onResume() {
        super.onResume()
        speechInputChannel.onResume()
        TaskRuntimeSettings.attachActivity(this)
        TaskRuntimeSettings.onActivityResumed(this)
        EmbeddedTerminalInstallService.refresh(applicationContext)
        AppUpdateManager.requestSilentCheckIfDue(this)
        lifecycleScope.launch {
            runCatching {
                if (ClawBotAccount.isConfigured()) {
                    ClawBotAccount.repository().refreshSessionIfNeeded()
                }
            }.onFailure { error ->
                // A foreground refresh is best effort.  The request owner
                // still handles a real 401, while this path prevents a
                // normally expired access token from being presented as an
                // unexpected logout after app switching.
                ClawBotLog.w(TAG, "Foreground account session refresh skipped", error)
            }
        }

    }

    override fun onDestroy() {
        speechInputChannel.clear()
        TaskRuntimeSettings.detachActivity(this)
        super.onDestroy()
    }

    override fun onPause() {
        speechInputChannel.onPause()
        TaskRuntimeSettings.onActivityPaused(this)
        super.onPause()
    }

    private fun applyHideFromRecentsSetting() {
        lifecycleScope.launch {
            try {
                val prefs = getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)
                val hideFromRecents = prefs.getBoolean("flutter.hide_from_recents", false)
                setExcludeFromRecents(hideFromRecents)
                ClawBotLog.d(TAG, "Application background hidden settings at startup: $hideFromRecents")
            } catch (e: Exception) {
                ClawBotLog.e(TAG, "Application background hidden settings fail", e)
            }
        }
    }

    private fun setExcludeFromRecents(exclude: Boolean) {
        try {
            val activityManager = getSystemService(ACTIVITY_SERVICE) as? ActivityManager
            if (activityManager != null) {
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
        }
    }

}
