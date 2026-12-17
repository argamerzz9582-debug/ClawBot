package com.clawbot.ai.selfmanage

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Permission mode for self-modifying actions. ASK_BEFORE_DANGEROUS is the
 * default: safe reads/queries always run, dangerous actions (installs, MCP
 * registration, setting changes, deletions) ask the user first. AUTONOMOUS
 * ("Power Mode") is an explicit opt-in that executes them directly — both
 * modes audit every executed action.
 */
enum class PermissionMode { ASK_BEFORE_DANGEROUS, AUTONOMOUS }

interface PermissionModeStore {
    fun get(): PermissionMode
    fun set(mode: PermissionMode)
}

class InMemoryPermissionModeStore(
    initial: PermissionMode = PermissionMode.ASK_BEFORE_DANGEROUS,
) : PermissionModeStore {
    @Volatile
    private var mode: PermissionMode = initial
    override fun get(): PermissionMode = mode
    override fun set(mode: PermissionMode) {
        this.mode = mode
    }
}

enum class DangerLevel { SAFE, DANGEROUS }

/** What a tool invocation wants to do; classified for the permission gate. */
data class AuditAction(
    /** e.g. "mcp_register", "skill_install", "app_update_setting". */
    val kind: String,
    /** Primary subject: server name, skill id, setting key … */
    val target: String,
    val summary: String,
    val level: DangerLevel = DangerLevel.DANGEROUS,
    /**
     * Inverse operation descriptor for one-tap undo, e.g.
     * inverseKind="setting_restore" with inversePayload=prior value, or
     * inverseKind="mcp_deregister" with inversePayload=entry JSON.
     */
    val inverseKind: String = "",
    val inversePayload: String = "",
)

@Serializable
data class AuditEntry(
    val id: String,
    val timestampMs: Long,
    val kind: String,
    val target: String,
    val summary: String,
    val level: String,
    val executed: Boolean = true,
    val undone: Boolean = false,
    val inverseKind: String = "",
    val inversePayload: String = "",
)

interface AuditLogStore {
    fun read(): String
    fun write(payload: String)
}

class InMemoryAuditLogStore : AuditLogStore {
    @Volatile
    private var payload: String = "[]"
    override fun read(): String = payload
    override fun write(payload: String) {
        this.payload = payload
    }
}

/**
 * Append-only audit trail of self-modification actions with undo support.
 * Entries never contain secret values — [AuditAction.inversePayload] holds
 * prior non-secret state (old setting values, removed entry JSON …) only.
 */
class AuditLog(
    private val store: AuditLogStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val capacity: Int = MAX_ENTRIES,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()

    fun record(action: AuditAction, executed: Boolean = true): AuditEntry {
        val entry = AuditEntry(
            id = newId(),
            timestampMs = now(),
            kind = action.kind,
            target = action.target,
            summary = action.summary,
            level = action.level.name,
            executed = executed,
            inverseKind = action.inverseKind,
            inversePayload = action.inversePayload.take(INVERSE_PAYLOAD_MAX),
        )
        synchronized(lock) {
            val entries = decode().toMutableList()
            entries.add(entry)
            while (entries.size > capacity) entries.removeAt(0)
            encode(entries)
        }
        return entry
    }

    fun list(): List<AuditEntry> = synchronized(lock) { decode() }

    fun get(id: String): AuditEntry? = list().firstOrNull { it.id == id }

    fun markUndone(id: String): AuditEntry? {
        synchronized(lock) {
            val entries = decode()
            val index = entries.indexOfFirst { it.id == id }
            if (index < 0) return null
            val updated = entries[index].copy(undone = true)
            val next = entries.toMutableList().also { it[index] = updated }
            encode(next)
            return updated
        }
    }

    private fun decode(): List<AuditEntry> =
        runCatching { json.decodeFromString<List<AuditEntry>>(store.read()) }
            .getOrDefault(emptyList())

    private fun encode(entries: List<AuditEntry>) {
        store.write(json.encodeToString(entries))
    }

    companion object {
        const val MAX_ENTRIES = 500
        const val INVERSE_PAYLOAD_MAX = 8_192
    }
}

enum class GateDecision { ALLOW, REQUIRE_CONFIRMATION }

/**
 * Central gate for self-modification. In ASK mode dangerous actions return
 * [GateDecision.REQUIRE_CONFIRMATION] (the agent relays a confirmation
 * question to the user); safe reads always pass. AUTONOMOUS mode passes
 * everything. The caller records the outcome in [AuditLog] either way.
 */
class PermissionGate(private val modeStore: PermissionModeStore) {
    fun decide(action: AuditAction): GateDecision {
        if (modeStore.get() == PermissionMode.AUTONOMOUS) return GateDecision.ALLOW
        return if (action.level == DangerLevel.DANGEROUS) {
            GateDecision.REQUIRE_CONFIRMATION
        } else {
            GateDecision.ALLOW
        }
    }

    fun mode(): PermissionMode = modeStore.get()
}
