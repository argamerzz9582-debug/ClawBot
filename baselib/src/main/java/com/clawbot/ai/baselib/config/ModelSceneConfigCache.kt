package com.clawbot.ai.baselib.config

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.clawbot.ai.baselib.util.ClawBotLog
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.reflect.TypeToken
import java.io.File
import java.lang.reflect.Type
import kotlin.math.absoluteValue

/**
 * ModelScenes Configure the cache manager
 * 
 * Responsibilities:
 * 1. Save/read configuration to private storage (context.filesDir)
 * 2. metadata and configuration content stored in the same JSON file
 * 3. to check if it needs to be loaded (version update or 30-minute interval)
 * 
 * Cache file format:
 * ```json
 * {
 *   "metadata": {
 *     "version_code": 101,
 *     "load_time": 1736668200000
 *   },
 *   "scenes": {
 *     "scene.dispatch.model": {
 *       "model": "qwen3.5-plus-2026-02-15",
 *       "prompt": null,
 *       "description": "..."
 *     }
 *   }
 * }
 * ```
 */
object ModelSceneConfigCache {
    private const val TAG = "ModelSceneConfigCache"
    private const val CACHE_FILE_NAME = "model_scenes_cache.json"
    private const val LOAD_INTERVAL_MS = 30 * 60 * 1000L // 30 minutes.

    /**
     * Custom string deserializer, retain escape characters such as \t, \n, etc. as literals
     * 
     * Problem: When Gson parses JSON, parse "\t" into the actual tab character
     * Solution: When deserialization, detect these escape characters and convert them back to literal form (e.g. "\\t")
     * 
     * Note: This method affects the deserialization of all strings, converting the actual escape character to a literal
     */
    private class StringLiteralDeserializer : JsonDeserializer<String> {
        override fun deserialize(
            json: JsonElement?,
            typeOfT: Type?,
            context: JsonDeserializationContext?
        ): String {
            if (json == null || !json.isJsonPrimitive) {
                return ""
            }
            val jsonString = json.asString
            
            // When deserializing, convert the Gson parsed escape character back to literal form
            // This way "\t" is reserved for the string "\\t" (two characters: backslash and t)
            return jsonString
                .replace("\t", "\\t")   // Convert tabs back to the \t literal
                .replace("\n", "\\n")   // Convert the newline to the \n literal

        }
    }

    /**
     * Configure Gson to preserve escape characters
     * Use a custom string deserializer to retain escape characters (such as \t) as literals during parsing
     */
    private val gson: Gson = GsonBuilder()
        .registerTypeAdapter(String::class.java, StringLiteralDeserializer())
        .create()

    /**
     * Data Structure of Cached Files
     */
    data class CacheData(
        val metadata: Metadata,
        val scenes: Map<String, Map<String, Any?>>
    )

    data class Metadata(
        val version_code: Int,
        val load_time: Long
    )

    /**
     * Get the cache file
     */
    private fun getCacheFile(context: Context): File {
        return File(context.filesDir, CACHE_FILE_NAME)
    }

    /**
     * Get the current application version number
     */
    private fun getVersionCode(context: Context): Int {
        return try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode
            }
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "Failed to get the version number", e)
            -1
        }
    }

    /**
     * Save configuration to cache (including metadata)
     * 
     * @param context Context
     * @param scenes Map
     */
    fun saveConfig(context: Context, scenes: Map<String, Map<String, Any?>>) {
        try {
            val cacheData = CacheData(
                metadata = Metadata(
                    version_code = getVersionCode(context),
                    load_time = System.currentTimeMillis()
                ),
                scenes = scenes
            )

            val json = gson.toJson(cacheData)
            val cacheFile = getCacheFile(context)
            cacheFile.writeText(json)

            ClawBotLog.i(TAG, "✅ Configuration cache saved successfully: ${cacheFile.absolutePath}")
            ClawBotLog.d(TAG, "The cache contains ${scenes.size} scenarios with version number = ${cacheData.metadata.version_code}")
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "❌ Save configuration cache failure", e)
        }
    }

    /**
     * Read the cache configuration (return only to scenes)
     * 
     * @param context Context
     * @return Scene Configuration Map, if the cache does not exist or the read fails to return null
     */
    fun loadConfig(context: Context): Map<String, Map<String, Any?>>? {
        return try {
            val cacheFile = getCacheFile(context)
            if (!cacheFile.exists()) {
                ClawBotLog.d(TAG, "The cache file does not exist.")
                return null
            }

            val json = cacheFile.readText()
            val cacheData = gson.fromJson<CacheData>(
                json,
                object : TypeToken<CacheData>() {}.type
            )

            if (cacheData?.scenes == null) {
                ClawBotLog.w(TAG, "Cache file format error, scenes are empty")
                return null
            }

            ClawBotLog.i(TAG, "✅ Load configuration from cache successfully, including ${cacheData.scenes.size} scenarios")
            ClawBotLog.d(TAG, "Cached metadata: version_code=${cacheData.metadata.version_code}, load_time=${cacheData.metadata.load_time}")
            
            cacheData.scenes
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "❌ Read configuration cache failure", e)
            null
        }
    }

    /**
     * Check if the configuration needs to be loaded
     * 
     * Trigger conditions (satisfy any one):
     * 1. Change of version number (app update)
     * 2. from the last load time >= 30 minutes
     * The 3. cache file does not exist
     * 
     * @param context Context
     * @return true means that it needs to be loaded, and false means that it is not needed
     */
    fun shouldLoad(context: Context): Boolean {
        try {
            val cacheFile = getCacheFile(context)
            
            // Condition 1: The cache file does not exist
            if (!cacheFile.exists()) {
                ClawBotLog.i(TAG, "✅ Need to load: cache file does not exist")
                return true
            }

            // Read the cache metadata
            val json = cacheFile.readText()
            val cacheData = gson.fromJson<CacheData>(
                json,
                object : TypeToken<CacheData>() {}.type
            )

            if (cacheData?.metadata == null) {
                ClawBotLog.w(TAG, "✅ Need to load: cache metadata missing")
                return true
            }

            val currentVersionCode = getVersionCode(context)
            val cachedVersionCode = cacheData.metadata.version_code
            val currentTime = System.currentTimeMillis()
            val cachedLoadTime = cacheData.metadata.load_time
            val timeDiff = (currentTime - cachedLoadTime).absoluteValue

            // Condition 2: Change of version number
            if (currentVersionCode != cachedVersionCode) {
                ClawBotLog.i(TAG, "✅ Need to load: version number change ($cachedVersionCode -> $currentVersionCode)")
                return true
            }

            // Condition 3: Time interval >= 30 minutes
            if (timeDiff >= LOAD_INTERVAL_MS) {
                ClawBotLog.i(TAG, "✅ Need to load: more than ${timeDiff / 1000 / 60} minutes from the last load")
                return true
            }

            // No need to load.
            val remainingMinutes = (LOAD_INTERVAL_MS - timeDiff) / 1000 / 60
            ClawBotLog.d(TAG, "⏸️ Skip loading: from the last load ${timeDiff / 1000 / 60} Minute, still waiting. $remainingMinutes Minute")
            return false

        } catch (e: Exception) {
            ClawBotLog.e(TAG, "❌ Check for an error in loading conditions, the default needs to load", e)
            return true
        }
    }

    /**
     * Empty cache files
     * 
     * @param context Context
     */
    fun clearCache(context: Context) {
        try {
            val cacheFile = getCacheFile(context)
            if (cacheFile.exists()) {
                cacheFile.delete()
                ClawBotLog.i(TAG, "✅ The cache file is cleared")
            } else {
                ClawBotLog.d(TAG, "The cache file does not exist and does not need to be cleared.")
            }
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "❌ Clear the cache failed", e)
        }
    }
}
