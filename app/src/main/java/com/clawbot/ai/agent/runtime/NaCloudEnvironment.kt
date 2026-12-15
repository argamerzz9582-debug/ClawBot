package com.clawbot.ai.agent.runtime

import com.clawbot.ai.BuildConfig

/** The product environment, not the debug/release build type, owns test-server access. */
internal object NaCloudEnvironment {
    val developmentAvailable: Boolean
        get() = BuildConfig.FLAVOR_version == "develop"
}
