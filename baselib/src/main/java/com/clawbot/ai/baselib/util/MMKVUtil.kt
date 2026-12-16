package com.clawbot.ai.baselib.util

import android.util.Log
import com.tencent.mmkv.MMKV

/**
 * MMKV Tools
 * Provides a convenient way to operate in batches by prefix
 */
object MMKVUtil {
    private const val TAG = "MMKVUtil"

    /**
     * Get all keys with specified prefixes
     * @param prefix prefix
     * @param mmkv MMKV instance, by default defaultMMKV()
     * @return The key list that matches the prefix
     */
    fun getKeysWithPrefix(prefix: String, mmkv: MMKV = MMKV.defaultMMKV()): List<String> {
        val allKeys = mmkv.allKeys()
        return if (allKeys != null) {
            allKeys.filter { it.startsWith(prefix) }
        } else {
            emptyList()
        }
    }

    /**
     * Batch-Delete key with specified prefix
     * @param prefix prefix
     * @param mmkv MMKV instance, by default defaultMMKV()
     * @return Number of deleted keys
     */
    fun removeKeysWithPrefix(prefix: String, mmkv: MMKV = MMKV.defaultMMKV()): Int {
        val keysToRemove = getKeysWithPrefix(prefix, mmkv)
        if (keysToRemove.isEmpty()) {
            return 0
        }
        
        // Use the batch removal method (if available)
        return try {
            // MMKV provides the removeValuesForKeys method for batch deletion
            mmkv.removeValuesForKeys(keysToRemove.toTypedArray())
            Log.d(TAG, "Batch-deleting key of ${keysToRemove.size} with prefix '$prefix'")
            keysToRemove.size
        } catch (e: Exception) {
            // If batch deletion fails, delete one by one
            Log.w(TAG, "Batch deletion failed, instead deleted one by one", e)
            var count = 0
            keysToRemove.forEach { key ->
                mmkv.removeValueForKey(key)
            }
            count
        }
    }



    /**
     * Volume setting key-value with specified prefix
     * @param prefix prefix
     * @param values Map<key, value>The key will automatically add the prefix.
     * @param mmkv MMKV instance, by default defaultMMKV()
     * @return Number of successful settings
     */
    fun setValuesWithPrefix(
        prefix: String,
        values: Map<String, String>,
        mmkv: MMKV = MMKV.defaultMMKV()
    ): Int {
        var count = 0
        values.forEach { (key, value) ->
            val fullKey = "$prefix$key"
            if (mmkv.encode(fullKey, value)) {
                count++
            }
        }
        Log.d(TAG, "Batch setting $count/${values.size} key-value with prefix '$prefix'")
        return count
    }

    /**
     * Volume settings key-value with specified prefix (supports multiple types)
     * @param prefix prefix
     * @param stringValues Map<String, String>
     * @param intValues Map<String, Int>
     * @param boolValues Map<String, Boolean>
     * @param mmkv MMKV instance, by default defaultMMKV()
     * @return Total number of successful settings
     */
    fun setValuesWithPrefix(
        prefix: String,
        stringValues: Map<String, String> = emptyMap(),
        intValues: Map<String, Int> = emptyMap(),
        boolValues: Map<String, Boolean> = emptyMap(),
        mmkv: MMKV = MMKV.defaultMMKV()
    ): Int {
        var count = 0
        
        // Batch Set String Values
        stringValues.forEach { (key, value) ->
            val fullKey = "$prefix$key"
            if (mmkv.encode(fullKey, value)) {
                count++
            }
        }
        
        // Batch Sets Int Values
        intValues.forEach { (key, value) ->
            val fullKey = "$prefix$key"
            if (mmkv.encode(fullKey, value)) {
                count++
            }
        }
        
        // Batch Sets Boolean Values
        boolValues.forEach { (key, value) ->
            val fullKey = "$prefix$key"
            if (mmkv.encode(fullKey, value)) {
                count++
            }
        }
        
        Log.d(TAG, "Volume setting $count key-value with prefix '$prefix'")
        return count
    }

    /**
     * Check if there is a key with the specified prefix
     * @param prefix prefix
     * @param mmkv MMKV instance, by default defaultMMKV()
     * @return is present
     */
    fun containsKeysWithPrefix(prefix: String, mmkv: MMKV = MMKV.defaultMMKV()): Boolean {
        return getKeysWithPrefix(prefix, mmkv).isNotEmpty()
    }

    /**
     * Get the number of keys with the specified prefix
     * @param prefix prefix
     * @param mmkv MMKV instance, by default defaultMMKV()
     * @return key Quantity
     */
    fun getKeyCountWithPrefix(prefix: String, mmkv: MMKV = MMKV.defaultMMKV()): Int {
        return getKeysWithPrefix(prefix, mmkv).size
    }
}
