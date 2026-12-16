package com.clawbot.ai.mcp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteMcpConfigCompatibilityTest {

    @Test
    fun `legacy persisted entries receive defaults and remain usable`() {
        val configs = RemoteMcpConfigStore.decodeServersJson(
            """[
              {
                "id":"legacy-mt",
                "name":"MT",
                "endpointUrl":"http://127.0.0.1:8787/mcp",
                "bearerToken":"",
                "enabled":true,
                "lastHealth":"HEALTHY",
                "toolCount":26,
                "lastSyncedAt":1788369271690
              }
            ]""".trimIndent(),
        )

        val config = configs.single()
        assertEquals(RemoteMcpTransport.AUTO, config.transport)
        assertTrue(config.headers.isEmpty())
        assertEquals(RemoteMcpHealth.HEALTHY, config.lastHealth)
        assertEquals(26, config.toolCount)
        assertEquals("auto", config.toMap()["transport"])
    }

    @Test
    fun `mixed legacy and current persisted entries decode independently`() {
        val configs = RemoteMcpConfigStore.decodeServersJson(
            """[
              {
                "id":"legacy",
                "name":"legacy",
                "endpointUrl":"http://127.0.0.1:8787/mcp",
                "enabled":true,
                "lastHealth":"ERROR"
              },
              {
                "id":"current",
                "name":"current",
                "endpointUrl":"https://example.com/sse",
                "headers":{"X-Tenant":"demo"},
                "transport":"SSE",
                "enabled":true,
                "lastHealth":"healthy"
              }
            ]""".trimIndent(),
        )

        assertEquals(listOf("legacy", "current"), configs.map { it.id })
        assertEquals(RemoteMcpHealth.ERROR, configs[0].lastHealth)
        assertEquals(RemoteMcpTransport.SSE, configs[1].transport)
        assertEquals(mapOf("X-Tenant" to "demo"), configs[1].headers)
    }

    private class FakeVault : com.clawbot.ai.util.SecretStore {
        val values = linkedMapOf<String, String>()
        var failWrites = false

        override fun putSecret(name: String, value: String) {
            if (failWrites) throw IllegalStateException("keystore down")
            values[name] = value
        }

        override fun getSecret(name: String): String? = values[name]

        override fun removeSecret(name: String) {
            values.remove(name)
        }
    }

    private fun config(
        token: String = "",
        headers: Map<String, String> = emptyMap()
    ) = RemoteMcpServerConfig(
        id = "srv",
        name = "Server",
        endpointUrl = "https://example.com/mcp",
        bearerToken = token,
        headers = headers
    )

    private fun withVault(block: (FakeVault) -> Unit) {
        val vault = FakeVault()
        RemoteMcpConfigStore.secretVault = vault
        try {
            block(vault)
        } finally {
            RemoteMcpConfigStore.secretVault = null
        }
    }

    @Test
    fun sealIntoVaultMovesSecretsIntoVaultAndBlanksJsonFields() = withVault { vault ->
        val sealed = RemoteMcpConfigStore.sealIntoVault(
            listOf(
                config(
                    token = "bearer-secret",
                    headers = mapOf(
                        "Authorization" to "Basic abc",
                        "X-Tenant" to "demo"
                    )
                )
            )
        ).single()
        assertEquals("", sealed.bearerToken)
        assertEquals("", sealed.headers["Authorization"])
        assertEquals("demo", sealed.headers["X-Tenant"])
        assertEquals("bearer-secret", vault.values["remote_mcp_bearer:srv"])
        assertEquals("Basic abc", vault.values["remote_mcp_header:srv:authorization"])
        // The persisted JSON must never carry the secret again.
        val persisted = sealed.toMap()
        assertEquals("", persisted["bearerToken"])
        assertEquals("", (persisted["headers"] as Map<*, *>)["Authorization"])
    }

    @Test
    fun openFromVaultPrefersVaultAndKeepsLegacyUntilMigration() = withVault { vault ->
        vault.values["remote_mcp_bearer:srv"] = "vault-token"
        val withLegacyInline = RemoteMcpConfigStore.openFromVault(
            listOf(config(token = "legacy-inline"))
        ).single()
        assertEquals("vault-token", withLegacyInline.bearerToken)

        val vaultEmpty = FakeVault()
        RemoteMcpConfigStore.secretVault = vaultEmpty
        val legacyOnly = RemoteMcpConfigStore.openFromVault(
            listOf(config(token = "legacy-inline"))
        ).single()
        assertEquals("legacy-inline", legacyOnly.bearerToken)

        val nothing = RemoteMcpConfigStore.openFromVault(listOf(config())).single()
        assertEquals("", nothing.bearerToken)
    }

    @Test
    fun unreadableVaultDegradesToEmptyNeverToWeakerStorage() {
        val broken = object : com.clawbot.ai.util.SecretStore {
            override fun putSecret(name: String, value: String) =
                throw IllegalStateException("keystore down")
            override fun getSecret(name: String): String? =
                throw IllegalStateException("keystore down")
            override fun removeSecret(name: String) =
                throw IllegalStateException("keystore down")
        }
        RemoteMcpConfigStore.secretVault = broken
        try {
            // No legacy inline value to fall back to: token becomes empty,
            // never a raw payload from anywhere.
            val opened = RemoteMcpConfigStore.openFromVault(listOf(config())).single()
            assertEquals("", opened.bearerToken)
        } finally {
            RemoteMcpConfigStore.secretVault = null
        }
    }

    @Test
    fun sealFailurePropagatesInsteadOfWritingInlineSecrets() = withVault { vault ->
        vault.failWrites = true
        val error = org.junit.Assert.assertThrows(IllegalStateException::class.java) {
            RemoteMcpConfigStore.sealIntoVault(listOf(config(token = "secret")))
        }
        assertTrue(error.message.orEmpty().contains("keystore"))
    }

    @Test
    fun legacyMigrationFlowEndsWithVaultOnlyState() = withVault { vault ->
        // 1. Legacy index: plaintext token inline.
        val legacy = listOf(config(token = "legacy-token"))
        // 2. Listing opens the value (inline passes through).
        val opened = RemoteMcpConfigStore.openFromVault(legacy).single()
        assertEquals("legacy-token", opened.bearerToken)
        // 3. The migration save seals it and rewrites JSON without secrets.
        val rewritten = RemoteMcpConfigStore.sealIntoVault(listOf(opened)).single()
        assertEquals("", rewritten.bearerToken)
        assertEquals("legacy-token", vault.values["remote_mcp_bearer:srv"])
        // 4. Subsequent listings read from the vault only.
        val later = RemoteMcpConfigStore.openFromVault(listOf(rewritten)).single()
        assertEquals("legacy-token", later.bearerToken)
    }

    @Test
    fun decodeServersJsonKeepsInlineValuesForMigration() {
        // decode stays a pure parser; vault opening happens in listServers().
        val configs = RemoteMcpConfigStore.decodeServersJson(
            """[
              {
                "id":"legacy",
                "name":"Legacy",
                "endpointUrl":"https://example.com/mcp",
                "bearerToken":"legacy-plain",
                "enabled":true
              }
            ]""".trimIndent()
        )
        assertEquals("legacy-plain", configs.single().bearerToken)
    }
}
