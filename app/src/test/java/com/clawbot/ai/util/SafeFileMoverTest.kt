package com.clawbot.ai.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SafeFileMoverTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun assertRejects(block: () -> Unit, needle: String) {
        try {
            block()
            fail("expected rejection containing: $needle")
        } catch (error: IllegalArgumentException) {
            assertTrue(
                "message '${error.message}' should contain '$needle'",
                error.message.orEmpty().contains(needle)
            )
        }
    }

    @Test
    fun rejectsIdenticalCanonicalPaths() {
        val file = tmp.newFile("same.txt").apply { writeText("data") }
        assertRejects({ SafeFileMover.move(file, File(file.absolutePath)) }, "same path")
        val dir = tmp.newFolder("samedir")
        assertRejects({ SafeFileMover.move(dir, File(dir.canonicalPath)) }, "same path")
    }

    @Test
    fun rejectsTargetInsideSource() {
        val source = tmp.newFolder("outer")
        File(source, "child.txt").writeText("x")
        assertRejects(
            { SafeFileMover.move(source, File(source, "inner")) },
            "inside the source"
        )
        assertTrue(File(source, "child.txt").exists())
    }

    @Test
    fun rejectsSourceInsideTarget() {
        val target = tmp.newFolder("outer2")
        val source = File(target, "child").apply { mkdirs() }
        File(source, "a.txt").writeText("a")
        assertRejects(
            { SafeFileMover.move(source, target) },
            "inside the target"
        )
        assertTrue(File(source, "a.txt").exists())
    }

    @Test
    fun rejectsMissingSourceAndExistingTargetWithoutOverwrite() {
        val missing = File(tmp.root, "missing.txt")
        val target = File(tmp.root, "target.txt")
        assertRejects({ SafeFileMover.move(missing, target) }, "does not exist")
        val source = tmp.newFile("src.txt").apply { writeText("s") }
        target.writeText("t")
        assertRejects({ SafeFileMover.move(source, target) }, "already exists")
        assertEquals("s", source.readText())
        assertEquals("t", target.readText())
    }

    @Test
    fun movesFilePreservingContent() {
        val source = tmp.newFile("file.txt").apply { writeText("payload") }
        val target = File(tmp.root, "moved.txt")
        SafeFileMover.move(source, target)
        assertEquals("payload", target.readText())
        assertFalse(source.exists())
    }

    @Test
    fun movesDirectoryTree() {
        val source = tmp.newFolder("tree")
        File(source, "nested").mkdirs()
        File(source, "nested/deep.txt").writeText("deep")
        val target = File(tmp.root, "tree-moved")
        SafeFileMover.move(source, target)
        assertEquals("deep", File(target, "nested/deep.txt").readText())
        assertFalse(source.exists())
    }

    @Test
    fun overwriteReplacesExistingTarget() {
        val source = tmp.newFile("new.txt").apply { writeText("new") }
        val target = File(tmp.root, "existing.txt").apply { writeText("old") }
        SafeFileMover.move(source, target, overwrite = true)
        assertEquals("new", target.readText())
        assertFalse(source.exists())
    }

    @Test
    fun stagedCopyFallbackCompletesAndRemovesSource() {
        // Directly exercise the cross-device branch: copy to a staging sibling,
        // verify, rename into place, then delete the source.
        val sourceDir = tmp.newFolder("fallback-src")
        File(sourceDir, "nested").mkdirs()
        File(sourceDir, "nested/data.txt").writeText("fallback")
        val target = File(tmp.root, "fallback-target")
        SafeFileMover.moveViaCopy(sourceDir, target, overwrite = false)
        assertEquals("fallback", File(target, "nested/data.txt").readText())
        assertFalse(sourceDir.exists())
        // Staging artifacts never survive a successful move.
        val leftovers = tmp.root.listFiles()?.filter { it.name.startsWith(".fallback-target.move-") }.orEmpty()
        assertTrue("no staging leftovers expected", leftovers.isEmpty())
    }

    @Test
    fun stagedCopyFallbackHonorsOverwriteAndCleansStagingOnFailure() {
        val source = tmp.newFile("fb-src.txt").apply { writeText("new") }
        val target = File(tmp.root, "fb-target.txt").apply { writeText("old") }
        SafeFileMover.moveViaCopy(source, target, overwrite = true)
        assertEquals("new", target.readText())
        assertFalse(source.exists())

        val source2 = tmp.newFile("fb-src2.txt").apply { writeText("keep") }
        val target2 = File(tmp.root, "fb-target2.txt").apply { writeText("existing") }
        try {
            SafeFileMover.moveViaCopy(source2, target2, overwrite = false)
            fail("expected overwrite rejection")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message.orEmpty().contains("already exists"))
        }
        assertEquals("existing", target2.readText())
        assertEquals("keep", source2.readText())
    }

    @Test
    fun pathContainmentHelpersBehave() {
        assertTrue(SafeFileMover.isWithin("/a/b/c", "/a/b"))
        assertFalse(SafeFileMover.isWithin("/a/bc", "/a/b"))
        assertFalse(SafeFileMover.isWithin("/a/b", "/a/b"))
    }
}
