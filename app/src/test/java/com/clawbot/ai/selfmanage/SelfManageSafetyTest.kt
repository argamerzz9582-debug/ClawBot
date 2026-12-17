package com.clawbot.ai.selfmanage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfManageSafetyTest {
    private fun action(
        kind: String = "ubuntu_exec",
        level: DangerLevel = DangerLevel.DANGEROUS,
        inverseKind: String = "",
        inversePayload: String = "",
    ) = AuditAction(
        kind = kind,
        target = "subject",
        summary = "test action",
        level = level,
        inverseKind = inverseKind,
        inversePayload = inversePayload,
    )

    @Test
    fun `gate allows safe reads always`() {
        val gate = PermissionGate(InMemoryPermissionModeStore(PermissionMode.ASK_BEFORE_DANGEROUS))
        val decision = gate.decide(action(kind = "mcp_list", level = DangerLevel.SAFE))
        assertEquals(GateDecision.ALLOW, decision)
    }

    @Test
    fun `gate requires confirmation for dangerous actions in ask mode`() {
        val gate = PermissionGate(InMemoryPermissionModeStore(PermissionMode.ASK_BEFORE_DANGEROUS))
        assertEquals(GateDecision.REQUIRE_CONFIRMATION, gate.decide(action(kind = "ubuntu_exec")))
        assertEquals(GateDecision.REQUIRE_CONFIRMATION, gate.decide(action(kind = "app_update_setting")))
    }

    @Test
    fun `gate allows dangerous actions in autonomous mode`() {
        val gate = PermissionGate(InMemoryPermissionModeStore(PermissionMode.AUTONOMOUS))
        assertEquals(GateDecision.ALLOW, gate.decide(action(kind = "ubuntu_exec")))
    }

    @Test
    fun `mode store persists the selected mode`() {
        val store = InMemoryPermissionModeStore()
        assertEquals(PermissionMode.ASK_BEFORE_DANGEROUS, store.get())
        store.set(PermissionMode.AUTONOMOUS)
        assertEquals(PermissionMode.AUTONOMOUS, store.get())
    }

    @Test
    fun `audit records entries and marks them undone`() {
        val audit = AuditLog(InMemoryAuditLogStore())
        val entry = audit.record(
            action(
                kind = "app_setting_update",
                inverseKind = "setting_restore",
                inversePayload = "medium",
            ),
        )
        assertEquals("app_setting_update", entry.kind)
        assertFalse(entry.undone)
        assertEquals(entry.id, audit.get(entry.id)!!.id)
        val list = audit.list()
        assertEquals(entry.id, list.last().id)
        val undone = audit.markUndone(entry.id)
        assertNotNull(undone)
        assertTrue(undone!!.undone)
        assertTrue(audit.get(entry.id)!!.undone)
        assertEquals(null, audit.markUndone("missing-id"))
    }

    @Test
    fun `audit caps retained history at capacity`() {
        val store = InMemoryAuditLogStore()
        val audit = AuditLog(store, capacity = 5)
        repeat(12) { audit.record(action(kind = "ubuntu_exec", inversePayload = "p$it")) }
        assertEquals(5, audit.list().size)
        // Newest entries survive; the oldest were dropped.
        assertEquals("p11", audit.list().last().inversePayload)
        assertEquals("p7", audit.list().first().inversePayload)
    }

    @Test
    fun `inverse payload is bounded`() {
        val audit = AuditLog(InMemoryAuditLogStore())
        val big = "x".repeat(AuditLog.INVERSE_PAYLOAD_MAX + 500)
        val entry = audit.record(action(inversePayload = big))
        assertEquals(AuditLog.INVERSE_PAYLOAD_MAX, entry.inversePayload.length)
    }
}
