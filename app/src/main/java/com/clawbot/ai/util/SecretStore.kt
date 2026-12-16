package com.clawbot.ai.util

import com.clawbot.ai.baselib.util.AppSecretStore

/**
 * Named secret storage contract for credential stores. Implementations must
 * fail closed: an unavailable Keystore is an error, never a plaintext
 * fallback.
 */
interface SecretStore {
    fun putSecret(name: String, value: String)
    fun getSecret(name: String): String?
    fun removeSecret(name: String)
}

/**
 * Adapter over the canonical Keystore-backed [AppSecretStore]
 * (EncryptedSharedPreferences + AndroidKeyStore master key). Every failure
 * surface - store not prepared, Keystore error, commit failure - throws so
 * callers cannot degrade to weaker storage.
 */
class KeystoreSecretStore : SecretStore {
    override fun putSecret(name: String, value: String) {
        check(AppSecretStore.write(name, value)) {
            "Keystore write failed for $name; refusing plaintext fallback"
        }
    }

    override fun getSecret(name: String): String? {
        val result = AppSecretStore.readWithStatus(name)
        check(result.succeeded) { "Keystore read failed for $name" }
        return result.value
    }

    override fun removeSecret(name: String) {
        check(AppSecretStore.delete(name)) {
            "Keystore delete failed for $name"
        }
    }
}
