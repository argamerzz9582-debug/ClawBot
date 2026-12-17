package com.clawbot.ai.selfmanage

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillPluginManagerTest {
    private class RecordingRunner : PackageInstallRunner {
        val batches = mutableListOf<List<String>>()
        var result: Pair<Boolean, String> = true to "installed"
        override suspend fun install(packages: List<String>): Pair<Boolean, String> {
            batches += packages
            return result
        }
    }

    private class Harness {
        val store = InMemorySkillPluginStore()
        val runner = RecordingRunner()
        val manager = SkillPluginManager(store = store, packageRunner = runner)
    }

    private fun expectInvalid(block: () -> Unit): String {
        val error = runCatching(block).exceptionOrNull()
        assertTrue("expected IllegalArgumentException", error is IllegalArgumentException)
        return error!!.message.orEmpty()
    }

    private fun skillManifest(name: String = "good_name", dependencies: List<String> = emptyList()) =
        SkillManifest(name = name, version = "1.0.0", description = "does things", dependencies = dependencies)

    @Test
    fun `create validates the manifest name and rejects duplicates`() {
        val h = Harness()
        val bad = expectInvalid { h.manager.createSkill(skillManifest(name = "Bad Name")) }
        assertTrue(bad, bad.contains("name must match"))
        val record = h.manager.createSkill(skillManifest())
        assertEquals("good_name", record.manifest.name)
        assertTrue(record.enabled)
        val duplicate = expectInvalid { h.manager.createSkill(skillManifest()) }
        assertTrue(duplicate, duplicate.contains("already exists"))
        assertTrue(h.manager.listSkills().size == 1)
    }

    @Test
    fun `install skill resolves declared dependencies before recording`() = runBlocking {
        val h = Harness()
        val record = h.manager.installSkill(
            skillManifest(dependencies = listOf("npm:helper-lib", "apt:jq", "plain-lib")),
            source = "installed",
        )
        assertEquals("installed", record.source)
        // One install call per ecosystem, each a space-joined prefixed list:
        // npm batch carries both npm:helper-lib and unprefixed plain-lib.
        assertEquals(2, h.runner.batches.size)
        val flat = h.runner.batches.flatten().joinToString(" ")
        assertTrue(flat, flat.contains("npm:helper-lib"))
        assertTrue(flat, flat.contains("npm:plain-lib"))
        assertTrue(flat, flat.contains("apt:jq"))
        assertNotNull(h.manager.getSkill("good_name"))
    }

    @Test
    fun `toggle and remove round trip for skills`() {
        val h = Harness()
        h.manager.createSkill(skillManifest())
        val disabled = h.manager.toggleSkill("good_name", false)
        assertFalse(disabled.enabled)
        val removed = h.manager.removeSkill("good_name")
        assertEquals("good_name", removed.manifest.name)
        assertNull(h.manager.getSkill("good_name"))
        val missing = expectInvalid { h.manager.toggleSkill("ghost", true) }
        assertTrue(missing, missing.contains("no skill matches"))
        h.manager.restore(removed)
        assertNotNull(h.manager.getSkill("good_name"))
    }

    @Test
    fun `install plugin validates runtime and resolves dependencies`() = runBlocking {
        val h = Harness()
        val badRuntime = expectInvalid {
            runBlocking {
                h.manager.installPlugin(PluginManifest(name = "p", runtime = "cobol"))
            }
        }
        assertTrue(badRuntime, badRuntime.contains("runtime must be one of"))
        val record = h.manager.installPlugin(
            PluginManifest(
                name = "my_plugin",
                version = "1.0.0",
                runtime = "node",
                entry = "server.js",
                dependencies = listOf("npm:@scope/pkg", "pip:helper-lib", "apt:jq"),
            ),
        )
        assertEquals("installed", record.status)
        assertTrue(record.enabled)
        assertEquals(3, h.runner.batches.size)
        val flat = h.runner.batches.flatten().joinToString(" ")
        assertTrue(flat, flat.contains("npm:@scope/pkg"))
        assertTrue(flat, flat.contains("pip:helper-lib"))
        assertTrue(flat, flat.contains("apt:jq"))
        val duplicate = expectInvalid {
            runBlocking { h.manager.installPlugin(PluginManifest(name = "my_plugin")) }
        }
        assertTrue(duplicate, duplicate.contains("already exists"))
    }

    @Test
    fun `plugin toggle update remove and restore round trip`() = runBlocking {
        val h = Harness()
        h.manager.installPlugin(PluginManifest(name = "my_plugin", version = "1.0.0"))
        val disabled = h.manager.togglePlugin("my_plugin", false)
        assertFalse(disabled.enabled)
        assertEquals("disabled", disabled.status)
        val reEnabled = h.manager.togglePlugin("my_plugin", true)
        assertTrue(reEnabled.enabled)
        assertEquals("installed", reEnabled.status)
        val updated = h.manager.updatePlugin("my_plugin", PluginManifest(name = "my_plugin", version = "1.1.0"))
        assertEquals("1.1.0", updated.manifest.version)
        val rename = expectInvalid {
            runBlocking { h.manager.updatePlugin("my_plugin", PluginManifest(name = "other_name", version = "2.0.0")) }
        }
        assertTrue(rename, rename.contains("cannot rename"))
        val removed = h.manager.removePlugin("my_plugin")
        assertNull(h.manager.getPlugin("my_plugin"))
        h.manager.restore(removed)
        assertNotNull(h.manager.getPlugin("my_plugin"))
    }

    @Test
    fun `state survives through the store payload`() {
        val store = InMemorySkillPluginStore()
        val first = SkillPluginManager(store = store, packageRunner = RecordingRunner())
        first.createSkill(skillManifest(name = "persisted"))
        val second = SkillPluginManager(store = store, packageRunner = RecordingRunner())
        assertNotNull(second.getSkill("persisted"))
        assertTrue(store.read().contains("persisted"))
    }
}
