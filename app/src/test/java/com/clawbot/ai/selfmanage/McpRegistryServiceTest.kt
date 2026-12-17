package com.clawbot.ai.selfmanage

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class McpRegistryServiceTest {
    private class FakeInstaller : McpInstallRunner {
        var installs = 0
        override suspend fun install(entry: McpServerEntry): Pair<Boolean, String> {
            installs += 1
            return true to "installed ${entry.name}"
        }
    }

    private class FakeConnector(private val tools: List<McpToolInfo>) : McpConnector {
        var lastEnv: Map<String, String> = emptyMap()
        var checks = 0
        var healthy: Boolean = true
        override suspend fun check(entry: McpServerEntry, env: Map<String, String>): McpHealthResult {
            checks += 1
            lastEnv = env
            return if (healthy) {
                McpHealthResult(healthy = true, tools = tools)
            } else {
                McpHealthResult(healthy = false, error = "connection refused")
            }
        }
    }

    private class Harness {
        val store = InMemoryMcpRegistryStore()
        val installer = FakeInstaller()
        val connector = FakeConnector(listOf(McpToolInfo("echo_tool", "echoes")))
        val service = McpRegistryService(
            store = store,
            connector = connector,
            installer = installer,
            resolveEnv = { keys -> keys.associateWith { "secret-$it" } },
        )
    }

    private fun expectInvalid(block: () -> Unit): String {
        val error = runCatching(block).exceptionOrNull()
        assertNotNull("expected IllegalArgumentException", error)
        assertTrue(error is IllegalArgumentException)
        return error!!.message.orEmpty()
    }

    @Test
    fun `register validates name transport and transport-specific fields`() {
        val h = Harness()
        val badName = expectInvalid {
            h.service.register(McpServerSpec(name = "Bad Name!", transport = "http", url = "http://127.0.0.1:1/mcp"))
        }
        assertTrue(badName, badName.contains("name must match"))
        val badTransport = expectInvalid {
            h.service.register(McpServerSpec(name = "good_name", transport = "carrier-pigeon"))
        }
        assertTrue(badTransport, badTransport.contains("transport must be one of"))
        val badStdio = expectInvalid {
            h.service.register(McpServerSpec(name = "good_name", transport = "stdio", command = ""))
        }
        assertTrue(badStdio, badStdio.contains("stdio servers require"))
        val badUrl = expectInvalid {
            h.service.register(McpServerSpec(name = "good_name", transport = "http", command = "", url = "nope"))
        }
        assertTrue(badUrl, badUrl.contains("http servers require"))
        assertTrue(h.service.list().isEmpty())
    }

    @Test
    fun `http register and test stores health tools and never persists secrets`() = runBlocking {
        val h = Harness()
        val entry = h.service.register(
            McpServerSpec(
                name = "demo",
                transport = "http",
                url = "http://127.0.0.1:3999/mcp",
                envKeys = listOf("AUTH"),
            ),
        )
        assertEquals("unknown", entry.status)
        val tested = h.service.test("demo")
        assertEquals("healthy", tested.status)
        assertTrue(tested.tools.any { it.name == "echo_tool" })
        assertEquals("secret-AUTH", h.connector.lastEnv["AUTH"])
        // Registry persistence must never contain the secret value.
        assertFalse(h.store.read().contains("secret-AUTH"))
        assertTrue(h.store.read().contains("\"name\":\"demo\""))
    }

    @Test
    fun `stdio install and start runs the installer before probing`() = runBlocking {
        val h = Harness()
        h.service.register(
            McpServerSpec(name = "local_tool", transport = "stdio", command = "npx", args = listOf("-y", "@scope/pkg")),
        )
        val started = h.service.installAndStart("local_tool")
        assertEquals(1, h.installer.installs)
        assertEquals("healthy", started.status)
        assertTrue(started.tools.any { it.name == "echo_tool" })
    }

    @Test
    fun `failed health check records unhealthy with the error`() = runBlocking {
        val h = Harness()
        h.connector.healthy = false
        h.service.register(McpServerSpec(name = "broken", transport = "http", url = "http://127.0.0.1:1/mcp"))
        val tested = h.service.test("broken")
        assertEquals("unhealthy", tested.status)
        assertTrue(tested.lastError, tested.lastError.contains("connection refused"))
        assertTrue(tested.tools.isEmpty())
    }

    @Test
    fun `disabled servers are skipped by the probe`() = runBlocking {
        val h = Harness()
        h.service.register(McpServerSpec(name = "off", transport = "http", url = "http://127.0.0.1:1/mcp"))
        h.service.toggle("off", false)
        val tested = h.service.test("off")
        assertEquals("disabled", tested.status)
        assertEquals(0, h.connector.checks)
    }

    @Test
    fun `toggle remove and restore round trip`() {
        val h = Harness()
        val entry = h.service.register(McpServerSpec(name = "m", transport = "stdio", command = "run-m"))
        val disabled = h.service.toggle("m", false)
        assertFalse(disabled.enabled)
        assertEquals("disabled", disabled.status)
        val enabled = h.service.toggle("m", true)
        assertTrue(enabled.enabled)
        h.service.remove("m")
        assertEquals(null, h.service.get("m"))
        val restored = h.service.restore(entry)
        assertEquals("m", restored.name)
        assertNotNull(h.service.get("m"))
        val duplicate = expectInvalid {
            h.service.register(McpServerSpec(name = "m", transport = "stdio", command = "x"))
        }
        assertTrue(duplicate, duplicate.contains("already registered"))
    }

    @Test
    fun `enabled tool catalog only lists enabled healthy servers`() {
        val payload = """[
            {"id":"1","name":"on","transport":"stdio","command":"c","args":[],"cwd":"","url":"",
             "envKeys":[],"enabled":true,"status":"healthy",
             "tools":[{"name":"alpha","description":""},{"name":"beta","description":""}],
             "lastError":"","updatedAt":1},
            {"id":"2","name":"off","transport":"stdio","command":"c","args":[],"cwd":"","url":"",
             "envKeys":[],"enabled":false,"status":"disabled",
             "tools":[{"name":"gamma","description":""}],"lastError":"","updatedAt":1},
            {"id":"3","name":"sick","transport":"http","command":"","args":[],"cwd":"","url":"http://x",
             "envKeys":[],"enabled":true,"status":"unhealthy",
             "tools":[{"name":"delta","description":""}],"lastError":"boom","updatedAt":1}
        ]"""
        val store = object : McpRegistryStore {
            override fun read(): String = payload
            override fun write(payload: String) = Unit
        }
        val service = McpRegistryService(
            store = store,
            connector = FakeConnector(emptyList()),
            installer = FakeInstaller(),
        )
        val catalog = service.enabledToolCatalog()
        assertEquals(listOf("alpha", "beta"), catalog.map { it.second.name })
        assertTrue(catalog.all { it.first == "on" })
    }
}
