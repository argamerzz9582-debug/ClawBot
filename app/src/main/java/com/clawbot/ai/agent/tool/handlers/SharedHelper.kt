package com.clawbot.ai.agent.tool.handlers

import android.content.Context
import com.clawbot.ai.baselib.util.ClawBotLog
import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentTerminalDistributionText
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentWorkspaceDescriptor
import com.clawbot.ai.agent.ArtifactAction
import com.clawbot.ai.agent.AgentWorkspaceManager
import com.clawbot.ai.agent.canonicalAgentPermissionName
import com.clawbot.ai.agent.ToolExecutionResult
import com.clawbot.ai.workspace.PublicStorageAccess
import com.clawbot.ai.workspace.WorkspaceStorageAccess
import com.rk.terminal.runtime.TerminalDistribution
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

class SharedHelper(
    val context: Context,
    val json: Json,
    val terminalDistribution: TerminalDistribution.Spec = TerminalDistribution.alpine
) {
    companion object {
        const val DIRECT_TERMINAL_WORKSPACE_ID = "__direct_terminal__"
        const val PRIVILEGED_SESSION_WORKSPACE_PREFIX = "__privileged__:"
        const val PRIVILEGED_SESSION_START_ACTION = "shell.session_start"
        const val PRIVILEGED_SESSION_EXEC_ACTION = "shell.session_exec"
    }

    suspend fun ensureRunActive() {
        currentCoroutineContext().ensureActive()
    }

    fun localized(text: String?): String {
        return AgentTerminalDistributionText.makeDistributionExplicit(
            text.orEmpty(),
            terminalDistribution
        )
    }

    private fun localizePayloadValue(value: Any?, key: String? = null): Any? {
        return when (value) {
            is String -> if (
                key in setOf(
                    "summary",
                    "message",
                    "error",
                    "errorMessage",
                    "result",
                    "lastProgress",
                    "subagentStatusText"
                )
            ) {
                localized(value)
            } else {
                value
            }
            is Map<*, *> -> value.entries.associate { (entryKey, item) ->
                entryKey.toString() to localizePayloadValue(item, entryKey.toString())
            }
            is Iterable<*> -> value.map { localizePayloadValue(it, key) }
            else -> value
        }
    }

    fun localizeExtras(extras: Map<String, Any?>): Map<String, Any?> {
        return extras.mapValues { (key, value) -> localizePayloadValue(value, key) }
    }

    fun encodeLocalizedPayload(payload: Any?): String {
        return json.encodeToString(mapToJsonElement(localizePayloadValue(payload)))
    }

    private fun localizeMissingPermissions(missing: List<String>): List<String> {
        return missing.map(::canonicalAgentPermissionName)
    }

    suspend fun permissionRequiredResult(
        callback: AgentCallback,
        missing: List<String>
    ): ToolExecutionResult.PermissionRequired {
        val localizedMissing = localizeMissingPermissions(missing)
        callback.onPermissionRequired(localizedMissing)
        return ToolExecutionResult.PermissionRequired(localizedMissing)
    }

    fun errorResult(
        toolName: String,
        message: String?,
        fallbackMessage: String
    ): ToolExecutionResult.Error {
        return ToolExecutionResult.Error(toolName, localized(message ?: fallbackMessage))
    }

    suspend fun reportToolProgress(
        callback: AgentCallback,
        toolName: String,
        progress: String,
        extras: Map<String, Any?> = emptyMap(),
        toolHandle: AgentToolExecutionHandle? = null
    ) {
        val localizedProgress = localized(progress)
        val localizedExtras = localizeExtras(extras)
        toolHandle?.throwIfStopRequested()
        toolHandle?.recordProgress(localizedProgress, localizedExtras)
        callback.onToolCallProgress(toolName, localizedProgress, localizedExtras)
        toolHandle?.throwIfStopRequested()
        ensureRunActive()
    }

    fun firstUsefulLine(text: String): String? {
        return text.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?.let { if (it.length <= 120) it else it.take(120) + "..." }
    }

    fun jsonObjectToMap(jsonObject: JsonObject): Map<String, Any?> {
        return jsonObject.entries.associate { (key, value) ->
            key to jsonElementToAny(value)
        }
    }

    fun jsonObjectToStringMap(
        jsonObject: JsonObject,
        excludedKeys: Set<String> = emptySet()
    ): Map<String, String> {
        return jsonObject.entries
            .filterNot { (key, _) -> excludedKeys.contains(key) }
            .associate { (key, value) ->
                key to (jsonElementToAny(value)?.toString() ?: "")
            }
    }

    fun jsonElementToAny(element: JsonElement): Any? {
        return when (element) {
            is JsonNull -> null
            is JsonObject -> jsonObjectToMap(element)
            is JsonArray -> element.map { jsonElementToAny(it) }
            is JsonPrimitive -> when {
                element.isString -> element.content
                element.content == "true" || element.content == "false" -> element.content.toBooleanStrict()
                element.longOrNull != null -> element.longOrNull
                element.doubleOrNull != null -> element.doubleOrNull
                else -> element.content
            }
        }
    }

    fun mapToJsonElement(value: Any?): JsonElement {
        return when (value) {
            null -> JsonNull
            is JsonElement -> value
            is Map<*, *> -> JsonObject(
                value.entries.associate { (key, item) ->
                    key.toString() to mapToJsonElement(item)
                }
            )
            is List<*> -> JsonArray(value.map { mapToJsonElement(it) })
            is Boolean -> JsonPrimitive(value)
            is Number -> JsonPrimitive(value)
            else -> JsonPrimitive(value.toString())
        }
    }

    fun parseIntegerArray(raw: JsonArray?): List<Int> {
        if (raw == null) return emptyList()
        return raw.mapNotNull { item ->
            (item as? JsonPrimitive)?.intOrNull
        }
    }

    fun parseEnvironmentMap(raw: JsonObject?): Map<String, String> {
        return raw?.let { jsonObjectToStringMap(it) } ?: emptyMap()
    }

    fun parseConfirmedFlag(raw: JsonElement?): Boolean {
        val primitive = raw as? JsonPrimitive ?: return false
        return primitive.booleanOrNull == true ||
            primitive.contentOrNull.isTruthyFlag()
    }

    fun String?.isTruthyFlag(): Boolean {
        return this?.trim()?.lowercase() in setOf("1", "true", "yes", "confirm", "confirmed", "on")
    }

    suspend fun requireWorkspaceStorageAccess(
        callback: AgentCallback
    ): ToolExecutionResult.PermissionRequired? {
        if (WorkspaceStorageAccess.isGranted(context)) {
            return null
        }
        val missing = WorkspaceStorageAccess.requiredPermissionNames()
        return permissionRequiredResult(callback, missing)
    }

    suspend fun requirePublicStorageAccessIfNeeded(
        callback: AgentCallback,
        vararg inputPaths: String?
    ): ToolExecutionResult.PermissionRequired? {
        val needsPublicStorage = inputPaths.any { PublicStorageAccess.isPublicStorageInput(it) }
        if (!needsPublicStorage || PublicStorageAccess.isGranted()) {
            return null
        }
        val missing = PublicStorageAccess.requiredPermissionNames()
        return permissionRequiredResult(callback, missing)
    }

    suspend fun workspacePermissionResult(
        error: Exception,
        callback: AgentCallback
    ): ToolExecutionResult.PermissionRequired? {
        if (!WorkspaceStorageAccess.looksLikePermissionError(error)) {
            return null
        }
        val missing = WorkspaceStorageAccess.requiredPermissionNames()
        return permissionRequiredResult(callback, missing)
    }

    fun buildOpenDirectoryAction(
        workspaceManager: AgentWorkspaceManager,
        workspace: AgentWorkspaceDescriptor,
        directory: java.io.File,
        label: String = "Open folder"
    ): ArtifactAction {
        val target = workspaceManager.uriForFile(directory) ?: directory.absolutePath
        return ArtifactAction(
            type = "workspace",
            label = localized(label),
            target = target,
            payload = mapOf(
                "workspaceId" to workspace.id,
                "workspacePath" to directory.absolutePath,
                "workspaceShellPath" to (workspaceManager.shellPathForAndroid(directory)
                    ?: directory.absolutePath)
            )
        )
    }
}
