package com.clawbot.ai.selfmanage

import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import com.clawbot.ai.agent.tool.AgentCapabilityToolDefinition
import com.clawbot.ai.agent.tool.handlers.ToolHandler
import com.clawbot.ai.baselib.llm.AssistantToolCall
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Agent-facing skill/plugin self-management tools backed by
 * [SkillPluginManager]: skill_list, skill_install, skill_create,
 * skill_toggle, skill_remove, managed_plugin_list, plugin_install, plugin_enable,
 * plugin_disable, plugin_update, plugin_remove. Dangerous operations respect
 * [PermissionGate]; executed mutations are audited with undo payloads.
 */
class SkillPluginToolHandler(
    private val manager: SkillPluginManager,
    private val gate: PermissionGate,
    private val auditLog: AuditLog,
) : ToolHandler {
    override val toolNames: Set<String> = setOf(
        "skill_list",
        "skill_install",
        "skill_create",
        "skill_toggle",
        "skill_remove",
        "managed_plugin_list",
        "plugin_install",
        "plugin_enable",
        "plugin_disable",
        "plugin_update",
        "plugin_remove",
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
                "skill_list" -> {
                    val items = manager.listSkills().map { record ->
                        buildJsonObject {
                            put("id", record.id)
                            put("name", record.manifest.name)
                            put("version", record.manifest.version)
                            put("description", record.manifest.description)
                            put("enabled", record.enabled)
                            put("source", record.source)
                            put("dependencies", record.manifest.dependencies.size)
                            put("triggers", record.manifest.triggers.size)
                        }
                    }
                    selfManageResult(
                        toolName = name,
                        summary = "Skills: ${items.size}",
                        payload = buildJsonObject {
                            put("count", items.size)
                            put("items", kotlinx.serialization.json.JsonArray(items))
                        },
                        workspaceId = workspaceId,
                    )
                }

                "skill_install" -> {
                    val manifest = args.toSkillManifest()
                    val source = args.str("source").ifBlank { "url" }
                    val action = AuditAction(
                        kind = "skill_install",
                        target = manifest.name,
                        summary = "install skill '${manifest.name}' v${manifest.version}",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "skill_remove",
                        inversePayload = manifest.name,
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    val record = manager.installSkill(manifest, source, args.str("content"))
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Installed skill '${record.manifest.name}'",
                        payload = buildJsonObject {
                            put("id", record.id)
                            put("name", record.manifest.name)
                            put("version", record.manifest.version)
                        },
                        workspaceId = workspaceId,
                    )
                }

                "skill_create" -> {
                    val manifest = args.toSkillManifest()
                    val action = AuditAction(
                        kind = "skill_create",
                        target = manifest.name,
                        summary = "create skill '${manifest.name}'",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "skill_remove",
                        inversePayload = manifest.name,
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    val record = manager.createSkill(manifest, args.str("content"), source = "agent-created")
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Created skill '${record.manifest.name}'",
                        payload = buildJsonObject {
                            put("id", record.id)
                            put("name", record.manifest.name)
                        },
                        workspaceId = workspaceId,
                    )
                }

                "skill_toggle" -> {
                    val target = args.str("name")
                    val enabled = args.bool("enabled", default = true)
                    val existing = manager.getSkill(target)
                        ?: throw IllegalArgumentException("no skill matches '$target'")
                    val action = AuditAction(
                        kind = "skill_toggle",
                        target = existing.manifest.name,
                        summary = "${if (enabled) "enable" else "disable"} skill '${existing.manifest.name}'",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "skill_toggle",
                        inversePayload = "${existing.manifest.name}=${!enabled}",
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    val record = manager.toggleSkill(target, enabled)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Skill '${record.manifest.name}' enabled=${record.enabled}",
                        payload = buildJsonObject {
                            put("name", record.manifest.name)
                            put("enabled", record.enabled)
                        },
                        workspaceId = workspaceId,
                    )
                }

                "skill_remove" -> {
                    val target = args.str("name")
                    val existing = manager.getSkill(target)
                        ?: throw IllegalArgumentException("no skill matches '$target'")
                    val action = AuditAction(
                        kind = "skill_remove",
                        target = existing.manifest.name,
                        summary = "remove skill '${existing.manifest.name}'",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "skill_restore",
                        inversePayload = SKILL_JSON.encodeToString(SkillRecord.serializer(), existing),
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    manager.removeSkill(target)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Removed skill '${existing.manifest.name}'",
                        payload = buildJsonObject { put("removed", existing.manifest.name) },
                        workspaceId = workspaceId,
                    )
                }

                "managed_plugin_list" -> {
                    val items = manager.listPlugins().map { record ->
                        buildJsonObject {
                            put("id", record.id)
                            put("name", record.manifest.name)
                            put("version", record.manifest.version)
                            put("runtime", record.manifest.runtime)
                            put("enabled", record.enabled)
                            put("status", record.status)
                            put("lastError", record.lastError)
                        }
                    }
                    selfManageResult(
                        toolName = name,
                        summary = "Plugins: ${items.size}",
                        payload = buildJsonObject {
                            put("count", items.size)
                            put("items", kotlinx.serialization.json.JsonArray(items))
                        },
                        workspaceId = workspaceId,
                    )
                }

                "plugin_install" -> {
                    val manifest = args.toPluginManifest()
                    val action = AuditAction(
                        kind = "plugin_install",
                        target = manifest.name,
                        summary = "install plugin '${manifest.name}' v${manifest.version} (${manifest.runtime})",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "plugin_remove",
                        inversePayload = manifest.name,
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    val record = manager.installPlugin(manifest)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Plugin '${record.manifest.name}' status: ${record.status}",
                        payload = buildJsonObject {
                            put("id", record.id)
                            put("name", record.manifest.name)
                            put("status", record.status)
                            put("lastError", record.lastError)
                        },
                        workspaceId = workspaceId,
                        success = record.status != "unhealthy",
                    )
                }

                "plugin_enable", "plugin_disable" -> {
                    val enabled = name == "plugin_enable"
                    val target = args.str("name")
                    val existing = manager.getPlugin(target)
                        ?: throw IllegalArgumentException("no plugin matches '$target'")
                    val action = AuditAction(
                        kind = name,
                        target = existing.manifest.name,
                        summary = "${if (enabled) "enable" else "disable"} plugin '${existing.manifest.name}'",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "plugin_toggle",
                        inversePayload = "${existing.manifest.name}=${!enabled}",
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    val record = manager.togglePlugin(target, enabled)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Plugin '${record.manifest.name}' enabled=${record.enabled}",
                        payload = buildJsonObject {
                            put("name", record.manifest.name)
                            put("enabled", record.enabled)
                            put("status", record.status)
                        },
                        workspaceId = workspaceId,
                    )
                }

                "plugin_update" -> {
                    val target = args.str("name")
                    val manifest = args.toPluginManifest()
                    require(manifest.name == target || manifest.name.isEmpty()) {
                        "update cannot rename '${target}'"
                    }
                    val effective = if (manifest.name.isEmpty()) manifest.copy(name = target) else manifest
                    val existing = manager.getPlugin(target)
                        ?: throw IllegalArgumentException("no plugin matches '$target'")
                    val action = AuditAction(
                        kind = "plugin_update",
                        target = existing.manifest.name,
                        summary = "update plugin '${existing.manifest.name}' to v${effective.version}",
                        level = DangerLevel.DANGEROUS,
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    val record = manager.updatePlugin(target, effective)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Plugin '${record.manifest.name}' status: ${record.status}",
                        payload = buildJsonObject {
                            put("name", record.manifest.name)
                            put("version", record.manifest.version)
                            put("status", record.status)
                        },
                        workspaceId = workspaceId,
                        success = record.status != "unhealthy",
                    )
                }

                "plugin_remove" -> {
                    val target = args.str("name")
                    val existing = manager.getPlugin(target)
                        ?: throw IllegalArgumentException("no plugin matches '$target'")
                    val action = AuditAction(
                        kind = "plugin_remove",
                        target = existing.manifest.name,
                        summary = "remove plugin '${existing.manifest.name}'",
                        level = DangerLevel.DANGEROUS,
                        inverseKind = "plugin_restore",
                        inversePayload = PLUGIN_JSON.encodeToString(PluginRecord.serializer(), existing),
                    )
                    if (gate.decide(action) == GateDecision.REQUIRE_CONFIRMATION) {
                        return confirmRequired(name, action)
                    }
                    manager.removePlugin(target)
                    auditLog.record(action)
                    selfManageResult(
                        toolName = name,
                        summary = "Removed plugin '${existing.manifest.name}'",
                        payload = buildJsonObject { put("removed", existing.manifest.name) },
                        workspaceId = workspaceId,
                    )
                }

                else -> ToolExecutionResult.Error(name, "Unknown skill/plugin tool")
            }
        } catch (error: IllegalArgumentException) {
            ToolExecutionResult.Error(name, error.message ?: "Invalid request")
        } catch (error: Exception) {
            ToolExecutionResult.Error(
                name,
                "Skill/plugin operation failed: ${error.message ?: error::class.java.simpleName}",
            )
        }
    }

    private fun confirmRequired(toolName: String, action: AuditAction): ToolExecutionResult =
        ToolExecutionResult.Clarify(
            question = "Permission mode is 'Ask before dangerous actions'. " +
                "Allow this action?\n${action.summary}\n" +
                "(Approve to run it, or switch to Autonomous mode in Settings.)",
            missingFields = listOf("confirmation:$toolName:${action.target}"),
        )

    private fun JsonObject.toSkillManifest(): SkillManifest = SkillManifest(
        name = str("name"),
        version = str("version").ifBlank { "1.0.0" },
        description = str("description"),
        permissions = arrayStrings("permissions"),
        entry = str("entry"),
        dependencies = arrayStrings("dependencies"),
        triggers = arrayStrings("triggers"),
    )

    private fun JsonObject.toPluginManifest(): PluginManifest = PluginManifest(
        name = str("name"),
        version = str("version").ifBlank { "1.0.0" },
        description = str("description"),
        runtime = str("runtime").ifBlank { "node" },
        entry = str("entry"),
        dependencies = arrayStrings("dependencies"),
        installCommand = str("install_command"),
    )

    companion object {
        private val SKILL_JSON = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
        private val PLUGIN_JSON = kotlinx.serialization.json.Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}

internal fun JsonObject.bool(key: String, default: Boolean): Boolean {
    val element = this[key] ?: return default
    return when (val content = element.jsonPrimitive.contentOrNull) {
        "true" -> true
        "false" -> false
        else -> default
    }
}

/** Definitions for skill/plugin self-management tools. */
object SkillPluginToolDefinitions {
    private fun stringProp() = buildJsonObject { put("type", "string") }
    private fun stringArrayProp() = buildJsonObject {
        put("type", "array")
        put("items", stringProp())
    }

    private fun tool(name: String, description: String, properties: JsonObject, required: List<String> = emptyList()) =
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

    fun tools(): List<AgentCapabilityToolDefinition> {
        val manifestProps = buildJsonObject {
            put("name", stringProp())
            put("version", stringProp())
            put("description", stringProp())
            put("entry", stringProp())
            put("dependencies", stringArrayProp())
        }
        return listOf(
            tool("skill_list", "List installed skills with status.", buildJsonObject {}),
            tool(
                name = "skill_install",
                description = "Install a skill from a manifest (deps resolve via npm/pip/apt in Ubuntu).",
                properties = manifestProps,
                required = listOf("name"),
            ),
            tool(
                name = "skill_create",
                description = "Create a brand-new reusable skill the agent authored itself " +
                    "(manifest plus markdown/script content).",
                properties = buildJsonObject {
                    put("name", stringProp())
                    put("version", stringProp())
                    put("description", stringProp())
                    put("content", stringProp())
                    put("triggers", stringArrayProp())
                    put("permissions", stringArrayProp())
                },
                required = listOf("name", "content"),
            ),
            tool(
                name = "skill_toggle",
                description = "Enable or disable an installed skill.",
                properties = buildJsonObject {
                    put("name", stringProp())
                    put("enabled", buildJsonObject { put("type", "boolean") })
                },
                required = listOf("name", "enabled"),
            ),
            tool(
                name = "skill_remove",
                description = "Remove an installed skill.",
                properties = buildJsonObject { put("name", stringProp()) },
                required = listOf("name"),
            ),
            tool(
                "managed_plugin_list",
                "List plugins managed by the self-manage manager (agent-installed) with status.",
                buildJsonObject {},
            ),
            tool(
                name = "plugin_install",
                description = "Install a plugin (node/python/shell runtime) with dependency resolution.",
                properties = buildJsonObject {
                    put("name", stringProp())
                    put("version", stringProp())
                    put("description", stringProp())
                    put("runtime", stringProp())
                    put("entry", stringProp())
                    put("dependencies", stringArrayProp())
                    put("install_command", stringProp())
                },
                required = listOf("name", "runtime"),
            ),
            tool(
                name = "plugin_enable",
                description = "Enable an installed plugin.",
                properties = buildJsonObject { put("name", stringProp()) },
                required = listOf("name"),
            ),
            tool(
                name = "plugin_disable",
                description = "Disable an installed plugin without removing it.",
                properties = buildJsonObject { put("name", stringProp()) },
                required = listOf("name"),
            ),
            tool(
                name = "plugin_update",
                description = "Update a plugin to a new version/manifest (re-resolves dependencies).",
                properties = buildJsonObject {
                    put("name", stringProp())
                    put("version", stringProp())
                    put("dependencies", stringArrayProp())
                    put("install_command", stringProp())
                },
                required = listOf("name", "version"),
            ),
            tool(
                name = "plugin_remove",
                description = "Remove an installed plugin.",
                properties = buildJsonObject { put("name", stringProp()) },
                required = listOf("name"),
            ),
        )
    }
}
