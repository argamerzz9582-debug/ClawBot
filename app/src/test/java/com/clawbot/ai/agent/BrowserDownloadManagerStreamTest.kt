package com.clawbot.ai.agent

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = Application::class)
class BrowserDownloadManagerStreamTest {

    private fun manager(
        workspaceId: String,
        quotaBytes: Long = DOWNLOADS_QUOTA_BYTES
    ): BrowserDownloadManager {
        val context = RuntimeEnvironment.getApplication()
        val store = BrowserHostStore(workspaceId, FakeBrowserHostKeyValueStore(), clock = { 1000L })
        return BrowserDownloadManager(
            context = context,
            workspaceId = workspaceId,
            store = store,
            onChanged = {},
            quotaBytes = quotaBytes
        )
    }

    private fun downloadsDir(workspaceId: String): File =
        File(RuntimeEnvironment.getApplication().filesDir, "browser_downloads/$workspaceId")

    @Test
    fun streamedSaveWritesFileAndRecord() {
        val ws = "ws-${System.nanoTime()}-ok"
        val target = manager(ws)
        val record = target.saveInlineDownloadStreamed(
            sourceUrl = "https://example.com/file",
            fileName = "hello.txt",
            mimeType = "text/plain",
            maxBytes = 1024
        ) { ByteArrayInputStream("hello".toByteArray()) }
        assertNotNull(record)
        assertEquals(5L, record!!.downloadedBytes)
        val file = File(record.destinationPath)
        assertTrue(file.exists())
        assertEquals("hello", file.readText())
        assertEquals(listOf(record.id), target.snapshot().map { it.id })
    }

    @Test
    fun exceedingMaxBytesDiscardsThePartialFileAndReturnsNull() {
        val ws = "ws-${System.nanoTime()}-cap"
        val record = manager(ws).saveInlineDownloadStreamed(
            sourceUrl = "https://example.com/big",
            fileName = "big.bin",
            mimeType = null,
            maxBytes = 4
        ) { ByteArrayInputStream("hello".toByteArray()) }
        assertNull(record)
        val leftovers = downloadsDir(ws).listFiles().orEmpty()
        assertTrue("no partial file may survive", leftovers.isEmpty())
        assertTrue(manager(ws).snapshot().isEmpty())
    }

    @Test
    fun exhaustedQuotaRejectsBeforeKeepingArtifacts() {
        val ws = "ws-${System.nanoTime()}-quota"
        val record = manager(ws, quotaBytes = 3).saveInlineDownloadStreamed(
            sourceUrl = "https://example.com/file",
            fileName = "hello.txt",
            mimeType = null,
            maxBytes = 1024
        ) { ByteArrayInputStream("hello".toByteArray()) }
        assertNull(record)
        assertTrue(downloadsDir(ws).listFiles().orEmpty().isEmpty())

        val zero = manager("ws-${System.nanoTime()}-zero", quotaBytes = 0)
            .saveInlineDownloadStreamed(
                sourceUrl = "https://example.com/file",
                fileName = "hello.txt",
                mimeType = null,
                maxBytes = 1024
            ) { ByteArrayInputStream("hello".toByteArray()) }
        assertNull(zero)
    }

    @Test
    fun payloadFailureDiscardsThePartialFile() {
        val ws = "ws-${System.nanoTime()}-fail"
        val record = manager(ws).saveInlineDownloadStreamed(
            sourceUrl = "https://example.com/file",
            fileName = "broken.bin",
            mimeType = null,
            maxBytes = 1024
        ) { throw IllegalStateException("bad base-64") }
        assertNull(record)
        assertFalse(downloadsDir(ws).exists() && downloadsDir(ws).listFiles()!!.isNotEmpty())
        assertTrue(manager(ws).snapshot().isEmpty())
    }
}
