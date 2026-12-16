package com.clawbot.ai.util

import android.content.Intent
import com.clawbot.ai.ui.channel.ChannelManager

object SchemeUtil {

    /**
     * Addresses routing parameters passed through Intent extras (in-app jump).
     */
    fun pushRoute(intent: Intent, channelManager: ChannelManager, pagePath: String?) {
        var route = intent.extras?.getString("route")
        if (!pagePath.isNullOrEmpty()) {
            route = pagePath
        }
        val needClear = intent.extras?.getBoolean("needClear", false)
        if (route?.isNotEmpty() == true) {
            if (needClear == true) {
                channelManager.getUIRouterChannel().clearAndNavigateTo(route)
            } else {
                channelManager.getUIRouterChannel().resetToHomeAndPush(route)
            }
        }
    }
}
