package com.clawbot.ai.baselib.util.exception

/**
 * Unusual privacy restrictions
 * Thrown out when an app is blocked from starting due to a privacy setting (blacklist)
 * This exception should cause the task to terminate directly.
 */
class PrivacyBlockedException(message: String) : Exception(message)
