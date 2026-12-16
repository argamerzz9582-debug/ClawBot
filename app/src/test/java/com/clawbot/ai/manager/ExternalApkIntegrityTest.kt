package com.clawbot.ai.manager

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = Application::class)
class ExternalApkIntegrityTest {
    private fun tempFile(name: String, content: ByteArray): File {
        val file = File.createTempFile(name, ".tmp")
        file.deleteOnExit()
        file.writeBytes(content)
        return file
    }

    @Test
    fun sha256HexMatchesKnownVector() {
        // NIST vector for "abc".
        val file = tempFile("abc", "abc".toByteArray())
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ApkIntegrity.sha256Hex(file)
        )
    }

    @Test
    fun verifyPassesWhenNoExpectationsAreProvided() {
        val file = tempFile("any", "payload".toByteArray())
        assertNull(ApkIntegrity.verify(file, null, null))
        assertNull(ApkIntegrity.verify(file, "", 0L))
    }

    @Test
    fun verifyAcceptsMatchingDigestAndSize() {
        val file = tempFile("match", "payload".toByteArray())
        val digest = ApkIntegrity.sha256Hex(file)
        assertNotNull(digest)
        assertNull(ApkIntegrity.verify(file, digest!!.uppercase(), file.length()))
    }

    @Test
    fun verifyRejectsSizeMismatch() {
        val file = tempFile("size", "payload".toByteArray())
        val error = ApkIntegrity.verify(file, null, file.length() + 1)
        assertNotNull(error)
        assertTrue(error!!.contains("size mismatch"))
    }

    @Test
    fun verifyRejectsDigestMismatchAndPurgesNothingItself() {
        val file = tempFile("digest", "payload".toByteArray())
        val wrong = "0".repeat(64)
        val error = ApkIntegrity.verify(file, wrong, null)
        assertNotNull(error)
        assertTrue(error!!.contains("sha256 mismatch"))
        // verify never deletes; callers purge on error.
        assertTrue(file.exists())
    }

    @Test
    fun verifyRejectsMalformedExpectedDigest() {
        val file = tempFile("malformed", "payload".toByteArray())
        val error = ApkIntegrity.verify(file, "not-a-digest", null)
        assertNotNull(error)
        assertTrue(error!!.contains("malformed"))
    }

    @Test
    fun verifyRejectsMissingAndEmptyFiles() {
        val missing = File.createTempFile("missing", ".apk").apply { delete() }
        assertTrue(ApkIntegrity.verify(missing, null, null)!!.contains("missing"))
        assertTrue(ApkIntegrity.verify(null, null, null)!!.contains("missing"))
        val empty = tempFile("empty", ByteArray(0))
        assertTrue(ApkIntegrity.verify(empty, null, null)!!.contains("missing"))
    }

    @Test
    fun verifyArchiveRejectsUnreadableArchive() {
        val context = RuntimeEnvironment.getApplication()
        val garbage = tempFile("garbage", "this is not an apk".toByteArray())
        val error = ExternalApkInstaller.verifyArchive(context, garbage)
        assertNotNull(error)
        assertTrue(error!!.contains("unreadable package archive"))
    }
}
