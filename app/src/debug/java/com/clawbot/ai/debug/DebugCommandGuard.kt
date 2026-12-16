package com.clawbot.ai.debug

import android.content.Context
import android.content.Intent
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Per-install authorization for the exported debug automation receivers.
 *
 * Debug builds export receivers so `adb` instrumentation (scripts/install-dev.sh,
 * scripts/configure-agent-test-provider.mjs) can drive provider and automation
 * setup. Without this guard any app on the device could send the same broadcasts
 * and hijack model endpoints or trigger automation.
 *
 * The token lives in app-private storage. Retrieve it on a debug device with:
 *   adb shell run-as com.clawbot.ai cat files/debug_command_token
 */
object DebugCommandGuard {
    const val TOKEN_EXTRA = "com.clawbot.ai.DEBUG_TOKEN"
    private const val TOKEN_FILE = "debug_command_token"
    private const val TOKEN_HEX_LENGTH = 64

    fun ensureToken(context: Context): String {
        val tokenFile = File(context.applicationContext.filesDir, TOKEN_FILE)
        synchronized(this) {
            val existing = runCatching { tokenFile.readText().trim() }.getOrDefault("")
            if (existing.isNotEmpty()) return existing
            val random = ByteArray(TOKEN_HEX_LENGTH / 2)
            SecureRandom().nextBytes(random)
            val token = random.joinToString("") { byte -> "%02x".format(byte) }
            tokenFile.writeText(token)
            return token
        }
    }

    fun isAuthorized(context: Context, intent: Intent?): Boolean {
        val expected = ensureToken(context).toByteArray(Charsets.UTF_8)
        val provided = intent
            ?.getStringExtra(TOKEN_EXTRA)
            ?.toByteArray(Charsets.UTF_8)
            ?: return false
        return MessageDigest.isEqual(expected, provided)
    }
}
