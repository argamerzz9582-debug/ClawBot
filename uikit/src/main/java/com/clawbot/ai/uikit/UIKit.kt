package com.clawbot.ai.uikit

import android.content.Context
import com.clawbot.ai.uikit.api.callback.HalfScreenApi
import com.clawbot.ai.uikit.api.uievent.UIChatEvent
import com.clawbot.ai.uikit.api.uieventimpl.UIChatEventImpl

class UIKit {
    companion object {
        var halfScreenApi: HalfScreenApi? = null
        var uiChatEvent: UIChatEvent? = null
        var appContext: Context? = null

        fun init(context: Context, halfScreenApi: HalfScreenApi) {
            appContext = context.applicationContext
            UIKit.halfScreenApi = halfScreenApi
            uiChatEvent = UIChatEventImpl().also { it.onUIInit(context.applicationContext) }
        }
    }
}
