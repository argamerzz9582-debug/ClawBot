package com.clawbot.ai.flow.ui

import android.content.Context
import com.clawbot.ai.baselib.i18n.AppLocaleManager
import com.clawbot.ai.flow.R

internal enum class ExecutionPhase {
    REASONING,
    AUTOMATIC;

    fun getLabel(context: Context): String {
        val localizedContext = AppLocaleManager.localizedContext(context)
        return when (this) {
            REASONING -> localizedContext.getString(R.string.clawbot_flow_phase_reasoning)
            AUTOMATIC -> localizedContext.getString(R.string.clawbot_flow_phase_automatic)
        }
    }
}

internal fun initialExecutionPhase(usesModel: Boolean): ExecutionPhase =
    if (usesModel) ExecutionPhase.REASONING else ExecutionPhase.AUTOMATIC

internal class ExecutionStatusState(
    private val context: Context,
    initialPhase: ExecutionPhase
) {
    private var activePhase = initialPhase
    private var paused = false

    val label: String
        @Synchronized get() {
            val localizedContext = AppLocaleManager.localizedContext(context)
            return if (paused) {
                localizedContext.getString(R.string.clawbot_flow_paused_label)
            } else {
                activePhase.getLabel(context)
            }
        }

    @Synchronized
    fun updatePhase(phase: ExecutionPhase) {
        activePhase = phase
    }

    @Synchronized
    fun setPaused(value: Boolean) {
        paused = value
    }
}
