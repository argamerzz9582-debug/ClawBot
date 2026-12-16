package com.clawbot.ai.agent.runtime

import android.app.Application
import android.content.Context
import com.clawbot.ai.util.SecretStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private class RecordingSecretStore : SecretStore {
    val written = linkedMapOf<String, String>()
    var removed = mutableListOf<String>()
    var failWrites = false

    override fun putSecret(name: String, value: String) {
        if (failWrites) throw IllegalStateException("keystore down")
        written[name] = value
    }

    override fun getSecret(name: String): String? = written[name]

    override fun removeSecret(name: String) {
        removed += name
        written.remove(name)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = Application::class)
class CodexRemoteBridgeConfigStoreTest {

    private lateinit var context: Context
    private lateinit var secrets: RecordingSecretStore

    private fun prefs() = context.getSharedPreferences(
        "codex_remote_bridge_config",
        Context.MODE_PRIVATE
    )

    private fun store() = CodexRemoteBridgeConfigStore(context, secrets)

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        secrets = RecordingSecretStore()
        prefs().edit().clear().apply()
    }

    @Test
    fun roundTripKeepsTokenOutOfPreferences() {
        store().write(
            CodexRemoteBridgeConfig(
                enabled = true,
                bridgeUrl = "http://192.168.1.10:8787",
                authToken = "bridge-secret",
                cwd = "/srv/workspace"
            )
        )
        val atRest = prefs().getString("auth_token", null)
        assertNull("token must never be persisted in plaintext prefs", atRest)
        assertEquals("bridge-secret", secrets.written["codex_remote_bridge_auth_token"])

        val read = store().read()
        assertTrue(read.enabled)
        assertEquals("http://192.168.1.10:8787", read.bridgeUrl)
        assertEquals("bridge-secret", read.authToken)
        assertEquals("/srv/workspace", read.cwd)
    }

    @Test
    fun legacyPlaintextTokenMigratesToSecretStoreAndIsPurged() {
        prefs().edit().putString("auth_token", "legacy-plain-token").apply()
        val read = store().read()
        assertEquals("legacy-plain-token", read.authToken)
        assertEquals("legacy-plain-token", secrets.written["codex_remote_bridge_auth_token"])
        assertNull("legacy plaintext must be purged after migration",
            prefs().getString("auth_token", null))
        // Subsequent reads come from the secret store, not preferences.
        assertEquals("legacy-plain-token", store().read().authToken)
    }

    @Test
    fun emptyTokenRemovesSecretAndNeverWritesPrefs() {
        store().write(CodexRemoteBridgeConfig(authToken = "temp"))
        store().write(CodexRemoteBridgeConfig(authToken = ""))
        assertTrue(secrets.removed.contains("codex_remote_bridge_auth_token"))
        assertNull(prefs().getString("auth_token", null))
        assertEquals("", store().read().authToken)
    }

    @Test
    fun secretStoreFailureAbortsWithoutPlaintextFallback() {
        secrets.failWrites = true
        try {
            store().write(CodexRemoteBridgeConfig(authToken = "doomed"))
            throw AssertionError("expected fail-closed write failure")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("keystore"))
        }
        assertNull(prefs().getString("auth_token", null))
    }
}
