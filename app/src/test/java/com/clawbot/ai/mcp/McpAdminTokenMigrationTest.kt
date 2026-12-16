package com.clawbot.ai.mcp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class McpAdminTokenMigrationTest {

    private fun resolve(
        cached: String? = null,
        vaultSecret: String? = null,
        legacyVault: String? = null,
        legacyPlain: String? = null,
        generate: () -> String = { "generated" },
        storeSecret: (String) -> Unit = {},
        clearLegacy: () -> Unit = {}
    ): String = McpAdminTokenMigration.resolve(
        cached = cached,
        vaultSecret = vaultSecret,
        legacyVault = legacyVault,
        legacyPlain = legacyPlain,
        generate = generate,
        storeSecret = storeSecret,
        clearLegacy = clearLegacy
    )

    @Test
    fun cachedTokenWins() {
        var stored: String? = null
        val token = resolve(
            cached = "cached-token",
            vaultSecret = "vault-token",
            storeSecret = { stored = it }
        )
        assertEquals("cached-token", token)
        assertNull(stored)
    }

    @Test
    fun appSecretStoreValueWinsOverLegacy() {
        var cleared = false
        val token = resolve(
            vaultSecret = "new-vault",
            legacyVault = "old-vault",
            legacyPlain = "old-plain",
            clearLegacy = { cleared = true }
        )
        assertEquals("new-vault", token)
        assertTrue(!cleared) // nothing to migrate; legacy untouched
    }

    @Test
    fun legacyVaultValueMigratesAndIsCleared() {
        var stored: String? = null
        var cleared = false
        val token = resolve(
            legacyVault = "legacy-encrypted",
            storeSecret = { stored = it },
            clearLegacy = { cleared = true }
        )
        assertEquals("legacy-encrypted", token)
        assertEquals("legacy-encrypted", stored)
        assertTrue(cleared)
    }

    @Test
    fun legacyPlaintextValueMigratesAndIsCleared() {
        var stored: String? = null
        var cleared = false
        val token = resolve(
            legacyPlain = "legacy-plain",
            storeSecret = { stored = it },
            clearLegacy = { cleared = true }
        )
        assertEquals("legacy-plain", token)
        assertEquals("legacy-plain", stored)
        assertTrue(cleared)
    }

    @Test
    fun blankValuesFallThroughToGeneration() {
        var stored: String? = null
        val token = resolve(
            vaultSecret = "  ",
            legacyVault = "",
            legacyPlain = null,
            storeSecret = { stored = it }
        )
        assertEquals("generated", token)
        assertEquals("generated", stored)
    }

    @Test
    fun storeSecretFailurePropagatesAndLegacySurvives() {
        // Fail closed: a Keystore write failure must not silently fall back to
        // plaintext or clear the legacy value.
        var cleared = false
        val error = assertThrows(IllegalStateException::class.java) {
            resolve(
                legacyPlain = "legacy-plain",
                storeSecret = { throw IllegalStateException("keystore down") },
                clearLegacy = { cleared = true }
            )
        }
        assertTrue(error.message.orEmpty().contains("keystore"))
        assertTrue(!cleared)
    }

    @Test
    fun generationFailurePropagates() {
        val error = assertThrows(IllegalStateException::class.java) {
            resolve(
                generate = { throw IllegalStateException("rng unavailable") },
                storeSecret = { }
            )
        }
        assertTrue(error.message.orEmpty().contains("rng"))
    }
}
