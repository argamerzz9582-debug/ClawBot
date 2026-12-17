package com.clawbot.ai.selfmanage

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/** Manifest schema for a reusable agent skill. */
@Serializable
data class SkillManifest(
    val name: String,
    val version: String = "1.0.0",
    val description: String = "",
    val permissions: List<String> = emptyList(),
    val entry: String = "",
    /** npm:/pip:/apt: prefixed package names (unprefixed defaults to npm). */
    val dependencies: List<String> = emptyList(),
    val triggers: List<String> = emptyList(),
)

/** Manifest schema for a plugin (node / python / shell runtime). */
@Serializable
data class PluginManifest(
    val name: String,
    val version: String = "1.0.0",
    val description: String = "",
    val runtime: String = "node",
    val entry: String = "",
    val dependencies: List<String> = emptyList(),
    /** Explicit install command (run inside Ubuntu); optional if deps suffice. */
    val installCommand: String = "",
)

@Serializable
data class SkillRecord(
    val id: String,
    val manifest: SkillManifest,
    val enabled: Boolean = true,
    val source: String = "created",
    val content: String = "",
    val updatedAt: Long = 0L,
)

@Serializable
data class PluginRecord(
    val id: String,
    val manifest: PluginManifest,
    val enabled: Boolean = true,
    val status: String = "unknown",
    val lastError: String = "",
    val updatedAt: Long = 0L,
)

@Serializable
data class SkillPluginState(
    val skills: List<SkillRecord> = emptyList(),
    val plugins: List<PluginRecord> = emptyList(),
)

interface SkillPluginStore {
    fun read(): String
    fun write(payload: String)
}

class InMemorySkillPluginStore : SkillPluginStore {
    @Volatile
    private var payload: String = "{}"
    override fun read(): String = payload
    override fun write(payload: String) {
        this.payload = payload
    }
}

/**
 * Installs OS/toolchain packages (or runs an explicit install command)
 * inside the Ubuntu environment. Returns (success, log tail) — log must
 * never contain secret values.
 */
fun interface PackageInstallRunner {
    suspend fun install(packages: List<String>): Pair<Boolean, String>
}

/**
 * Unified manager for the agent's own Skills and Plugins: install, create,
 * update, enable/disable, remove — with dependency resolution through
 * [PackageInstallRunner] (npm/pip/apt inside Ubuntu). Persisted as one JSON
 * document; mutations return inverse data for the shared [AuditLog].
 */
class SkillPluginManager(
    private val store: SkillPluginStore,
    private val packageRunner: PackageInstallRunner,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()

    // ---- skills ----

    fun listSkills(): List<SkillRecord> = synchronized(lock) { decode().skills }

    fun getSkill(idOrName: String): SkillRecord? =
        listSkills().firstOrNull { it.id == idOrName || it.manifest.name == idOrName }

    fun createSkill(manifest: SkillManifest, content: String = "", source: String = "created"): SkillRecord {
        validateManifestName(manifest.name)
        synchronized(lock) {
            val state = decode()
            require(state.skills.none { it.manifest.name == manifest.name }) {
                "a skill named '${manifest.name}' already exists"
            }
            val record = SkillRecord(
                id = newId(),
                manifest = manifest,
                enabled = true,
                source = source,
                content = content,
                updatedAt = now(),
            )
            encode(state.copy(skills = state.skills + record))
            return record
        }
    }

    /** Installs declared dependencies, then records the skill. */
    suspend fun installSkill(manifest: SkillManifest, source: String, content: String = ""): SkillRecord {
        requireResolved(manifest.dependencies)
        return createSkill(manifest, content, source)
    }

    fun toggleSkill(idOrName: String, enabled: Boolean): SkillRecord {
        synchronized(lock) {
            val state = decode()
            val index = state.skills.indexOfFirst { it.id == idOrName || it.manifest.name == idOrName }
            require(index >= 0) { "no skill matches '$idOrName'" }
            val updated = state.skills[index].copy(enabled = enabled, updatedAt = now())
            val next = state.skills.toMutableList().also { it[index] = updated }
            encode(state.copy(skills = next))
            return updated
        }
    }

    fun removeSkill(idOrName: String): SkillRecord {
        val record = getSkill(idOrName) ?: throw IllegalArgumentException("no skill matches '$idOrName'")
        synchronized(lock) {
            val state = decode()
            encode(state.copy(skills = state.skills.filterNot { it.id == record.id }))
        }
        return record
    }

    // ---- plugins ----

    fun listPlugins(): List<PluginRecord> = synchronized(lock) { decode().plugins }

    fun getPlugin(idOrName: String): PluginRecord? =
        listPlugins().firstOrNull { it.id == idOrName || it.manifest.name == idOrName }

    /**
     * Resolves dependencies (npm/pip/apt) and any explicit install command,
     * then persists the plugin as installed.
     */
    suspend fun installPlugin(manifest: PluginManifest): PluginRecord {
        validateManifestName(manifest.name)
        require(manifest.runtime in SUPPORTED_RUNTIMES) {
            "runtime must be one of $SUPPORTED_RUNTIMES (got '${manifest.runtime}')"
        }
        val (ok, log) = resolvePackages(manifest.dependencies)
        var installOk = ok
        var installLog = log
        if (installOk && manifest.installCommand.isNotBlank()) {
            val ran = runCatching { packageRunner.install(listOf(manifest.installCommand)) }
                .getOrDefault(false to "install command failed to run")
            installOk = ran.first
            installLog = ran.second
        }
        synchronized(lock) {
            val state = decode()
            require(state.plugins.none { it.manifest.name == manifest.name }) {
                "a plugin named '${manifest.name}' already exists"
            }
            val record = PluginRecord(
                id = newId(),
                manifest = manifest,
                enabled = installOk,
                status = if (installOk) "installed" else "unhealthy",
                lastError = if (installOk) "" else shorten(installLog),
                updatedAt = now(),
            )
            encode(state.copy(plugins = state.plugins + record))
            return record
        }
    }

    fun togglePlugin(idOrName: String, enabled: Boolean): PluginRecord {
        synchronized(lock) {
            val state = decode()
            val index = state.plugins.indexOfFirst { it.id == idOrName || it.manifest.name == idOrName }
            require(index >= 0) { "no plugin matches '$idOrName'" }
            val updated = state.plugins[index].copy(
                enabled = enabled,
                status = when {
                    !enabled -> "disabled"
                    else -> state.plugins[index].status.let { if (it == "disabled") "installed" else it }
                },
                updatedAt = now(),
            )
            val next = state.plugins.toMutableList().also { it[index] = updated }
            encode(state.copy(plugins = next))
            return updated
        }
    }

    /** Re-resolves dependencies when the manifest version changes. */
    suspend fun updatePlugin(idOrName: String, newManifest: PluginManifest): PluginRecord {
        val existing = getPlugin(idOrName) ?: throw IllegalArgumentException("no plugin matches '$idOrName'")
        require(existing.manifest.name == newManifest.name) {
            "update cannot rename '${existing.manifest.name}' to '${newManifest.name}'"
        }
        if (existing.manifest.version == newManifest.version &&
            existing.manifest.dependencies == newManifest.dependencies &&
            existing.manifest.installCommand == newManifest.installCommand
        ) {
            return existing
        }
        val (ok, log) = resolvePackages(newManifest.dependencies)
        synchronized(lock) {
            val state = decode()
            val index = state.plugins.indexOfFirst { it.id == existing.id }
            val updated = existing.copy(
                manifest = newManifest,
                enabled = ok,
                status = if (ok) "installed" else "unhealthy",
                lastError = if (ok) "" else shorten(log),
                updatedAt = now(),
            )
            val next = state.plugins.toMutableList().also { it[index] = updated }
            encode(state.copy(plugins = next))
            return updated
        }
    }

    fun removePlugin(idOrName: String): PluginRecord {
        val record = getPlugin(idOrName) ?: throw IllegalArgumentException("no plugin matches '$idOrName'")
        synchronized(lock) {
            val state = decode()
            encode(state.copy(plugins = state.plugins.filterNot { it.id == record.id }))
        }
        return record
    }

    /** Restores a removed record (audit undo). */
    fun restore(record: Any) {
        synchronized(lock) {
            when (record) {
                is SkillRecord -> {
                    val state = decode()
                    require(state.skills.none { it.id == record.id || it.manifest.name == record.manifest.name }) {
                        "a skill named '${record.manifest.name}' already exists"
                    }
                    encode(state.copy(skills = state.skills + record))
                }
                is PluginRecord -> {
                    val state = decode()
                    require(state.plugins.none { it.id == record.id || it.manifest.name == record.manifest.name }) {
                        "a plugin named '${record.manifest.name}' already exists"
                    }
                    encode(state.copy(plugins = state.plugins + record))
                }
                else -> throw IllegalArgumentException("unsupported restore type")
            }
        }
    }

    // ---- dependency resolution ----

    /**
     * Groups dependency strings by ecosystem (npm:/pip:/apt: prefix,
     * unprefixed -> npm) and installs each group. Returns (ok, log).
     */
    suspend fun resolvePackages(dependencies: List<String>): Pair<Boolean, String> {
        if (dependencies.isEmpty()) return true to ""
        val groups = linkedMapOf(
            "npm" to mutableListOf<String>(),
            "pip" to mutableListOf<String>(),
            "apt" to mutableListOf<String>(),
        )
        dependencies.forEach { raw ->
            val dep = raw.trim()
            when {
                dep.startsWith("npm:") -> groups.getValue("npm") += dep.removePrefix("npm:")
                dep.startsWith("pip:") -> groups.getValue("pip") += dep.removePrefix("pip:")
                dep.startsWith("apt:") -> groups.getValue("apt") += dep.removePrefix("apt:")
                else -> groups.getValue("npm") += dep
            }
        }
        val logs = mutableListOf<String>()
        for ((ecosystem, packages) in groups) {
            if (packages.isEmpty()) continue
            val prefixed = when (ecosystem) {
                "npm" -> packages.joinToString(" ") { "npm:$it" }
                "pip" -> packages.joinToString(" ") { "pip:$it" }
                else -> packages.joinToString(" ") { "apt:$it" }
            }
            val (ok, log) = runCatching { packageRunner.install(listOf(prefixed)) }
                .getOrDefault(false to "$ecosystem install failed to run")
            logs += "[$ecosystem] ${if (ok) "ok" else "failed"}${if (log.isNotBlank()) ": ${log.take(200)}" else ""}"
            if (!ok) return false to logs.joinToString("\n")
        }
        return true to logs.joinToString("\n")
    }

    private suspend fun requireResolved(dependencies: List<String>) {
        val (ok, log) = resolvePackages(dependencies)
        require(ok) { "dependency installation failed: $log" }
    }

    private fun validateManifestName(name: String) {
        require(name.matches(McpRegistryService.NAME_PATTERN)) {
            "name must match [a-z0-9][a-z0-9_-]* (got '$name')"
        }
    }

    private fun decode(): SkillPluginState =
        runCatching { json.decodeFromString<SkillPluginState>(store.read()) }
            .getOrDefault(SkillPluginState())

    private fun encode(state: SkillPluginState) {
        store.write(json.encodeToString(state))
    }

    companion object {
        val SUPPORTED_RUNTIMES = setOf("node", "python", "shell")
        internal fun shorten(text: String, max: Int = 300): String =
            text.replace('\u0000', ' ').trim().take(max)
    }
}
