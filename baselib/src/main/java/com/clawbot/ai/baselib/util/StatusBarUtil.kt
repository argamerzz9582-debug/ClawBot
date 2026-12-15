package com.clawbot.ai.baselib.util

import android.content.Context

class StatusBarUtil {
    companion object{

        fun getStatusBarHeight(): Int {
            var statusBarHeight = 0

            // Method One of Three:Standard Android Resource Method
            try {
                val resourceId = BaseApplication.instance.resources.getIdentifier("status_bar_height", "dimen", "android")
                if (resourceId > 0) {
                    statusBarHeight = BaseApplication.instance.resources.getDimensionPixelSize(resourceId)
                }
            } catch (e: Exception) {
                // Ignore the anomalies and try other methods
            }

            // Method Two of Stying: Attempting Multiple Resource Names
            if (statusBarHeight <= 0) {
                val resourceNames = arrayOf(
                    "status_bar_height_portrait",
                    "status_bar_height_landscape"
                )

                for (resourceName in resourceNames) {
                    try {
                        val resourceId = BaseApplication.instance.resources.getIdentifier(resourceName, "dimen", "android")
                        if (resourceId > 0) {
                            val height = BaseApplication.instance.resources.getDimensionPixelSize(resourceId)
                            if (height > 0) {
                                statusBarHeight = height
                                break
                            }
                        }
                    } catch (e: Exception) {
                        // Ignore the anomalies
                    }
                }
            }

            // Method Three of Three:Reflexive Method Acquisition
            if (statusBarHeight <= 0) {
                try {
                    val clazz = Class.forName("com.android.internal.R\$dimen")
                    val obj = clazz.newInstance()
                    val field = clazz.getField("status_bar_height")
                    val x = Integer.parseInt(field.get(obj).toString())
                    statusBarHeight = BaseApplication.instance.resources.getDimensionPixelSize(x)
                } catch (e: Exception) {
                    // Ignore the anomalies
                }
            }

            // Method 4: The default value
            if (statusBarHeight <= 0) {
                statusBarHeight = getDefaultStatusBarHeight(BaseApplication.instance)
            }

            return statusBarHeight
        }

        private fun getDefaultStatusBarHeight(context: Context): Int {
            // Usually the state bar height is around 24dp, calculated according to screen density.
            return (24 * context.resources.displayMetrics.density).toInt()
        }
    }

}