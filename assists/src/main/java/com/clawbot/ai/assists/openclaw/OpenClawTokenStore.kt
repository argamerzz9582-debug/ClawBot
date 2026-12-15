package com.clawbot.ai.assists.openclaw

import com.clawbot.ai.baselib.util.ClawBotLog
import com.tencent.mmkv.MMKV

/**
 * OpenClaw DeviceToken Persistent Storage
 *
 * Gateway may return deviceToken in the hello-ok response.
 * The client must persist and authenticate with this token in subsequent connections.
 */
object OpenClawTokenStore {
    private const val TAG = "OpenClawTokenStore"
    private const val KEY_DEVICE_TOKEN = "openclaw_device_token"
    private const val KEY_DEVICE_ROLE = "openclaw_device_role"
    private const val KEY_DEVICE_SCOPES = "openclaw_device_scopes"

    private val mmkv: MMKV by lazy { MMKV.defaultMMKV() }

    /**
     * Save Gateway issued by deviceToken (from hello-ok response)
     */
    fun saveDeviceToken(token: String) {
        if (token.isBlank()) return
        mmkv.encode(KEY_DEVICE_TOKEN, token)
        ClawBotLog.i(TAG, "saved deviceToken (${token.length} chars)")
    }

    /**
     * Get the saved deviceToken and return null if not
     */
    fun getDeviceToken(): String? {
        val token = mmkv.decodeString(KEY_DEVICE_TOKEN)
        return if (token.isNullOrBlank()) null else token
    }

    /**
     * Save the roles and scope information returned by Gateway
     */
    fun saveAuthInfo(role: String?, scopes: List<String>?) {
        if (!role.isNullOrBlank()) {
            mmkv.encode(KEY_DEVICE_ROLE, role)
        }
        if (!scopes.isNullOrEmpty()) {
            mmkv.encode(KEY_DEVICE_SCOPES, scopes.joinToString(","))
        }
    }

    /**
     * Get the saved role
     */
    fun getRole(): String? {
        return mmkv.decodeString(KEY_DEVICE_ROLE)
    }

    /**
     * Get the saved scopes
     */
    fun getScopes(): List<String> {
        val raw = mmkv.decodeString(KEY_DEVICE_SCOPES)
        return if (raw.isNullOrBlank()) emptyList()
        else raw.split(",").filter { it.isNotBlank() }
    }

    /**
     * Clear all stored token information (for reset device pairing)
     */
    fun clear() {
        mmkv.removeValueForKey(KEY_DEVICE_TOKEN)
        mmkv.removeValueForKey(KEY_DEVICE_ROLE)
        mmkv.removeValueForKey(KEY_DEVICE_SCOPES)
        ClawBotLog.i(TAG, "cleared all stored tokens")
    }

    /**
     * Tokens for certification:
     * Prioritize deviceToken (follow-up connection) and return to gateway token
     */
    fun getAuthToken(gatewayToken: String?): String {
        val deviceToken = getDeviceToken()
        if (!deviceToken.isNullOrBlank()) {
            ClawBotLog.i(TAG, "using stored deviceToken for auth")
            return deviceToken
        }
        ClawBotLog.i(TAG, "using gateway token for auth (first connect or no deviceToken)")
        return gatewayToken?.trim().orEmpty()
    }
}
