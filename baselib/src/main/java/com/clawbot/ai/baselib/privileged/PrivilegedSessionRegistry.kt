package com.clawbot.ai.baselib.privileged

import java.util.concurrent.ConcurrentHashMap

/** Shell resources belong to both Conversation and ACP Session, and the backend is selected only once when created. */
internal class PrivilegedSessionRegistry {
    data class Binding(val ownerId: String, val acpSessionId: String?, val status: PrivilegedStatus)
    private val bindings = ConcurrentHashMap<String, Binding>()

    fun register(sessionId: String, binding: Binding) {
        check(bindings.putIfAbsent(sessionId, binding) == null) { "session_exists" }
    }

    fun selection(sessionId: String, ownerId: String, acpSessionId: String?): PrivilegedStatus? =
        bindings[sessionId]?.takeIf { it.ownerId == ownerId && it.acpSessionId == acpSessionId }?.status

    fun owns(sessionId: String, binding: Binding): Boolean = bindings[sessionId] == binding
    fun remove(sessionId: String, binding: Binding) { bindings.remove(sessionId, binding) }
    fun remove(sessionId: String) { bindings.remove(sessionId) }
    fun removeProvider(provider: PrivilegedProvider) { bindings.entries.removeAll { it.value.status.provider == provider } }
    fun forSession(acpSessionId: String): Map<String, Binding> = bindings.filterValues { it.acpSessionId == acpSessionId }

}
