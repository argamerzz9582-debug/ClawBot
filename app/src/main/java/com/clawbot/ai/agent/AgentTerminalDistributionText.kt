package com.clawbot.ai.agent

import com.rk.terminal.runtime.TerminalDistribution

/** Keeps every distribution name exposed to the model tied to one runtime snapshot. */
object AgentTerminalDistributionText {
    const val NAME_TOKEN = "{{CLAWBOT_TERMINAL_DISTRIBUTION}}"
    const val ID_TOKEN = "{{CLAWBOT_TERMINAL_DISTRIBUTION_ID}}"

    fun resolve(text: String, distribution: TerminalDistribution.Spec): String {
        return text
            .replace(NAME_TOKEN, distribution.displayName)
            .replace(ID_TOKEN, distribution.id)
    }

    fun makeDistributionExplicit(
        text: String,
        distribution: TerminalDistribution.Spec
    ): String {
        val name = distribution.displayName
        return resolve(text, distribution)
            .replace("embedded terminal environment", "embedded $name environment", ignoreCase = true)
            .replace("terminal environment", "$name environment", ignoreCase = true)
            .replace("terminal session", "$name session", ignoreCase = true)
            .replace("terminal command", "$name command", ignoreCase = true)
            .replace("terminal output", "$name output", ignoreCase = true)
            .replace("terminal tool", "$name tool", ignoreCase = true)
    }
}
