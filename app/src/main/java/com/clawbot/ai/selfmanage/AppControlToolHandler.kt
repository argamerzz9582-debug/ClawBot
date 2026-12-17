package com.clawbot.ai.selfmanage

import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import com.clawbot.ai.agent.tool.handlers.ToolHandler
import com.clawbot.ai.baselib.llm.AssistantToolCall
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Result of one command executed inside the managed Ubuntu environment. */
data class UbuntuExecResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
)

/**
 * Seam for running shell commands in the managed Ubuntu environment with
 * streaming-capable backends; implementations wire the terminal bridge.
 */
fun interface UbuntuCommandRunner {
    suspend fun exec(command: String, timeoutSeconds: Int, cwd: String): UbuntuExecResult
}

/**
 * Whitelisted app-settings key/value layer. Only known, non-sensitive keys
 * are readable/writable — this is not a general MMKV window, so an agent
 * cannot reach tokens or unrelated preferences through app_update_setting.
 */
class AppSettingsFacade(
    private val readRaw: (String) -> String?,
    private val writeRaw: (String, String) -> Unit,
    val whitelist: Set<String> = DEFAULT_KEYS,
) {
    fun get(keys: List<String>): Map<String, String?> {
        val requested = keys.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { whitelist.toList() }
        return requested.associateWith { key ->
            if (key in whitelist) readRaw(key) else null
        }
    }

    /** Returns the prior value (for audit undo). Throws on unknown keys. */
    fun set(key: String, value: String): String? {
        require(key in whitelist) {
            "setting '$key' is not whitelisted; allowed: ${whitelist.sorted().joinToString(", ")}"
        }
        val prior = readRaw(key)
        writeRaw(key, value)
        return prior
    }

    companion object {
        val DEFAULT_KEYS = setOf(
            "theme",
            "language",
            "provider",
            "model",
            "temperature",
            "system_prompt",
            "default_tools",
        )
    }
}

/**
 * App self-control tools: settings read/update, permission-mode switch,
 * audit listing and one-tap undo, plus the ubuntu_exec shell bridge.
 * Mutations flow through [PermissionGate] and are recorded in [AuditLog].
 */
class AppControlToolHandler(
    private val settings: AppSettingsFacade,
    private val gate: PermissionGate,
    private val modeStore: PermissionModeStore,
    private val auditLog: AuditLog,
    private val mcpService: McpRegistryService,
    private val ubuntu: UbuntuCommandRunner?,
) : ToolHandler {
    override val toolNames: Set<String> = setOf(
        "app_get_settings",
        "app_update_setting",
        "app_get_permission_mode",
        "app_set_permission_mode",
        "audit_list",
        "audit_undo",
        "ubuntu_exec",
    )

    override suspend fun execute(
        toolCall: AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle,
    ): ToolExecutionResult {
        val name = toolCall.function.name
        val workspaceId = env.workspaceDescriptor.id
        return try {
            when (name) {
                "app_get_settings" -> {
                    val keys = args.arrayStrings("keys")
                    val values = settings.get(keys)
                    val payload = buildJsonObject {
                        values.forEach { (key, value) ->
                            if (value == null) put(key, JsonPrimitive(null as String?))
                            else put(key, value)
                        }
                    }
                    selfManageResult(
                        toolName = name,
                        summary = "Read ${values.size} setting(s)",
                        payload = payload,
                        workspaceId = workspaceId,
                    )
                }

                "app_update_setting" -> {
                    val key = args.str("key")
                    val value = args["value"]?.jsonPrimitive?.contentOrNull
                        ?: throw IllegalArgumentException("value is required")
                    val prior = settings.get(listOf(key))[key]
                    val action = AuditAction(
                        kind = "app_update_setting",
                        target = key,
                        summary = "set setting '$key'",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "setting_restore",
                        inversePayload = prior.orEmpty(),
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    settings.set(key, value)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Updated setting '$key'",
                        payload = buildJsonObject {
                            put("key", key)
                            put("value", value)
                            put("previous", prior.orEmpty())
                        },
                        workspaceId = workspaceId,
                    )
                }

                "app_get_permission_mode" -> selfManageResult(
                    toolName = name,
                    summary = "Permission mode: ${gate.mode()}",
                    payload = buildJsonObject { put("mode", gate.mode().name) },
                    workspaceId = workspaceId,
                )

                "app_set_permission_mode" -> {
                    val modeName = args.str("mode").trim().uppercase()
                    val mode = runCatching { PermissionMode.valueOf(modeName) }
                        .getOrElse {
                            throw IllegalArgumentException(
                                "mode must be ASK_BEFORE_DANGEROUS or AUTONOMOUS",
                            )
                        }
                    val prior = modeStore.get()
                    val action = AuditAction(
                        kind = "app_set_permission_mode",
                        target = mode.name,
                        summary = "switch permission mode ${prior.name} -> ${mode.name}",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "permission_mode_restore",
                        inversePayload = prior.name,
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    modeStore.set(mode)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Permission mode set to ${mode.name}",
                        payload = buildJsonObject {
                            put("mode", mode.name)
                            put("previous", prior.name)
                        },
                        workspaceId = workspaceId,
                    )
                }

                "audit_list" -> {
                    val limit = args["limit"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 50
                    val entries = auditLog.list().takeLast(limit.coerceIn(1, 200)).reversed()
                    val payload = buildJsonObject {
                        put("count", entries.size)
                        put(
                            "items",
                            kotlinx.serialization.json.JsonArray(
                                entries.map { entry ->
                                    buildJsonObject {
                                        put("id", entry.id)
                                        put("timestampMs", entry.timestampMs)
                                        put("kind", entry.kind)
                                        put("target", entry.target)
                                        put("summary", entry.summary)
                                        put("level", entry.level)
                                        put("undone", entry.undone)
                                        put("canUndo", entry.executed && !entry.undone && entry.inverseKind.isNotEmpty())
                                    }
                                },
                            ),
                        )
                    }
                    selfManageResult(
                        toolName = name,
                        summary = "Audit entries: ${entries.size}",
                        payload = payload,
                        workspaceId = workspaceId,
                    )
                }

                "audit_undo" -> executeUndo(args, workspaceId, name)

                "ubuntu_exec" -> {
                    val command = args.str("command")
                    require(command.isNotBlank()) { "command is required" }
                    val timeout = args["timeout_seconds"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 30
                    val cwd = args.str("cwd")
                    val runner = ubuntu
                        ?: return ToolExecutionResult.Error(name, "Ubuntu environment is not available")
                    val action = AuditAction(
                        kind = "ubuntu_exec",
                        target = command.take(80),
                        summary = "run shell command in Ubuntu: ${command.take(120)}",
                        level = DangerLevel.DANGEROUS,
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    auditLog.record(action)
                    val result = runner.exec(command, timeout.coerceIn(1, 600), cwd)
                    val payload = buildJsonObject {
                        put("exitCode", result.exitCode)
                        put("stdout", result.stdout.take(OUTPUT_LIMIT))
                        put("stderr", result.stderr.take(OUTPUT_LIMIT))
                    }
                    selfManageResult(
                        toolName = name,
                        summary = "Command exited with ${result.exitCode}",
                        payload = payload,
                        workspaceId = workspaceId,
                        success = result.exitCode == 0,
                    )
                }

                else -> ToolExecutionResult.Error(name, "Unknown app control tool")
            }
        } catch (error: IllegalArgumentException) {
            ToolExecutionResult.Error(name, error.message ?: "Invalid request")
        } catch (error: Exception) {
            ToolExecutionResult.Error(name, "App control failed: ${error.message ?: error::class.java.simpleName}")
        }
    }

    private fun executeUndo(args: JsonObject, workspaceId: String?, name: String): ToolExecutionResult {
        val entryId = args.str("entry_id")
        require(entryId.isNotBlank()) { "entry_id is required" }
        val entry = auditLog.get(entryId)
            ?: throw IllegalArgumentException("no audit entry matches '${entryId}'")
        require(entry.executed && !entry.undone) { "entry is not undoable" }
        require(entry.inverseKind.isNotEmpty()) { "entry has no inverse operation" }

        val action = AuditAction(
            kind = "audit_undo",
            target = entry.target,
            summary = "undo: ${entry.summary}",
            level = DangerLevel.DANGEROUS,
        )
        if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
            return confirmRequired(name, action)
        }

        when (entry.inverseKind) {
            "setting_restore" -> settings.set(entry.target, entry.inversePayload)
            "permission_mode_restore" -> modeStore.set(PermissionMode.valueOf(entry.inversePayload))
            "mcp_remove" -> mcpService.remove(entry.inversePayload.ifBlank { entry.target })
            "mcp_restore" -> {
                val restored = ENTRY_JSON.decodeFromString(
                    McpServerEntry.serializer(),
                    entry.inversePayload,
                )
                mcpService.restore(restored)
            }
            "mcp_toggle" -> {
                val (target, enabled) = entry.inversePayload.split("=", limit = 2)
                mcpService.toggle(target, enabled == "true")
            }
            else -> throw IllegalArgumentException(
                "no automatic undo for '${entry.inverseKind}'",
            )
        }
        auditLog.markUndone(entry.id)
        auditLog.record(
            AuditAction(
                kind = "audit_undo",
                target = entry.target,
                summary = "undone: ${entry.summary}",
                level = DangerLevel.SAFE,
            ),
        )
        return selfManageResult(
            toolName = name,
            summary = "Undone: ${entry.summary}",
            payload = buildJsonObject {
                put("undone", entry.id)
                put("kind", entry.kind)
                put("target", entry.target)
            },
            workspaceId = workspaceId,
        )
    }

    private fun confirmRequired(toolName: String, action: AuditAction): ToolExecutionResult =
        ToolExecutionResult.Clarify(
            question = "Permission mode is 'Ask before dangerous actions'. " +
                "Allow this action?\n${action.summary}\n" +
                "(Approve to run it, or switch to Autonomous mode in Settings.)",
            missingFields = listOf("confirmation:$toolName:${action.target}"),
        )

    companion object {
        private const val OUTPUT_LIMIT = 20_000
        private val ENTRY_JSON = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}

/** Definitions for the app self-control tools. */
object AppControlToolDefinitions {
    private fun tool(name: String, description: String, properties: JsonObject, required: List<String> = emptyList()) =
        com.clawbot.ai.agent.tool.AgentCapabilityToolDefinition(
            name = name,
            displayName = name,
            description = description,
            parameters = buildJsonObject {
                put("type", "object")
                put("properties", properties)
                put(
                    "required",
                    kotlinx.serialization.json.JsonArray(required.map { JsonPrimitive(it) }),
                )
            },
            toolType = "self_manage",
        )

    private fun stringProp() = buildJsonObject { put("type", "string") }

    fun tools(): List<com.clawbot.ai.agent.tool.AgentCapabilityToolDefinition> = listOf(
        tool(
            name = "app_get_settings",
            description = "Read whitelisted app settings (theme, language, provider, model, " +
                "temperature, system_prompt, default_tools). Omit keys for all.",
            properties = buildJsonObject {
                put(
                    "keys",
                    buildJsonObject {
                        put("type", "array")
                        put("items", stringProp())
                    },
                )
            },
        ),
        tool(
            name = "app_update_setting",
            description = "Update one whitelisted app setting. Records an audit entry with undo.",
            properties = buildJsonObject {
                put("key", stringProp())
                put("value", stringProp())
            },
            required = listOf("key", "value"),
        ),
        tool(
            name = "app_get_permission_mode",
            description = "Return the current permission mode (ASK_BEFORE_DANGEROUS or AUTONOMOUS).",
            properties = buildJsonObject {},
        ),
        tool(
            name = "app_set_permission_mode",
            description = "Switch permission mode. AUTONOMOUS lets the agent run dangerous " +
                "actions without asking; ASK_BEFORE_DANGEROUS is the safe default.",
            properties = buildJsonObject { put("mode", stringProp()) },
            required = listOf("mode"),
        ),
        tool(
            name = "audit_list",
            description = "List recent self-modification audit entries with undo availability.",
            properties = buildJsonObject {
                put("limit", buildJsonObject { put("type", "integer") })
            },
        ),
        tool(
            name = "audit_undo",
            description = "Roll back a previous self-modification by its audit entry id.",
            properties = buildJsonObject { put("entry_id", stringProp()) },
            required = listOf("entry_id"),
        ),
        tool(
            name = "ubuntu_exec",
            description = "Run a shell command inside the managed Ubuntu environment with a " +
                "timeout and optional working directory. Returns exit code, stdout and stderr.",
            properties = buildJsonObject {
                put("command", stringProp())
                put("timeout_seconds", buildJsonObject { put("type", "integer") })
                put("cwd", stringProp())
            },
            required = listOf("command"),
        ),
    )
}
