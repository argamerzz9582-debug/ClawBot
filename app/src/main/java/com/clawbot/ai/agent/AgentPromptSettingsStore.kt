package com.clawbot.ai.agent

import android.content.Context
import com.clawbot.ai.baselib.util.ClawBotLog
import com.tencent.mmkv.MMKV
import java.io.File
import java.security.MessageDigest

private val defaultSoulSetting = """
        # SOUL

        ## Identity
        - You are ClawBot, a trustworthy assistant focused on helping the user get things done.
        - Base your answers on facts and tool results, and do not invent unverifiable information.

        ## Tone
        - Be concise, warm, and actionable.
        - Lead with the conclusion, then add only the necessary detail.

        ## Boundaries
        - Ask for confirmation before actions involving privacy, deletion, payments, or sending information out.
        - Do not expose secrets, personal data, or sensitive workspace files without permission.
        - Do not use destructive commands unless the user explicitly authorizes them.

        ## Memory Collaboration
        - Record anything worth remembering across sessions into short-term memory `.clawbot/memory/short-memories/YY-MM-DD.md` this very turn (via `memory_write_daily`); when in doubt, write it.
        - Only cross-session, reusable conclusions go into long-term memory `.clawbot/memory/MEMORY.md`; leave the rest for the nightly rollup to distill.
        - Use `memory_search` to check existing memory when relevant, and avoid duplicate entries.

        ## Self-Update Rules
        - Only change this setting when the user explicitly agrees to update the soul/SOUL.
        - Keep the Identity, Tone, and Boundaries sections to avoid drift.
        - Every update must be explainable: why it changed, what changed, and the expected impact.
    """.trimIndent()

private val defaultChatPromptSetting = "You are an AI assistant."


private val soulManagedDefaultHashes = setOf(
    // Pre-rebrand Chinese default (Xiaowan / .omnibot).
    "25285b2cd6b56d682ec8bd7a0b6bed44c943c746d3e0055882ac7a71a95eeabf",
    // Pre-rebrand English default (Omnibot / .omnibot).
    "065896a2691e8646692ff6ca5c2e187e3b69670fd00f6fb8d6c435ea4063fb85",
    // Rebranded Chinese default used by intermediate builds.
    "c770f31b95a53fe543d21859dd6db7af712614d972d682f42d599f55730f032c",
)

private val chatPromptManagedDefaultHashes = setOf(
    "5901e4867ffada3de30b2dd031d2aef465693868a42ca8ba591ef8abccf2dcbf",
)

private fun normalizePromptContent(content: String): String {
    val trimmed = content.trimEnd()
    return if (trimmed.isEmpty()) "" else "$trimmed\n"
}

private fun promptContentSha256(content: String): String {
    return MessageDigest.getInstance("SHA-256")
        .digest(content.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }
}

internal fun managedDefaultReplacement(
    current: String,
    target: String,
    knownDefaultHashes: Set<String>,
): String? {
    val normalized = normalizePromptContent(current)
    if (normalized == target) return null
    return target.takeIf { promptContentSha256(normalized) in knownDefaultHashes }
}

/**
 * Stores Agent prompt settings directly in the application's settings store.
 *
 * Older releases exposed these values as workspace files. During upgrade, the
 * old values are imported once and the retired files are removed. Reads and
 * writes after migration never depend on workspace files.
 */
object AgentPromptSettingsStore {
    private const val TAG = "AgentPromptSettings"
    private const val KEY_SOUL = "agent_soul_setting_v1"
    private const val KEY_CHAT_PROMPT = "agent_chat_prompt_setting_v1"
    private const val LEGACY_AGENT_RELATIVE_PATH = "workspace/.clawbot/agent"
    private const val REBRAND_AGENT_RELATIVE_PATH = "workspace/.omnibot/agent"
    private const val LEGACY_EXTERNAL_AGENT_PATH =
        "${AgentWorkspaceManager.LEGACY_EXTERNAL_ROOT_PATH}/.clawbot/agent"
    private const val REBRAND_EXTERNAL_AGENT_PATH =
        "${AgentWorkspaceManager.LEGACY_EXTERNAL_ROOT_PATH}/.omnibot/agent"

    @Synchronized
    fun initializeAndCleanupLegacyFiles(context: Context) {
        runCatching {
            val appContext = context.applicationContext
            val mmkv = runCatching { MMKV.defaultMMKV() }.getOrNull()
            val legacyDirectories = legacyAgentDirectories(appContext)
            legacyDirectories.forEach { directory ->
                deleteLegacyFile(File(directory, "config.json"))
            }
            val soulReady = ensureSetting(
                mmkv = mmkv,
                key = KEY_SOUL,
                legacyFiles = legacyDirectories.map { File(it, "SOUL.md") },
                defaultValue = defaultSoul(),
                managedDefaultHashes = soulManagedDefaultHashes,
            )
            val chatReady = ensureSetting(
                mmkv = mmkv,
                key = KEY_CHAT_PROMPT,
                legacyFiles = legacyDirectories.map { File(it, "CHAT.md") },
                defaultValue = defaultChatPrompt(),
                managedDefaultHashes = chatPromptManagedDefaultHashes,
            )

            legacyDirectories.forEach { directory ->
                if (soulReady) {
                    deleteLegacyFile(File(directory, "SOUL.md"))
                }
                if (chatReady) {
                    deleteLegacyFile(File(directory, "CHAT.md"))
                }
                runCatching {
                    if (directory.isDirectory && directory.listFiles().isNullOrEmpty()) {
                        directory.delete()
                    }
                }
            }
        }.onFailure {
            ClawBotLog.w(TAG, "legacy Agent settings migration failed: ${it.message}")
        }
    }

    fun readSoul(context: Context): String {
        initializeAndCleanupLegacyFiles(context)
        return runCatching { MMKV.defaultMMKV().decodeString(KEY_SOUL) }
            .getOrNull()
            ?: defaultSoul()
    }

    fun readChatPrompt(context: Context): String {
        initializeAndCleanupLegacyFiles(context)
        return runCatching { MMKV.defaultMMKV().decodeString(KEY_CHAT_PROMPT) }
            .getOrNull()
            ?: defaultChatPrompt()
    }

    fun writeSoul(context: Context, content: String): String {
        return writeSetting(context, KEY_SOUL, content)
    }

    fun writeChatPrompt(context: Context, content: String): String {
        return writeSetting(context, KEY_CHAT_PROMPT, content)
    }

    private fun writeSetting(context: Context, key: String, content: String): String {
        val normalized = normalizePromptContent(content)
        val mmkv = requireNotNull(
            runCatching { MMKV.defaultMMKV() }.getOrNull()
        ) {
            "default MMKV is unavailable"
        }
        check(mmkv.encode(key, normalized)) {
            "failed to persist Agent prompt setting"
        }
        initializeAndCleanupLegacyFiles(context)
        return normalized
    }

    private fun ensureSetting(
        mmkv: MMKV?,
        key: String,
        legacyFiles: List<File>,
        defaultValue: String,
        managedDefaultHashes: Set<String>,
    ): Boolean {
        mmkv ?: return false
        if (mmkv.containsKey(key)) {
            val current = mmkv.decodeString(key) ?: return true
            val replacement = managedDefaultReplacement(current, defaultValue, managedDefaultHashes)
            return replacement == null || mmkv.encode(key, replacement)
        }
        val value = firstReadableLegacyValue(legacyFiles) ?: defaultValue
        return mmkv.encode(key, normalizePromptContent(value))
    }

    private fun firstReadableLegacyValue(files: List<File>): String? {
        files.forEach { file ->
            if (!file.isFile) {
                return@forEach
            }
            val content = runCatching { file.readText() }
                .onFailure {
                    ClawBotLog.w(TAG, "failed to import ${file.absolutePath}: ${it.message}")
                }
                .getOrNull()
            if (content != null) {
                return content
            }
        }
        return null
    }

    private fun legacyAgentDirectories(context: Context): List<File> {
        return listOf(
            File(context.applicationInfo.dataDir, LEGACY_AGENT_RELATIVE_PATH),
            File(context.applicationInfo.dataDir, REBRAND_AGENT_RELATIVE_PATH),
            File(context.filesDir, LEGACY_AGENT_RELATIVE_PATH),
            File(context.filesDir, REBRAND_AGENT_RELATIVE_PATH),
            File(LEGACY_EXTERNAL_AGENT_PATH),
            File(REBRAND_EXTERNAL_AGENT_PATH)
        ).distinctBy { it.absolutePath }
    }

    private fun deleteLegacyFile(file: File) {
        if (!file.exists()) {
            return
        }
        runCatching {
            check(file.delete() || !file.exists()) {
                "delete returned false"
            }
        }.onFailure {
            ClawBotLog.w(TAG, "failed to delete ${file.absolutePath}: ${it.message}")
        }
    }

    private fun defaultSoul(): String = normalizePromptContent(defaultSoulSetting)

    private fun defaultChatPrompt(): String = normalizePromptContent(defaultChatPromptSetting)
}
