package com.clawbot.ai.selfmanage

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class McpRegistryServiceTest {
    private class InMemoryStore : McpRegistryStore {
        var payload: String = "[]"
        override fun read(): String = payload
        override fun write(payload: String) {
            this.payload = payload
        }
    }

    private class FakeInstaller : McpInstallRunner {
        override suspend fun install(entry: McpServerEntry): Pair<Boolean, String> =
            true to "installed ${entry.name}"
    }

    private class FakeConnector(private val tools: List<McpToolInfo>) : McpConnector {
        var lastEnv: Map<String, String> = emptyMap()
        var healthy: Boolean = true
        override suspend fun check(entry: McpServerEntry, env: Map<String, String>): McpHealthResult {
            lastEnv = env
            return if (healthy) {
                McpHealthResult(healthy = true, tools = tools)
            } else {
                McpHealthResult(healthy = false, error = "connection refused")
            }
        }
    }

    private fun service(
        store: InMemoryStore = InMemoryStore(),
        connector: McpConnector = FakeConnector(emptyList()),
    ): McpRegistryService = McpRegistryService(
        store = store,
        connector = connector,
        installer = FakeInstaller(),
        resolveEnv = { keys -> keys.associateWith { "secret-$it" } },
    )

    @Test
    fun `register validates name transport and command`() = runBlocking {
        val svc = service()
        val badName = svc.register(name = "Bad Name!", transport = "http", command = "x", args = emptyList())
        assertFalse(badName.ok); assertTrue(badName.reason!!.contains("name"))
        val badTransport = svc.register(name = "good_name", transport = "carrier-pigeon", command = "x", args = emptyList())
        assertFalse(badTransport.ok); assertTrue(badTransport.reason!!.contains("transport"))
        val badStdio = svc.register(name = "good_name", transport = "stdio", command = "", args = emptyList())
        assertFalse(badStdio.ok)
        val badUrl = svc.register(name = "good_name", transport = "http", command = "", url = "nope")
        assertFalse(badUrl.ok); assertTrue(badUrl.reason!!.contains("url"))
    }

    @Test
    fun `http registerAndTest stores health and tools`() = runBlocking {
        val store = InMemoryStore()
        val connector = FakeConnector(listOf(McpToolInfo("echo_tool", "echoes")))
        val svc = service(store, connector)
        val result = svc.registerAndTest(
            name = "demo",
            transport = "http",
            command = null,
            args = emptyList(),
            url = "http://127.0.0.1:3999/mcp",
            env = mapOf("AUTH" to "secret-token"),
            tools = listOf("echo_tool"),
        )
        assertTrue(result.ok)
        assertTrue(result.healthy)
        assertTrue(result.tools.any { it.name == "echo_tool" })
        assertEquals("secret-token", connector.lastEnv["AUTH"])
        // Registry persistence must never contain the secret.
        assertFalse(store.payload.contains("secret-token"))
        assertTrue(store.payload.contains("\"name\":\"demo\""))
    }

    @Test
    fun `stdio registerAndTest does not run http connector`() = runBlocking {
        val connector = FakeConnector(listOf(McpToolInfo("t", "")))
        val svc = service(connector = connector)
        val result = svc.registerAndTest(
            name = "local_tool",
            transport = "stdio",
            command = "npx",
            args = listOf("-y", "@scope/pkg"),
        )
        assertTrue(result.ok)
        assertTrue(result.healthy)
        assertTrue(result.tools.any { it.name == "t" })
    }

    @Test
    fun `failed health check still records the server as unhealthy`() = runBlocking {
        val connector = FakeConnector(emptyList()).apply { healthy = false }
        val svc = service(connector = connector)
        val result = svc.registerAndTest(
            name = "broken",
            transport = "http",
            command = null,
            url = "http://127.0.0.1:1/mcp",
        )
        assertFalse(result.ok)
        assertTrue(result.reason!!.contains("not reachable"))
        assertEquals("broken", svc.list().single().name)
        assertFalse(svc.list().single().healthy)
    }

    @Test
    fun `toggle remove and restore round trip`() = runBlocking {
        val svc = service()
        svc.register(name = "m", transport = "stdio", command = "run-m", args = emptyList())
        assertTrue(svc.toggle("m", false).ok)
        assertFalse(svc.get("m")!!.enabled)
        assertTrue(svc.toggle("m", true).ok)
        assertTrue(svc.remove("m").ok)
        assertTrue(svc.get("m") == null)
        assertTrue(svc.restore("m").ok)
        assertTrue(svc.get("m") != null)
        val duplicate = svc.register(name = "m", transport = "stdio", command = "x", args = emptyList())
        assertFalse(duplicate.ok); assertTrue(duplicate.reason!!.contains("duplicate"))
    }

    @Test
    fun `installAndStart only applies to stdio and returns summary`() = runBlocking {
        val svc = service()
        svc.register(name = "m", transport = "stdio", command = "npx", args = listOf("-y", "pkg"))
        svc.register(name = "h", transport = "http", command = null, url = "http://127.0.0.1:9/mcp")
        val result = svc.installAndStart("m")
        assertTrue(result.ok)
        assertTrue(result.tools.any { it.name.startsWith("mcp_tool:") })
        val httpInstall = svc.installAndStart("h")
        assertTrue(httpInstall.ok)
        assertTrue(httpInstall.tools.isEmpty())
    }

    @Test
    fun `enabled tool catalog excludes disabled and malformed entries`() = runBlocking {
        val store = InMemoryStore().apply {
            payload = """[
                {"name":"on","transport":"stdio","command":"c","args":[],"envKeys":[],
                 "tools":["alpha","beta"],"toolSchemas":{"alpha":{}},"enabled":true,
                 "healthy":true,"lastError":null,"removedAt":null},
                {"name":"off","transport":"stdio","command":"c","args":[],"envKeys":[],
                 "tools":["gamma"],"toolSchemas":{},"enabled":false,
                 "healthy":false,"lastError":null,"removedAt":null},
                "corrupted-entry"
            ]"""
        }
        val svc = service(store = store)
        assertEquals(listOf("alpha", "beta"), svc.enabledToolCatalog())
    }
}
