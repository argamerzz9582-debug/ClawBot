package com.clawbot.ai.mcp

import android.app.Application
import android.net.Uri
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = Application::class)
class McpFileInboxPersistenceTest {

    @Before
    fun setUp() {
        McpFileInbox.resetForTest()
    }

    @After
    fun tearDown() {
        McpFileInbox.resetForTest()
    }

    private fun context() = RuntimeEnvironment.getApplication()

    private fun inboxDir(): File = File(context().filesDir, "mcp_inbox").apply { mkdirs() }

    private fun shareSource(name: String, content: String): Uri {
        val dir = File(context().filesDir, "share_src").apply { mkdirs() }
        val file = File(dir, name).apply { writeText(content) }
        return Uri.fromFile(file)
    }

    @Test
    fun storedFileSurvivesProcessRestartViaIndex() {
        val record = McpFileInbox.storeFromUri(
            context(),
            shareSource("note.txt", "hello inbox"),
            mimeTypeHint = "text/plain"
        )
        assertNotNull(record)
        assertTrue(File(record!!.path).exists())
        assertTrue(File(inboxDir(), "index.json").exists())

        // Simulate a process restart: memory gone, disk intact.
        McpFileInbox.resetForTest()
        McpFileInbox.initialize(context())

        val restored = McpFileInbox.getFile(record.id)
        assertNotNull(restored)
        assertEquals("note.txt", restored!!.fileName)
        assertEquals("hello inbox", File(restored.path).readText())
        assertEquals(listOf(record.id), McpFileInbox.list().map { it.id })
    }

    @Test
    fun orphanedFilesAreReconciledOnStartup() {
        val record = McpFileInbox.storeFromUri(
            context(),
            shareSource("keep.txt", "keep"),
            mimeTypeHint = "text/plain"
        )
        assertNotNull(record)

        // A crash between file write and index save leaves files behind.
        val orphan = File(inboxDir(), "stray_orphan.txt").apply { writeText("orphan") }

        McpFileInbox.resetForTest()
        McpFileInbox.initialize(context())

        assertFalse("orphan must be deleted on startup", orphan.exists())
        assertTrue(File(record!!.path).exists())
        assertEquals(listOf(record.id), McpFileInbox.list().map { it.id })
    }

    @Test
    fun indexEntriesWithoutFilesAreDroppedOnStartup() {
        val record = McpFileInbox.storeFromUri(
            context(),
            shareSource("gone.txt", "content"),
            mimeTypeHint = "text/plain"
        )
        assertNotNull(record)
        assertTrue(File(record!!.path).delete())

        McpFileInbox.resetForTest()
        McpFileInbox.initialize(context())

        assertNull(McpFileInbox.getFile(record.id))
        assertTrue(McpFileInbox.list().isEmpty())
    }

    @Test
    fun oversizedShareIsRejectedWithoutLeavingArtifacts() {
        McpFileInbox.maxFileBytes = 8
        val rejected = McpFileInbox.storeFromUri(
            context(),
            shareSource("big.txt", "this content is definitely larger than eight bytes"),
            mimeTypeHint = "text/plain"
        )
        assertNull(rejected)
        assertTrue(McpFileInbox.list().isEmpty())
        val leftovers = inboxDir().listFiles().orEmpty().filter { it.name != "index.json" }
        assertTrue("no partial inbox file may survive: $leftovers", leftovers.isEmpty())
    }

    @Test
    fun downloadTokensAreNeverPersisted() {
        val record = McpFileInbox.storeFromUri(
            context(),
            shareSource("token.txt", "secret"),
            mimeTypeHint = "text/plain"
        )
        assertNotNull(record)
        McpFileInbox.issueDownloadToken(record!!)
        assertTrue(record.downloadToken.isNotBlank())

        McpFileInbox.resetForTest()
        McpFileInbox.initialize(context())

        val restored = McpFileInbox.getFile(record.id)
        assertNotNull(restored)
        assertEquals("", restored!!.downloadToken)
        assertEquals(0L, restored.tokenExpiresAt)
        assertFalse(McpFileInbox.isTokenValid(restored, record.downloadToken))
    }

    @Test
    fun removalIsPersistedAcrossRestart() {
        val record = McpFileInbox.storeFromUri(
            context(),
            shareSource("temp.txt", "temp"),
            mimeTypeHint = "text/plain"
        )
        assertNotNull(record)
        assertTrue(McpFileInbox.removeFile(record!!.id))
        assertFalse(File(record.path).exists())

        McpFileInbox.resetForTest()
        McpFileInbox.initialize(context())

        assertNull(McpFileInbox.getFile(record.id))
        assertTrue(McpFileInbox.list().isEmpty())
    }
}
