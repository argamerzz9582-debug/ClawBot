package com.clawbot.ai.agent.runtime

import android.content.Context
import com.clawbot.ai.util.KeystoreSecretStore
import com.clawbot.ai.util.SecretStore

/** Host identity for the configured PC Bridge, distinct from local Codex. */
internal const val REMOTE_CODEX_AGENT_ID = "codex-remote"

internal data class CodexRemoteBridgeConfig(
    val enabled: Boolean = false,
    val bridgeUrl: String = "",
    val authToken: String = "",
    val cwd: String = ""
) {
    val isConfigured: Boolean
        get() = bridgeUrl.trim().isNotEmpty() && cwd.trim().isNotEmpty()
}

/**
 * PC Bridge configuration. The auth token lives in the Keystore-backed
 * [com.clawbot.ai.baselib.util.AppSecretStore] (via [KeystoreSecretStore]);
 * preferences only ever hold non-secret fields plus the
 * legacy plaintext token slot used for one-time migration (removed on read
 * and never written again). The whole prefs file is excluded from backup.
 */
internal class CodexRemoteBridgeConfigStore(
    context: Context,
    private val secrets: SecretStore = secretStoreOverride ?: KeystoreSecretStore()
) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun read(): CodexRemoteBridgeConfig {
        return CodexRemoteBridgeConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            bridgeUrl = prefs.getString(KEY_BRIDGE_URL, "").orEmpty(),
            authToken = readAuthToken(),
            cwd = prefs.getString(KEY_CWD, "").orEmpty()
        )
    }

    fun write(config: CodexRemoteBridgeConfig): CodexRemoteBridgeConfig {
        val token = config.authToken.trim()
        if (token.isEmpty()) {
            secrets.removeSecret(SECRET_AUTH_TOKEN)
        } else {
            // Fail closed: a Keystore failure aborts the write instead of
            // leaving the token in plaintext preferences.
            secrets.putSecret(SECRET_AUTH_TOKEN, token)
        }
        prefs.edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putString(KEY_BRIDGE_URL, config.bridgeUrl.trim())
            .putString(KEY_CWD, config.cwd.trim())
            .remove(KEY_AUTH_TOKEN)
            .apply()
        return read()
    }

    private fun readAuthToken(): String {
        secrets.getSecret(SECRET_AUTH_TOKEN)?.takeIf { it.isNotBlank() }?.let { return it }
        // One-time migration from the legacy plaintext preference.
        val legacy = prefs.getString(KEY_AUTH_TOKEN, null)?.takeIf { it.isNotBlank() }
        if (legacy != null) {
            secrets.putSecret(SECRET_AUTH_TOKEN, legacy)
            prefs.edit().remove(KEY_AUTH_TOKEN).apply()
            return legacy
        }
        return ""
    }

    companion object {
        /**
         * Test seam: JVM unit tests cannot prepare the Android Keystore, so
         * they swap every instance (including ones built internally by
         * AgentRuntimeManager) for an in-memory store. Production leaves
         * this null and always resolves [KeystoreSecretStore].
         */
        internal var secretStoreOverride: SecretStore? = null

        private const val PREFS_NAME = "codex_remote_bridge_config"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_BRIDGE_URL = "bridge_url"
        private const val KEY_AUTH_TOKEN = "auth_token" // legacy plaintext location
        private const val KEY_CWD = "cwd"
        private const val SECRET_AUTH_TOKEN = "codex_remote_bridge_auth_token"
    }
}
