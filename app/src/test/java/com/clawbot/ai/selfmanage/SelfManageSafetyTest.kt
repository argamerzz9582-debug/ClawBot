package com.clawbot.ai.selfmanage

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfManageSafetyTest {
    private class MemoryModeStore(private var mode: PermissionMode) : PermissionModeStore {
        override fun get(): PermissionMode = mode
        override fun set(mode: PermissionMode) {
            this.mode = mode
        }
    }

    private class MemoryAuditStore : AuditLogStore {
        var payload: String = "[]"
        override fun read(): String = payload
        override fun write(payload: String) {
            this.payload = payload
        }
    }

    @Test
    fun `gate allows safe actions always`() {
        val gate = PermissionGate(MemoryModeStore(PermissionMode.ASK_BEFORE_DANGEROUS))
        assertTrue(gate.decide("mcp_register").allowed)
        assertTrue(gate.decide("ubuntu_exec").allowed)
    }

    @Test
    fun `gate confirms only dangerous actions in ask mode`() {
        val gate = PermissionGate(MemoryModeStore(PermissionMode.ASK_BEFORE_DANGEROUS))
        val decision = gate.decide("ubuntu_exec")
        assertFalse(decision.allowed)
        assertEquals("confirmation_required", decision.reason)
        assertNotNull(decision.message)
        assertTrue(PermissionMode.ASK_BEFORE_DANGEROUS.dangerousActions.contains("ubuntu_exec"))
        assertFalse(PermissionMode.ASK_BEFORE_DANGEROUS.dangerousActions.contains("audit_list"))
    }

    @Test
    fun `gate allows dangerous actions in autonomous mode`() {
        val gate = PermissionGate(MemoryModeStore(PermissionMode.AUTONOMOUS))
        val decision = gate.decide("ubuntu_exec")
        assertTrue(decision.allowed)
        assertEquals("allowed", decision.reason)
    }

    @Test
    fun `audit records and undoes inverse payload`() = runBlocking {
        val store = MemoryAuditStore()
        val audit = AuditLog(store)
        val action = audit.record("app_setting_update", mapOf("key" to "terminal_size", "to" to "large", "from" to "medium"))
        assertNotNull(action)
        val list = audit.list(limit = 10)
        assertEquals(action!!.id, list.first().id)
        assertEquals("app_setting_update", list.first().tool)
        val undone = audit.undo(action.id)
        assertEquals("app_setting_update", undone.tool)
        assertEquals("terminal_size", undone.payload["key"])
        assertEquals("large", undone.payload["from"])
        assertEquals("medium", undone.payload["to"])
        val secondUndo = audit.undo(action.id)
        assertEquals("not_found", secondUndo.reason)
    }

    @Test
    fun `audit caps retained history at 500`() {
        val store = MemoryAuditStore()
        val audit = AuditLog(store)
        repeat(520) { audit.record("ubuntu_exec", mapOf("index" to it.toString())) }
        assertEquals(500, audit.list(limit = 1000).size)
        val entries = kotlinx.serialization.json.Json.parseToJsonElement(store.payload)
        assertEquals(500, (entries as kotlinx.serialization.json.JsonArray).size)
    }
}
