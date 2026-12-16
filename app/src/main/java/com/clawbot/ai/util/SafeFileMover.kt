package com.clawbot.ai.util

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Move files/directories with path-overlap guards and best-effort atomicity.
 *
 * Guards:
 *  - identical canonical source/target paths are rejected (a move onto itself
 *    would delete the data after a "successful" copy),
 *  - ancestor/descendant overlaps are rejected in both directions (moving a
 *    directory into itself recursively duplicates forever),
 *  - the source is only deleted after the target is verified in place.
 *
 * Same-filesystem moves use `Files.move(..., ATOMIC_MOVE)`. Cross-filesystem
 * moves stage a copy in a temporary sibling of the target, verify it, rename it
 * into place (same parent => same filesystem => atomic rename), and only then
 * remove the source.
 */
object SafeFileMover {

    fun move(source: File, target: File, overwrite: Boolean = false) {
        val src = source.canonicalFile
        val tgt = target.canonicalFile
        val srcPath = src.absolutePath
        val tgtPath = tgt.absolutePath
        require(srcPath != tgtPath) { "Source and target are the same path: $srcPath" }
        require(!isWithin(tgtPath, srcPath)) {
            "Target is inside the source: $tgtPath"
        }
        require(!isWithin(srcPath, tgtPath)) {
            "Source is inside the target: $srcPath"
        }
        require(src.exists()) { "The source file does not exist: $srcPath" }
        require(overwrite || !tgt.exists()) { "The target already exists: $tgtPath" }
        tgt.parentFile?.mkdirs()
        if (!tryAtomicMove(src, tgt, overwrite)) {
            moveViaCopy(src, tgt, overwrite)
        }
    }

    /** True when [candidate] is a strict descendant of [ancestor]. */
    internal fun isWithin(candidate: String, ancestor: String): Boolean {
        val prefix = if (ancestor.endsWith(File.separator)) ancestor else ancestor + File.separator
        return candidate.startsWith(prefix)
    }

    private fun tryAtomicMove(src: File, tgt: File, overwrite: Boolean): Boolean = try {
        val options = buildList {
            add(StandardCopyOption.ATOMIC_MOVE)
            if (overwrite) add(StandardCopyOption.REPLACE_EXISTING)
        }
        Files.move(src.toPath(), tgt.toPath(), *options.toTypedArray())
        true
    } catch (_: AtomicMoveNotSupportedException) {
        false
    } catch (_: java.nio.file.FileSystemException) {
        // Cross-device link (EXDEV), Windows locking, etc.: use the staged copy.
        false
    }

    internal fun moveViaCopy(src: File, tgt: File, overwrite: Boolean) {
        val parent = tgt.parentFile
            ?: error("Target has no parent directory: ${tgt.absolutePath}")
        val staging = File(parent, ".${tgt.name}.move-${System.nanoTime()}")
        try {
            val copied = src.copyRecursively(staging, overwrite = true)
            require(copied && staging.exists()) {
                "Copying to a staging directory failed: ${staging.absolutePath}"
            }
            if (tgt.exists()) {
                require(overwrite) { "The target already exists: ${tgt.absolutePath}" }
                if (!tgt.deleteRecursively()) {
                    error("Failed to replace the existing target: ${tgt.absolutePath}")
                }
            }
            // staging is a sibling of target: same filesystem, atomic rename.
            Files.move(staging.toPath(), tgt.toPath())
        } catch (error: Throwable) {
            staging.deleteRecursively()
            throw error
        }
        if (!src.deleteRecursively()) {
            error("Move completed but the source could not be removed: ${src.absolutePath}")
        }
    }
}
