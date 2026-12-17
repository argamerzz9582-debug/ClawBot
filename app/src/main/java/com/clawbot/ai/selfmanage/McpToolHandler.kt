package com.clawbot.ai.selfmanage

import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import com.clawbot.ai.agent.tool.AgentCapabilityToolDefinition
import com.clawbot.ai.agent.tool.handlers.ToolHandler
import com.clawbot.ai.baselib.llm.AssistantToolCall
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Flattened result payload shared by the self-manage tools. */
internal fun selfManageResult(
    toolName: String,
    summary: String,
    payload: JsonObject,
    workspaceId: String?,
    success: Boolean = true,
): ToolExecutionResult.ContextResult {
    val encoded = payload.toString()
    return ToolExecutionResult.ContextResult(
        toolName = toolName,
        summaryText = summary,
        previewJson = encoded,
        rawResultJson = encoded,
        success = success,
        workspaceId = workspaceId,
    )
}

internal fun JsonObject.str(key: String): String =
    this[key]?.jsonPrimitive?.contentOrNull.orEmpty()

/**
 * Agent-facing MCP self-management tools backed by [McpRegistryService]:
 * mcp_list, mcp_register, mcp_install_and_start, mcp_toggle, mcp_remove,
 * mcp_test. Dangerous operations respect [PermissionGate]; every executed
 * mutation is recorded in [AuditLog] with an inverse payload for undo.
 */
class McpToolHandler(
    private val service: McpRegistryService,
    private val gate: PermissionGate,
    private val auditLog: AuditLog,
) : ToolHandler {
    override val toolNames: Set<String> = setOf(
        "mcp_list",
        "mcp_register",
        "mcp_install_and_start",
        "mcp_toggle",
        "mcp_remove",
        "mcp_test",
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
                "mcp_list" -> {
                    val entries = service.list()
                    val payload = buildJsonObject {
                        put("count", entries.size)
                        put(
                            "items",
                            kotlinx.serialization.json.JsonArray(
                                entries.map { entry ->
                                    buildJsonObject {
                                        put("id", entry.id)
                                        put("name", entry.name)
                                        put("transport", entry.transport)
                                        put("enabled", entry.enabled)
                                        put("status", entry.status)
                                        put("lastError", entry.lastError)
                                        put("tools", entry.tools.size)
                                        if (entry.url.isNotEmpty()) put("url", entry.url)
                                        if (entry.command.isNotEmpty()) put("command", entry.command)
                                    }
                                },
                            ),
                        )
                    }
                    selfManageResult(
                        toolName = name,
                        summary = "Registered MCP servers: ${entries.size}",
                        payload = payload,
                        workspaceId = workspaceId,
                    )
                }

                "mcp_register" -> {
                    val spec = McpServerSpec(
                        name = args.str("name"),
                        transport = args.str("transport"),
                        command = args.str("command"),
                        args = args.arrayStrings("args"),
                        cwd = args.str("cwd"),
                        url = args.str("url"),
                        envKeys = args.arrayStrings("env_keys"),
                    )
                    val action = AuditAction(
                        kind = "mcp_register",
                        target = spec.name,
                        summary = "register MCP server '${spec.name}' (${spec.transport})",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "mcp_remove",
                        inversePayload = spec.name,
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    val entry = service.register(spec)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Registered MCP server '${entry.name}'",
                        payload = buildJsonObject {
                            put("id", entry.id)
                            put("name", entry.name)
                            put("transport", entry.transport)
                        },
                        workspaceId = workspaceId,
                    )
                }

                "mcp_install_and_start" -> {
                    val target = args.str("id").ifBlank { args.str("name") }
                    require(target.isNotBlank()) { "id or name is required" }
                    val existing = service.get(target)
                        ?: throw IllegalArgumentException("no MCP server matches '$target'")
                    val action = AuditAction(
                        kind = "mcp_install_and_start",
                        target = existing.name,
                        summary = "install dependencies and start MCP server '${existing.name}'",
                        level = DangerLevel.DANGEROUS,
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    val entry = service.installAndStart(target)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "MCP server '${entry.name}' status: ${entry.status}",
                        payload = entryPayload(entry),
                        workspaceId = workspaceId,
                        success = entry.status == "healthy",
                    )
                }

                "mcp_toggle" -> {
                    val target = args.str("id").ifBlank { args.str("name") }
                    val enabled = args["enabled"]?.jsonPrimitive?.contentOrNull
                        ?.let { it == "true" || it == "1" }
                        ?: args["enabled"]?.let { (it as? JsonPrimitive)?.content == "true" }
                        ?: true
                    val existing = service.get(target)
                        ?: throw IllegalArgumentException("no MCP server matches '$target'")
                    val action = AuditAction(
                        kind = "mcp_toggle",
                        target = existing.name,
                        summary = "${if (enabled) "enable" else "disable"} MCP server '${existing.name}'",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "mcp_toggle",
                        inversePayload = "${existing.name}=${!enabled}",
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    val entry = service.toggle(target, enabled)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "MCP server '${entry.name}' enabled=${entry.enabled}",
                        payload = entryPayload(entry),
                        workspaceId = workspaceId,
                    )
                }

                "mcp_remove" -> {
                    val target = args.str("id").ifBlank { args.str("name") }
                    val existing = service.get(target)
                        ?: throw IllegalArgumentException("no MCP server matches '$target'")
                    val action = AuditAction(
                        kind = "mcp_remove",
                        target = existing.name,
                        summary = "remove MCP server '${existing.name}'",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "mcp_restore",
                        inversePayload = ENTRY_JSON.encodeToString(McpServerEntry.serializer(), existing),
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    service.remove(target)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Removed MCP server '${existing.name}'",
                        payload = buildJsonObject { put("removed", existing.name) },
                        workspaceId = workspaceId,
                    )
                }

                "mcp_test" -> {
                    val target = args.str("id").ifBlank { args.str("name") }
                    require(target.isNotBlank()) { "id or name is required" }
                    // Health checks are safe reads — no gate, no audit.
                    val entry = service.test(target)
                    selfManageResult(
                        toolName = name,
                        summary = "MCP server '${entry.name}' status: ${entry.status}",
                        payload = entryPayload(entry),
                        workspaceId = workspaceId,
                        success = entry.status == "healthy",
                    )
                }

                else -> ToolExecutionResult.Error(name, "Unknown MCP tool")
            }
        } catch (error: IllegalArgumentException) {
            ToolExecutionResult.Error(name, error.message ?: "Invalid request")
        } catch (error: Exception) {
            ToolExecutionResult.Error(name, "MCP operation failed: ${error.message ?: error::class.java.simpleName}")
        }
    }

    private fun confirmRequired(toolName: String, action: AuditAction): ToolExecutionResult =
        ToolExecutionResult.Clarify(
            question = "Permission mode is 'Ask before dangerous actions'. " +
                "Allow this action?\n${action.summary}\n" +
                "(Approve to run it, or switch to Autonomous mode in Settings.)",
            missingFields = listOf("confirmation:$toolName:${action.target}"),
        )

    companion object {
        private val ENTRY_JSON = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        private fun entryPayload(entry: McpServerEntry): JsonObject = buildJsonObject {
            put("id", entry.id)
            put("name", entry.name)
            put("transport", entry.transport)
            put("enabled", entry.enabled)
            put("status", entry.status)
            put("lastError", entry.lastError)
            put(
                "tools",
                kotlinx.serialization.json.JsonArray(
                    entry.tools.map { tool ->
                        buildJsonObject {
                            put("name", tool.name)
                            put("description", tool.description)
                        }
                    },
                ),
            )
        }

    }
}

/** Reads a JSON array-of-strings field; missing/non-array yields empty. */
internal fun JsonObject.arrayStrings(key: String): List<String> {
    val element = this[key] ?: return emptyList()
    return (element as? kotlinx.serialization.json.JsonArray)
        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
        .orEmpty()
}

/**
 * Model-facing JSON schemas for the MCP self-management tools. Registered
 * alongside [McpToolHandler] through the capability module so definitions
 * and execution share one lifecycle.
 */
object SelfManageToolDefinitions {
    private fun tool(name: String, description: String, properties: JsonObject, required: List<String> = emptyList()): AgentCapabilityToolDefinition =
        AgentCapabilityToolDefinition(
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

    fun mcpTools(): List<AgentCapabilityToolDefinition> = listOf(
        tool(
            name = "mcp_list",
            description = "List all registered MCP servers with status and tool counts.",
            properties = buildJsonObject {},
        ),
        tool(
            name = "mcp_register",
            description = "Register an MCP server (stdio command or remote http url). " +
                "env_keys names secrets stored securely; values are never returned.",
            properties = buildJsonObject {
                put("name", buildJsonObject { put("type", "string") })
                put("transport", buildJsonObject { put("type", "string") })
                put("command", buildJsonObject { put("type", "string") })
                put(
                    "args",
                    buildJsonObject {
                        put("type", "array")
                        put("items", buildJsonObject { put("type", "string") })
                    },
                )
                put("cwd", buildJsonObject { put("type", "string") })
                put("url", buildJsonObject { put("type", "string") })
                put(
                    "env_keys",
                    buildJsonObject {
                        put("type", "array")
                        put("items", buildJsonObject { put("type", "string") })
                    },
                )
            },
            required = listOf("name", "transport"),
        ),
        tool(
            name = "mcp_install_and_start",
            description = "Install missing dependencies for an MCP server inside Ubuntu if needed, " +
                "start/connect it, and verify health.",
            properties = buildJsonObject {
                put("id", buildJsonObject { put("type", "string") })
                put("name", buildJsonObject { put("type", "string") })
            },
            required = listOf("name"),
        ),
        tool(
            name = "mcp_toggle",
            description = "Enable or disable a registered MCP server.",
            properties = buildJsonObject {
                put("name", buildJsonObject { put("type", "string") })
                put("enabled", buildJsonObject { put("type", "boolean") })
            },
            required = listOf("name", "enabled"),
        ),
        tool(
            name = "mcp_remove",
            description = "Remove a registered MCP server from the registry.",
            properties = buildJsonObject {
                put("name", buildJsonObject { put("type", "string") })
            },
            required = listOf("name"),
        ),
        tool(
            name = "mcp_test",
            description = "Run a health check against an MCP server and fetch its tool schemas.",
            properties = buildJsonObject {
                put("name", buildJsonObject { put("type", "string") })
            },
            required = listOf("name"),
        ),
    )
}
