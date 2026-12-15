package com.clawbot.ai.baselib.util

import android.content.Context
import android.graphics.Point
import android.os.Build
import android.view.WindowManager
import BaseApplication

object DisplayUtil {

    /**
     * Get the screen width (physical pixels)
     * Use WindowManager to get the right value in scenarios like screen rotation, multi-window, and more
     * 
     * Note: This method returns the physical width of the screen, including the size of the system UI (state bar, navigation bar)
     * 
     * @return Screen Width (Pixels)
     */
    public fun getScreenWidth(): Int {
        return try {
            val windowManager = BaseApplication.instance.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val screenSize = Point()
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Android 11+ Use the new API to get the maximum window size (not affected by multiple windows)
                val windowMetrics = windowManager.maximumWindowMetrics
                windowMetrics.bounds.width()
            } else {
                // The older version uses getRealSize to get the actual size of the screen (including system UI)
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay.getRealSize(screenSize)
                screenSize.x
            }
        } catch (e: Exception) {
            // Downgrade: Use displayMetrics (may not be accurate, but at least return a value)
            // Note: This method may return an old value after the screen is rotated
            BaseApplication.instance.resources.displayMetrics.widthPixels
        }
    }
    
    /**
     * Get screen height (physical pixels)
     * Use WindowManager to get the right value in scenarios like screen rotation, multi-window, and more
     * 
     * Note: This method returns the physical height of the screen, including the size of the system UI (state bar, navigation bar)
     * 
     * @return screen height (pixel)
     */
    public fun getScreenHeight(): Int {
        return try {
            val windowManager = BaseApplication.instance.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val screenSize = Point()
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Android 11+ Use the new API to get the maximum window size (not affected by multiple windows)
                val windowMetrics = windowManager.maximumWindowMetrics
                windowMetrics.bounds.height()
            } else {
                // The older version uses getRealSize to get the actual size of the screen (including system UI)
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay.getRealSize(screenSize)
                screenSize.y
            }
        } catch (e: Exception) {
            // Downgrade: Use displayMetrics (may not be accurate, but at least return a value)
            // Note: This method may return an old value after the screen is rotated
            BaseApplication.instance.resources.displayMetrics.heightPixels
        }
    }
}