package com.clawbot.ai.baselib.util

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.tencent.mmkv.MMKV

/**
 * Category: Vibration tools
 */
object VibrationUtil {

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager =
                BaseApplication.instance.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            BaseApplication.instance.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    /**
     * A slight shock.
     * @param context Context
     */
    fun vibrateLight() {
        if (!MMKV.defaultMMKV().decodeBool("app_vibrate", true)) {
            return
        }
        vibrate(100L)
    }

    /**
     * Normal shock.
     * @param context Context
     */
    fun vibrateNormal() {
        if (!MMKV.defaultMMKV().decodeBool("app_vibrate", true)) {
            return
        }
        vibrate(300L)
    }

    /**
     * Promptular severe vibration
     * @param context Context
     */
    fun vibrateStrong() {
        if (!MMKV.defaultMMKV().decodeBool("app_vibrate", true)) {
            return
        }
        val vibrator = getVibrator() ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = VibrationEffect.createWaveform(
                longArrayOf(0, 100, 100, 100, 100, 100),
                intArrayOf(0, 255, 0, 255, 0, 255),
                -1
            )
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(longArrayOf(0, 100, 100, 100, 100, 100), -1)
        }
    }

    private fun vibrate(milliseconds: Long) {
        val vibrator = getVibrator() ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect =
                VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE)
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(milliseconds)
        }
    }
}