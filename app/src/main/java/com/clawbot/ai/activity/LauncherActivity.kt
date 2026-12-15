package com.clawbot.ai.activity

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.clawbot.ai.baselib.util.ClawBotLog
import com.clawbot.ai.quicklog.QuickLogWidgetActionRouter

/**
 * Launch page activity
 *
 * OSS version: Go directly to MainActivity and no longer rely on the account and online protocol process.
 */
open class LauncherActivity : ComponentActivity() {

    companion object {
        private const val TAG = "LauncherActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(StartupThemeResolver.resolveSplashTheme(this))
        applyResponsiveOrientation()
        super.onCreate(savedInstanceState)
        ClawBotLog.d(TAG, "LauncherActivity onCreate")
        if (QuickLogWidgetActionRouter.consumeInto(this, intent)) {
            finish()
            return
        }
        showLoadingAndStartMain()
    }

    private fun applyResponsiveOrientation() {
        val allowRotation = resources.configuration.smallestScreenWidthDp >= 600 || isInMultiWindowMode
        requestedOrientation = if (allowRotation) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    /**
     * Show Loading animations and launch MainActivity
     * Use the theme windowBackground as a waiting background, Flutter rendering after natural coverage
     */
    private fun showLoadingAndStartMain() {
        ClawBotLog.d(TAG, "showLoadingAndStartMain")
        // The theme has been set windowBackground without additional layout
        // Launch MainActivity (Flutter engine)
        startMainActivity()
    }

    private fun startMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            // Transferring the original intent data (for Deep Link processing)
            data = this@LauncherActivity.intent.data
            action = this@LauncherActivity.intent.action
            this@LauncherActivity.intent.extras?.let { putExtras(it) }
        }
        ClawBotLog.d(TAG, "startMainActivity")
        startActivity(intent)
        // This activity only routes intents and never draws content. Finish
        // before onResume so the starting window can transfer to MainActivity
        // without displaying an intermediate launcher window.
        finish()
    }
}
