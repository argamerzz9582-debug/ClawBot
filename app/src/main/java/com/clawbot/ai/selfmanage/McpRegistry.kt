package com.clawbot.ai.selfmanage

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/** Tool schema surfaced by a connected MCP server (name only is required). */
@Serializable
data class McpToolInfo(
    val name: String,
    val description: String = "",
)

/**
 * One registered MCP server. Persisted as JSON; `envKeys` are NAMES of
 * secrets resolved at connect time — values are never stored in the
 * registry, logged, or returned to tool callers.
 */
@Serializable
data class McpServerEntry(
    val id: String,
    val name: String,
    /** "stdio" (runs inside Ubuntu/Node/Python/uvx/npx) or "http" (remote). */
    val transport: String,
    val command: String = "",
    val args: List<String> = emptyList(),
    val cwd: String = "",
    val url: String = "",
    val envKeys: List<String> = emptyList(),
    val enabled: Boolean = true,
    /** unknown | starting | healthy | unhealthy | disabled */
    val status: String = "unknown",
    val tools: List<McpToolInfo> = emptyList(),
    val lastError: String = "",
    val updatedAt: Long = 0L,
)

/** Registration input (id/status assigned by the service). */
data class McpServerSpec(
    val name: String,
    val transport: String,
    val command: String = "",
    val args: List<String> = emptyList(),
    val cwd: String = "",
    val url: String = "",
    val envKeys: List<String> = emptyList(),
)

/** Result of one health probe: never contains env values. */
data class McpHealthResult(
    val healthy: Boolean,
    val tools: List<McpToolInfo> = emptyList(),
    val error: String = "",
)

/** Persistence seam so the service is unit-testable without Android. */
interface McpRegistryStore {
    fun read(): String
    fun write(payload: String)
}

class InMemoryMcpRegistryStore : McpRegistryStore {
    @Volatile
    private var payload: String = "[]"
    override fun read(): String = payload
    override fun write(payload: String) {
        this.payload = payload
    }
}

/** Health/connect probe seam (HTTP or stdio transports). */
interface McpConnector {
    suspend fun check(entry: McpServerEntry, env: Map<String, String>): McpHealthResult
}

/** Dependency installation seam (npm/pip/apt inside the Ubuntu environment). */
interface McpInstallRunner {
    /** Returns (success, log tail). Log must not contain secret values. */
    suspend fun install(entry: McpServerEntry): Pair<Boolean, String>
}

/**
 * Unified, persistent registry for stdio and remote HTTP MCP servers with
 * the operations the agent drives itself: register, install+start, test,
 * toggle, remove, and a flattened tool catalog for dynamic injection into
 * the active toolset (no app restart required — callers re-read
 * [enabledToolCatalog] per session).
 */
class McpRegistryService(
    private val store: McpRegistryStore,
    private val connector: McpConnector,
    private val installer: McpInstallRunner,
    private val resolveEnv: (List<String>) -> Map<String, String> = { emptyMap() },
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }
    private val lock = Any()

    fun list(): List<McpServerEntry> = synchronized(lock) { decode() }

    fun get(idOrName: String): McpServerEntry? =
        list().firstOrNull { it.id == idOrName || it.name == idOrName }

    /**
     * Validates and persists a new server. Name is unique and slug-shaped;
     * transport-specific fields are required. Throws [IllegalArgumentException]
     * with an actionable message on invalid input.
     */
    fun register(spec: McpServerSpec): McpServerEntry {
        val name = spec.name.trim()
        require(name.matches(NAME_PATTERN)) {
            "name must match [a-z0-9][a-z0-9_-]* (got '${spec.name}')"
        }
        val transport = spec.transport.trim().lowercase()
        require(transport in SUPPORTED_TRANSPORTS) {
            "transport must be one of $SUPPORTED_TRANSPORTS (got '${spec.transport}')"
        }
        synchronized(lock) {
            val entries = decode()
            require(entries.none { it.name == name }) {
                "an MCP server named '$name' is already registered"
            }
            if (transport == TRANSPORT_STDIO) {
                require(spec.command.isNotBlank()) { "stdio servers require a non-blank command" }
            } else {
                val url = spec.url.trim()
                require(url.startsWith("http://") || url.startsWith("https://")) {
                    "http servers require an http(s) url"
                }
            }
            val entry = McpServerEntry(
                id = newId(),
                name = name,
                transport = transport,
                command = spec.command.trim(),
                args = spec.args.map { it.trim() }.filter { it.isNotEmpty() },
                cwd = spec.cwd.trim(),
                url = spec.url.trim(),
                envKeys = spec.envKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                enabled = true,
                status = "unknown",
                updatedAt = now(),
            )
            encode(entries + entry)
            return entry
        }
    }

    /**
     * Installs missing dependencies (stdio only — remote servers need none)
     * and then runs a health probe, persisting status/tools/lastError.
     */
    suspend fun installAndStart(idOrName: String): McpServerEntry {
        val entry = requireEntry(idOrName)
        if (entry.transport == TRANSPORT_STDIO && entry.enabled) {
            val (ok, log) = installer.install(entry)
            if (!ok) {
                return update(entry.id) {
                    it.copy(
                        status = "unhealthy",
                        lastError = shorten("install failed: $log"),
                        updatedAt = now(),
                    )
                }
            }
        }
        return test(entry.id)
    }

    /** Health probe: updates status, tool list, and lastError (no secrets). */
    suspend fun test(idOrName: String): McpServerEntry {
        val entry = requireEntry(idOrName)
        if (!entry.enabled) {
            return update(entry.id) {
                it.copy(status = "disabled", lastError = "", updatedAt = now())
            }
        }
        val env = runCatching { resolveEnv(entry.envKeys) }.getOrDefault(emptyMap())
        val result = runCatching { connector.check(entry, env) }
            .getOrElse { McpHealthResult(healthy = false, error = shorten(it.message ?: "connect failed")) }
        return update(entry.id) {
            it.copy(
                status = if (result.healthy) "healthy" else "unhealthy",
                tools = if (result.healthy) result.tools else emptyList(),
                lastError = if (result.healthy) "" else shorten(result.error),
                updatedAt = now(),
            )
        }
    }

    fun toggle(idOrName: String, enabled: Boolean): McpServerEntry {
        val entry = requireEntry(idOrName)
        return update(entry.id) {
            it.copy(
                enabled = enabled,
                status = if (enabled) "unknown" else "disabled",
                lastError = "",
                updatedAt = now(),
            )
        }
    }

    fun remove(idOrName: String): McpServerEntry {
        val entry = requireEntry(idOrName)
        synchronized(lock) {
            encode(decode().filterNot { it.id == entry.id })
        }
        return entry
    }

    /**
     * Re-inserts a previously removed entry (audit-log undo). Refuses to
     * overwrite an existing id or name.
     */
    fun restore(entry: McpServerEntry): McpServerEntry {
        require(entry.name.matches(NAME_PATTERN)) { "invalid entry name" }
        synchronized(lock) {
            val entries = decode()
            require(entries.none { it.id == entry.id || it.name == entry.name }) {
                "an MCP server with name '${entry.name}' already exists"
            }
            encode(entries + entry.copy(updatedAt = now()))
            return entry
        }
    }

    /**
     * Flattened catalog of tools exposed by enabled+healthy servers — the
     * agent session merges these into its active toolset dynamically.
     */
    fun enabledToolCatalog(): List<Pair<String, McpToolInfo>> =
        list()
            .filter { it.enabled && it.status == "healthy" }
            .flatMap { entry -> entry.tools.map { entry.name to it } }

    private fun requireEntry(idOrName: String): McpServerEntry =
        get(idOrName) ?: throw IllegalArgumentException("no MCP server matches '$idOrName'")

    private fun update(id: String, transform: (McpServerEntry) -> McpServerEntry): McpServerEntry {
        synchronized(lock) {
            val entries = decode()
            val index = entries.indexOfFirst { it.id == id }
            require(index >= 0) { "no MCP server matches '$id'" }
            val updated = transform(entries[index])
            val next = entries.toMutableList().also { it[index] = updated }
            encode(next)
            return updated
        }
    }

    private fun decode(): List<McpServerEntry> =
        runCatching { json.decodeFromString<List<McpServerEntry>>(store.read()) }
            .getOrDefault(emptyList())

    private fun encode(entries: List<McpServerEntry>) {
        store.write(json.encodeToString(entries))
    }

    companion object {
        const val TRANSPORT_STDIO = "stdio"
        const val TRANSPORT_HTTP = "http"
        val SUPPORTED_TRANSPORTS = setOf(TRANSPORT_STDIO, TRANSPORT_HTTP)
        internal val NAME_PATTERN = Regex("[a-z0-9][a-z0-9_-]*")

        /** Error/log text is persisted and shown to users — keep it bounded. */
        internal fun shorten(text: String, max: Int = 300): String =
            text.replace('\u0000', ' ').trim().take(max)
    }
}
