package com.clawbot.ai.mcp

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import com.clawbot.ai.baselib.util.ClawBotLog
import java.io.File
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

/**
 * In-app file inbox for MCP file transfer.
 *
 * The record index is persisted to `mcp_inbox/index.json` so a process
 * restart restores it, and every startup reconciles the directory: files
 * without an index entry (orphans from a crash between write and index
 * save) are deleted, and index entries without a file are dropped.
 * Streamed `Uri` copies are bounded by [maxFileBytes].
 */
data class McpFileRecord(
    val id: String,
    val fileName: String,
    val mimeType: String?,
    val sizeBytes: Long,
    val path: String,
    val createdAt: Long,
    @Volatile var downloadToken: String,
    @Volatile var tokenExpiresAt: Long,
    val sensitive: Boolean = false,
)

object McpFileInbox {
    private const val TAG = "[McpFileInbox]"
    private const val TOKEN_TTL_MS = 15 * 60 * 1000L
    private const val INDEX_FILE_NAME = "index.json"
    private const val INDEX_TMP_NAME = "index.json.tmp"
    private const val INDEX_VERSION = 1

    /** Largest accepted share (streamed Uri copy), bytes. */
    const val MAX_INBOX_FILE_BYTES = 100L * 1024 * 1024

    private val lock = Any()
    private val records = ConcurrentHashMap<String, McpFileRecord>()

    @Volatile
    private var loaded = false

    @Volatile
    private var appContext: Context? = null

    /** Per-copy byte cap; overridable in unit tests. */
    @Volatile
    internal var maxFileBytes: Long = MAX_INBOX_FILE_BYTES

    /**
     * Loads the persisted index and reconciles the inbox directory. Safe to
     * call repeatedly (App.onCreate and every store); only the first call
     * performs the load.
     */
    fun initialize(context: Context) {
        val application = context.applicationContext
        synchronized(lock) {
            appContext = application
            if (!loaded) {
                loadIndexLocked(application)
                loaded = true
            }
            reconcileLocked(application)
        }
    }

    fun storeFromUri(
        context: Context,
        uri: Uri,
        mimeTypeHint: String? = null,
        sensitive: Boolean = false,
        checkActive: () -> Unit = {}
    ): McpFileRecord? {
        initialize(context)
        val resolver = context.contentResolver
        val now = System.currentTimeMillis()
        val meta = queryMeta(resolver = resolver, uri = uri)
        val declaredSize = meta.sizeBytes ?: 0L
        if (declaredSize > maxFileBytes) {
            ClawBotLog.w(TAG, "Rejected shared file: declared size $declaredSize exceeds the cap")
            return null
        }
        val mimeType = resolver.getType(uri) ?: mimeTypeHint
        var fileName = sanitizeFileName(meta.displayName ?: "shared_$now")
        fileName = ensureExtension(fileName, mimeType)

        val dir = File(context.filesDir, "mcp_inbox")
        if (!dir.exists() && !dir.mkdirs()) {
            ClawBotLog.e(TAG, "Failed to create inbox dir: ${dir.absolutePath}")
            return null
        }

        val fileId = UUID.randomUUID().toString()
        val targetFile = File(dir, "${fileId}_$fileName")
        val sizeBytes = copyUriToFile(context, uri, targetFile, sensitive, checkActive)
            ?: run {
                if (targetFile.exists()) targetFile.delete()
                return null
            }

        val record = McpFileRecord(
            id = fileId,
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = if (sizeBytes > 0) sizeBytes else declaredSize,
            path = targetFile.absolutePath,
            createdAt = now,
            downloadToken = "",
            tokenExpiresAt = 0L,
            sensitive = sensitive,
        )

        synchronized(lock) {
            records[record.id] = record
            cleanupLocked()
            saveIndexLocked()
        }

        if (!sensitive) ClawBotLog.i(TAG, "Stored file ${record.fileName} (${record.sizeBytes} bytes) as ${record.id}")
        return record
    }

    fun latest(): McpFileRecord? = synchronized(lock) {
        cleanupLocked()
        records.values.maxByOrNull { it.createdAt }
    }

    fun list(limit: Int? = null): List<McpFileRecord> = synchronized(lock) {
        cleanupLocked()
        val sorted = records.values.sortedByDescending { it.createdAt }
        if (limit != null && limit > 0) sorted.take(limit) else sorted
    }

    fun getFile(fileId: String): McpFileRecord? = synchronized(lock) {
        cleanupLocked()
        records[fileId]
    }

    fun removeFile(fileId: String): Boolean = synchronized(lock) {
        val removed = removeLocked(fileId)
        if (removed) saveIndexLocked()
        removed
    }

    fun clearAll(): Int = synchronized(lock) {
        val ids = records.keys.toList()
        ids.forEach { removeLocked(it) }
        if (ids.isNotEmpty()) saveIndexLocked()
        ids.size
    }

    fun issueDownloadToken(record: McpFileRecord): McpFileRecord {
        val now = System.currentTimeMillis()
        record.downloadToken = generateToken()
        record.tokenExpiresAt = now + TOKEN_TTL_MS
        return record
    }

    fun isTokenValid(record: McpFileRecord, token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        if (token != record.downloadToken) return false
        return System.currentTimeMillis() <= record.tokenExpiresAt
    }

    /** Clears in-memory state so tests can simulate a process restart. */
    internal fun resetForTest() {
        synchronized(lock) {
            records.clear()
            loaded = false
            appContext = null
            maxFileBytes = MAX_INBOX_FILE_BYTES
        }
    }

    private fun inboxDir(context: Context): File = File(context.filesDir, "mcp_inbox")

    private fun indexFile(context: Context): File = File(inboxDir(context), INDEX_FILE_NAME)

    private fun loadIndexLocked(context: Context) {
        val index = indexFile(context)
        if (!index.exists()) return
        val parsed = runCatching {
            val root = JSONObject(index.readText())
            if (root.optInt("version", -1) != INDEX_VERSION) return
            val array = root.optJSONArray("files") ?: return
            (0 until array.length()).mapNotNull { position ->
                val entry = array.optJSONObject(position) ?: return@mapNotNull null
                val id = entry.optString("id")
                val path = entry.optString("path")
                if (id.isBlank() || path.isBlank()) return@mapNotNull null
                McpFileRecord(
                    id = id,
                    fileName = entry.optString("fileName", "shared_file"),
                    mimeType = entry.optString("mimeType").takeIf { it.isNotBlank() },
                    sizeBytes = entry.optLong("sizeBytes", 0L),
                    path = path,
                    createdAt = entry.optLong("createdAt", 0L),
                    downloadToken = "",
                    tokenExpiresAt = 0L,
                    sensitive = entry.optBoolean("sensitive", false),
                )
            }
        }.getOrElse { emptyList() }
        parsed.forEach { record -> records[record.id] = record }
        if (parsed.isNotEmpty()) {
            ClawBotLog.i(TAG, "Restored ${parsed.size} inbox record(s) from index")
        }
    }

    private fun saveIndexLocked() {
        val context = appContext ?: return
        if (!loaded) return
        val dir = inboxDir(context)
        if (!dir.exists() && !dir.mkdirs()) return
        runCatching {
            val array = JSONArray()
            records.values.forEach { record ->
                array.put(
                    JSONObject()
                        .put("id", record.id)
                        .put("fileName", record.fileName)
                        .put("mimeType", record.mimeType ?: "")
                        .put("sizeBytes", record.sizeBytes)
                        .put("path", record.path)
                        .put("createdAt", record.createdAt)
                        .put("sensitive", record.sensitive)
                )
            }
            val payload = JSONObject()
                .put("version", INDEX_VERSION)
                .put("files", array)
                .toString()
            val tmp = File(dir, INDEX_TMP_NAME)
            tmp.writeText(payload)
            if (!tmp.renameTo(indexFile(context))) {
                indexFile(context).delete()
                if (!tmp.renameTo(indexFile(context))) {
                    tmp.delete()
                    error("Unable to persist inbox index")
                }
            }
        }.onFailure {
            ClawBotLog.e(TAG, "Failed to persist inbox index: ${it.message}")
        }
    }

    /**
     * Startup reconcile: drop index entries whose file is gone and delete
     * on-disk files the index does not know about (orphans left by a crash
     * between file write and index save).
     */
    private fun reconcileLocked(context: Context) {
        var dirty = false
        val missingIds = records.values.filter { record ->
            !File(record.path).exists()
        }.map { it.id }
        if (missingIds.isNotEmpty()) {
            missingIds.forEach { records.remove(it) }
            dirty = true
        }

        val dir = inboxDir(context)
        val referenced = records.values.map { File(it.path).name }.toSet()
        dir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            if (file.name == INDEX_FILE_NAME || file.name == INDEX_TMP_NAME) return@forEach
            if (file.name !in referenced) {
                ClawBotLog.w(TAG, "Removing orphaned inbox file ${file.name}")
                if (file.delete()) dirty = true
            }
        }
        if (dirty) {
            saveIndexLocked()
        }
    }

    private fun cleanupLocked() {
        val missingIds = records.values.filter { record ->
            !File(record.path).exists()
        }.map { it.id }
        missingIds.forEach { removeLocked(it) }
    }

    private fun removeLocked(fileId: String): Boolean {
        val record = records.remove(fileId) ?: return false
        runCatching { File(record.path).delete() }
        if (!record.sensitive) ClawBotLog.i(TAG, "Removed file ${record.fileName} (${record.id})")
        return true
    }

    private fun copyUriToFile(
        context: Context,
        uri: Uri,
        target: File,
        sensitive: Boolean,
        checkActive: () -> Unit
    ): Long? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { source ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        checkActive()
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > maxFileBytes) {
                            error("Shared file exceeds the inbox cap of $maxFileBytes bytes")
                        }
                        output.write(buffer, 0, count)
                    }
                }
            }
            target.length()
        } catch (e: kotlinx.coroutines.CancellationException) {
            target.delete()
            throw e
        } catch (e: Exception) {
            target.delete()
            if (!sensitive) ClawBotLog.e(TAG, "Failed to copy uri to file: ${e.message}")
            null
        }
    }

    private fun sanitizeFileName(name: String): String {
        val trimmed = name.trim().ifBlank { "shared_file" }
        return trimmed.replace(Regex("[\\\\/:*?\"<>|]"), "_")
    }

    private fun ensureExtension(name: String, mimeType: String?): String {
        if (mimeType.isNullOrBlank()) return name
        if (name.contains('.')) return name
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
        return if (!ext.isNullOrBlank()) "$name.$ext" else name
    }

    private fun queryMeta(resolver: android.content.ContentResolver, uri: Uri): FileMeta {
        if (uri.scheme == "file") {
            val file = File(requireNotNull(uri.path))
            return FileMeta(file.name, file.length())
        }
        var displayName: String? = null
        var sizeBytes: Long? = null
        val cursor = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = it.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) {
                    displayName = it.getString(nameIndex)
                }
                if (sizeIndex >= 0) {
                    sizeBytes = it.getLong(sizeIndex)
                }
            }
        }
        return FileMeta(displayName, sizeBytes)
    }

    private fun generateToken(): String {
        val random = SecureRandom()
        val buffer = ByteArray(24)
        random.nextBytes(buffer)
        return Base64.encodeToString(buffer, Base64.NO_WRAP or Base64.URL_SAFE)
    }

    private data class FileMeta(
        val displayName: String?,
        val sizeBytes: Long?,
    )
}
