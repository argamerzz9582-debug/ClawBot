package com.clawbot.ai.baselib.util

import android.util.Log
import java.io.File

object FileUtil {
    const val TAG = "FileUtil"

    /**
     * Ensure that the directory exists
     * @param dirFile target directory
     */
    fun ensureDir(dirFile: File?) {
        dirFile ?: return
        if (dirFile.isFile) return
        ensureDirAndClear(dirFile.absolutePath, false)
    }

    /**
     * Make sure the directory exists and empty all its contents if it exists
     * @param dirFile target directory
     */
    fun ensureDirAndClear(dirFile: File?) {
        dirFile ?: return
        if (dirFile.isFile) return
        ensureDirAndClear(dirFile.absolutePath, true)
    }

    /**
     * Make sure the directory exists and empty all its contents if it exists
     * @param dirPath The path string of the target directory
     * @param isClear whether to empty the contents of the directory
     */
    private fun ensureDirAndClear(dirPath: String, isClear: Boolean) {
        val dir = File(dirPath)
        try {
            if (dir.exists()) {
                if (isClear) {
                    clearDirectory(dir)
                }
            } else {
                val isCreated = dir.mkdirs()
                if (isCreated) {
                    Log.i(TAG, "The directory does not exist, it has been created: $dirPath")
                } else {
                    throw RuntimeException("Creating a directory failure: $dirPath")
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            throw RuntimeException("Failed processing directory: ${e.message}", e)
        }
    }

    /**
     * Recursively emptying the catalog
     * @param dir File object for the destination directory
     */
    fun clearDirectory(dir: File) {
        val files = dir.listFiles() ?: return
        for (file in files) {
            if (file.isFile) {
                val isDeleted = file.delete()
                if (!isDeleted) {
                    throw RuntimeException("Deleted file failed: ${file.absolutePath}")
                }
            } else if (file.isDirectory) {
                clearDirectory(file)
                val isDeleted = file.delete()
                if (!isDeleted) {
                    throw RuntimeException("Delete subdirectory failure: ${file.absolutePath}")
                }
            }
        }
        Log.i(TAG, "The directory has been emptied: ${dir.absolutePath}")
    }

    fun deleteFile(file: File) {
        if (file.isFile) {
            val isDeleted = file.delete()
        }
    }
}