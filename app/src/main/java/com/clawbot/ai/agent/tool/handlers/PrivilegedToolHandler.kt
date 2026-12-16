package com.clawbot.ai.agent.tool.handlers

import com.clawbot.ai.baselib.privileged.PrivilegedActionPolicy
import com.clawbot.ai.baselib.privileged.PrivilegedCapabilityManager
import com.clawbot.ai.baselib.privileged.PrivilegedResult
import com.clawbot.ai.agent.*
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

class PrivilegedToolHandler(
    private val helper: SharedHelper,
    private val workspaceManager: AgentWorkspaceManager,
) : ToolHandler {
    override val toolNames: Set<String> = setOf(
        "android_privileged_action", "android_privileged_session_start", "android_privileged_session_exec",
        "android_privileged_session_read", "android_privileged_session_stop",
    )

    override suspend fun execute(
        toolCall: com.clawbot.ai.baselib.llm.AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle,
    ): ToolExecutionResult {
        val name = toolCall.function.name
        return try {
            val parsed = parse(name, args)
            val access = PrivilegedCapabilityManager.get(helper.context)
                .reserve(env.workspaceDescriptor.id, parsed.sessionId, env.acpSessionId)
            val status = access.status
            if (!status.isGranted()) return ToolExecutionResult.Error(name, helper.localized(
                if (parsed.sessionId == null) "High permissions are not available, enable Root or authorize Shizuku in the permission settings."
                else "The high-priviled shell session has failed or is not part of the current conversation."
            ))
            if (name == "android_privileged_action" &&
                !PrivilegedActionPolicy.isSupported(parsed.action, status.backend, arguments = parsed.arguments)) {
                return ToolExecutionResult.Error(name, helper.localized("The current backend does not support this action: ${parsed.action}"))
            }
            if (parsed.command != null) {
                PrivilegedActionPolicy.blockedCommandReason(parsed.command)?.let {
                    return ToolExecutionResult.Error(name, helper.localized(it))
                }
            }
            val approved = PrivilegedToolConfirmation.request(
                action = parsed.action,
                toolCallId = toolHandle.toolCallId,
                requester = env.permissionRequester,
                valid = access::isValid,
                title = "${status.label}: privileged operation",
                detail = buildString {
                    append("Backend: ")
                    append(status.label)
                    append("\n${parsed.action}")
                    parsed.sessionId?.let { append("\nsessionId: $it") }
                    parsed.command?.let { append("\n$it") }
                    if (parsed.arguments.isNotEmpty()) append("\n${helper.encodeLocalizedPayload(parsed.arguments)}")
                    parsed.workingDirectory?.let { append("\nworkingDirectory: $it") }
                    if (parsed.environment.isNotEmpty()) append("\nenvironment: ${helper.encodeLocalizedPayload(parsed.environment)}")
                    append("\nThis operation has not run yet.")
                },
            )
            if (!approved) return ToolExecutionResult.Error(name, helper.localized(
                if (access.isValid()) "The high-privilege operation was not authorized by the user and the command was not executed." else "Permissions or backends have changed and operations have not been performed."
            ))
            toolHandle.throwIfStopRequested()
            helper.reportToolProgress(callback, name, "High-permission operation is being performed", mapOf(
                "action" to parsed.action, "backend" to status.backend.name, "provider" to status.provider.name,
                "sessionId" to parsed.sessionId, "command" to parsed.command,
            ), toolHandle = toolHandle)
            val result = when (name) {
                "android_privileged_action" -> if (parsed.action == PrivilegedActionPolicy.ACTION_SHELL_EXEC) {
                    access.executeRawShell(parsed.command.orEmpty(), parsed.timeoutSeconds, parsed.workingDirectory, parsed.environment, confirmed = true)
                } else access.executeAgentAction(
                    parsed.action, parsed.arguments + ("confirmed" to "true"),
                    PrivilegedActionPolicy.requiresConfirmation(parsed.action),
                )
                "android_privileged_session_start" -> access.startPrivilegedSession(
                    parsed.sessionName, parsed.workingDirectory, parsed.environment, confirmed = true,
                )
                "android_privileged_session_exec" -> {
                    toolHandle.bindStopAction { access.stopPrivilegedSession(parsed.sessionId!!) }
                    access.execPrivilegedSession(parsed.sessionId!!, parsed.command!!, parsed.timeoutSeconds, confirmed = true)
                }
                "android_privileged_session_read" -> access.readPrivilegedSession(parsed.sessionId!!)
                "android_privileged_session_stop" -> access.stopPrivilegedSession(parsed.sessionId!!)
                else -> error("Unknown privileged tool")
            }
            projectResult(name, parsed, result, env.workspaceDescriptor)
        } catch (error: CancellationException) { throw error
        } catch (error: Exception) { helper.errorResult(name, error.message, "Failed execution of high-permission operation") }
    }

    private fun projectResult(name: String, parsed: Operation, result: PrivilegedResult, workspace: AgentWorkspaceDescriptor): ToolExecutionResult {
        if (result.requiresConfirmation || result.code == "confirmation_required") {
            return ToolExecutionResult.Error(name, helper.localized("The advanced action confirmation state is inconsistent and the command is not executed."))
        }
        val artifacts = mutableListOf<ArtifactRef>()
        val sessionId = result.sessionId
        val transcript = result.transcript.ifBlank { result.output }
        if (sessionId != null && transcript.isNotBlank()) {
            val directory = File(File(workspaceManager.offloadsDirectory(workspace.id), "privileged_sessions"), sessionId)
            val logFile = File(directory, "latest.log")
            directory.mkdirs()
            logFile.writeText(transcript)
            artifacts += workspaceManager.buildArtifactForFile(logFile, name)
        }
        val message = localizedMessage(result)
        val payload = result.toMap().toMutableMap().apply {
            this["message"] = message
            parsed.sessionName?.let { this["sessionName"] = it }
            if (name == "android_privileged_session_read") {
                this["content"] = transcript
                this["contentLength"] = transcript.length
            }
            artifacts.firstOrNull()?.let {
                this["logPath"] = it.workspacePath; this["androidLogPath"] = it.androidPath; this["logUri"] = it.uri
            }
        }
        val json = helper.encodeLocalizedPayload(payload)
        return ToolExecutionResult.ContextResult(
            toolName = name, summaryText = message, previewJson = json, rawResultJson = json,
            success = result.success, artifacts = artifacts, workspaceId = workspace.id,
        )
    }

    private fun localizedMessage(result: PrivilegedResult): String = result.message

    private data class Operation(
        val action: String, val arguments: Map<String, String> = emptyMap(), val command: String? = null,
        val timeoutSeconds: Int? = null, val workingDirectory: String? = null,
        val environment: Map<String, String> = emptyMap(), val sessionId: String? = null, val sessionName: String? = null,
    )

    private fun parse(name: String, args: JsonObject): Operation {
        val body = if (name == "android_privileged_action") args["arguments"] as? JsonObject ?: JsonObject(emptyMap()) else args
        fun text(key: String) = body[key]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        val action = when (name) {
            "android_privileged_action" -> requireNotNull(args["action"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }) { "action is required" }
            "android_privileged_session_start" -> SharedHelper.PRIVILEGED_SESSION_START_ACTION
            "android_privileged_session_exec" -> SharedHelper.PRIVILEGED_SESSION_EXEC_ACTION
            "android_privileged_session_read" -> "shell.session_read"
            "android_privileged_session_stop" -> "shell.session_stop"
            else -> error("Unknown privileged tool")
        }
        val sessionId = if (name in setOf("android_privileged_session_exec", "android_privileged_session_read", "android_privileged_session_stop")) {
            requireNotNull(text("sessionId")) { "sessionId is required" }
        } else null
        val command = text("command")
        if (action == PrivilegedActionPolicy.ACTION_SHELL_EXEC || name == "android_privileged_session_exec") require(!command.isNullOrEmpty()) { "command is required" }
        return Operation(
            action = action,
            arguments = if (name == "android_privileged_action") helper.jsonObjectToStringMap(body, excludedKeys = setOf("environment", "confirmed")) else emptyMap(),
            command = command,
            timeoutSeconds = body["timeoutSeconds"]?.jsonPrimitive?.intOrNull?.also { require(it > 0) { "timeoutSeconds must be positive" } },
            workingDirectory = text("workingDirectory"), environment = helper.parseEnvironmentMap(body["environment"] as? JsonObject),
            sessionId = sessionId, sessionName = text("sessionName"),
        )
    }
}

internal object PrivilegedToolConfirmation {
    suspend fun request(
        action: String, toolCallId: String, requester: AgentPermissionRequester?, valid: () -> Boolean,
        title: String, detail: String,
    ): Boolean {
        if (!valid()) return false
        if (!PrivilegedActionPolicy.requiresConfirmation(action)) return true
        // The authorization comes only from the ACP client and does not accept confirmed in the model parameters or historical tool results.
        val allowed = requester?.requestPermission(toolCallId, title, detail) == true
        return allowed && valid()
    }
}
