package com.clawbot.ai.selfmanage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillPluginManagerTest {
    private class MemoryStore : SkillPluginStore {
        var payload: String = "{}"
        override fun read(): String = payload
        override fun write(payload: String) {
            this.payload = payload
        }
    }

    private fun manager(store: MemoryStore = MemoryStore()): SkillPluginManager =
        SkillPluginManager(store = store, packageRunner = null)

    @Test
    fun `create validates name and path`() {
        val mgr = manager()
        val bad = mgr.createSkill("Bad Name", "dir", "do things")
        assertFalse(bad.ok); assertTrue(bad.reason!!.contains("name"))
        val escaped = mgr.createSkill("good_name", "no/escape", "x")
        assertFalse(escaped.ok); assertTrue(escaped.reason!!.contains("directory"))
        val ok = mgr.createSkill("good_name", "skills", "do things")
        assertTrue(ok.ok)
        assertNotNull(mgr.getSkill("good_name"))
        val duplicate = mgr.createSkill("good_name", "skills", "again")
        assertFalse(duplicate.ok); assertTrue(duplicate.reason!!.contains("duplicate"))
    }

    @Test
    fun `update remove and restore round trip`() {
        val mgr = manager()
        mgr.createSkill("s1", "skills", "v1")
        val updated = mgr.updateSkill("s1", description = "v2")
        assertTrue(updated.ok)
        assertEquals("v2", mgr.getSkill("s1")!!.description)
        val removed = mgr.removeSkill("s1")
        assertTrue(removed.ok)
        assertNull(mgr.getSkill("s1"))
        assertTrue(mgr.listSkills().any { it.removedAt != null })
        val restored = mgr.restoreSkill("s1")
        assertTrue(restored.ok)
        assertNotNull(mgr.getSkill("s1"))
        val missing = mgr.updateSkill("ghost", description = "x")
        assertFalse(missing.ok)
    }

    @Test
    fun `plugin lifecycle and package resolution`() {
        val mgr = manager()
        val created = mgr.recordPluginInstall(
            name = "my_plugin",
            version = "1.0.0",
            source = "npm:@scope/pkg",
            entryPoint = "server.js",
            packages = listOf("npm:@scope/pkg", "pip:helper-lib", "apt:jq", "plain-lib"),
            manifest = mapOf("name" to "my_plugin"),
            capabilities = listOf("tools"),
        )
        assertTrue(created.ok)
        val plugin = mgr.getPlugin("my_plugin")!!
        assertEquals("1.0.0", plugin.version)
        assertEquals(setOf("@scope/pkg", "helper-lib", "jq", "plain-lib"), plugin.resolvedPackages.toSet())
        assertTrue(plugin.enabled)
        assertTrue(mgr.togglePlugin("my_plugin", false).ok)
        assertFalse(mgr.getPlugin("my_plugin")!!.enabled)
        assertTrue(mgr.updatePlugin("my_plugin", version = "1.1.0").ok)
        assertEquals("1.1.0", mgr.getPlugin("my_plugin")!!.version)
        assertTrue(mgr.removePlugin("my_plugin").ok)
        assertNull(mgr.getPlugin("my_plugin"))
        assertTrue(mgr.restorePlugin("my_plugin").ok)
        assertNotNull(mgr.getPlugin("my_plugin"))
    }

    @Test
    fun `state survives through the store payload`() {
        val store = MemoryStore()
        val first = manager(store)
        first.createSkill("persisted", "skills", "desc")
        val second = manager(store) // same payload = same store
        assertNotNull(second.getSkill("persisted"))
        assertTrue(store.payload.contains("persisted"))
    }
}
