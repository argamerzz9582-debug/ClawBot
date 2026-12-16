package com.clawbot.ai.util

import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class KeystoreSecretStoreTest {
    @Test
    fun unpreparedKeystoreFailsClosedOnEveryOperation() {
        // No AppSecretStore.prepare() ran in this JVM: the adapter must throw
        // instead of degrading to plaintext or reporting values as absent.
        val store = KeystoreSecretStore()

        val writeError = assertThrows(IllegalStateException::class.java) {
            store.putSecret("bridge_token", "value")
        }
        assertTrue(writeError.message.orEmpty().contains("refusing plaintext fallback"))

        val readError = assertThrows(IllegalStateException::class.java) {
            store.getSecret("bridge_token")
        }
        assertTrue(readError.message.orEmpty().contains("Keystore read failed"))

        val deleteError = assertThrows(IllegalStateException::class.java) {
            store.removeSecret("bridge_token")
        }
        assertTrue(deleteError.message.orEmpty().contains("Keystore delete failed"))
    }
}
