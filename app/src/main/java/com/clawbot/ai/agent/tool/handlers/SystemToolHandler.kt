package com.clawbot.ai.agent.tool.handlers

import android.net.Uri
import com.clawbot.ai.agent.*
import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

class SystemToolHandler(
    private val helper: SharedHelper,
    private val scheduleToolBridge: AgentScheduleToolBridge,
    private val workspaceManager: AgentWorkspaceManager
) : ToolHandler {
    override val toolNames: Set<String> = setOf(
        "schedule_task_create", "schedule_task_list", "schedule_task_update", "schedule_task_delete",
        "alarm_reminder_create", "alarm_reminder_list", "alarm_reminder_delete",
        "music_playback_control"
    )

    private val alarmToolService = AgentAlarmToolService(helper.context)
    private val musicToolService = AgentMusicToolService(helper.context, workspaceManager)

    override suspend fun execute(
        toolCall: com.clawbot.ai.baselib.llm.AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle
    ): ToolExecutionResult {
        val toolName = toolCall.function.name
        return when (toolName) {
            in setOf("schedule_task_create", "schedule_task_list", "schedule_task_update", "schedule_task_delete") ->
                executeScheduleTool(toolName, args, env.runtimeContextRepository, callback)
            in setOf("alarm_reminder_create", "alarm_reminder_list", "alarm_reminder_delete") ->
                executeAlarmTool(toolName, args, callback)
            "music_playback_control" -> executeMusicTool(args, env.workspaceDescriptor, callback)
            else -> ToolExecutionResult.Error(toolName, "Unknown system tool")
        }
    }

    private suspend fun executeScheduleTool(
        toolName: String,
        args: JsonObject,
        runtimeContextRepository: AgentRuntimeContextRepository,
        callback: AgentCallback
    ): ToolExecutionResult {
        return try {
            when (toolName) {
                "schedule_task_create" -> {
                    helper.reportToolProgress(callback, toolName, "Timed tasks are being created.")
                    val payload = helper.jsonObjectToMap(args).toMutableMap()
                    payload["targetKind"] = "subagent"
                    val prompt = payload["subagentPrompt"]?.toString()?.trim().orEmpty()
                    if (prompt.isEmpty()) { throw IllegalArgumentException("Subagent timed task missing subagentPrompt") }
                    if (!payload.containsKey("notificationEnabled")) { payload["notificationEnabled"] = true }
                    if (!payload.containsKey("enabled")) { payload["enabled"] = true }
                    val result = scheduleToolBridge.createTask(payload)
                    ToolExecutionResult.ScheduleResult(
                        toolName = toolName,
                        summaryText = helper.localized(result["summary"]?.toString() ?: "Timed tasks have been created."),
                        previewJson = helper.encodeLocalizedPayload(result),
                        success = result["success"] != false,
                        taskId = result["taskId"]?.toString()
                    )
                }
                "schedule_task_list" -> {
                    helper.reportToolProgress(callback, toolName, "The list of timed tasks is being read.")
                    val result = scheduleToolBridge.listTasks()
                    val preview = helper.encodeLocalizedPayload(result)
                    val summary = if (result.isEmpty()) "There are currently no scheduled tasks." else "There are currently ${result.size} timed tasks."
                    ToolExecutionResult.ScheduleResult(toolName = toolName, summaryText = helper.localized(summary), previewJson = preview, success = true)
                }
                "schedule_task_update" -> {
                    helper.reportToolProgress(callback, toolName, "Timed tasks are being updated")
                    val payload = helper.jsonObjectToMap(args).toMutableMap()
                    payload["targetKind"] = "subagent"
                    val result = scheduleToolBridge.updateTask(payload)
                    ToolExecutionResult.ScheduleResult(
                        toolName = toolName,
                        summaryText = helper.localized(result["summary"]?.toString() ?: "Timed tasks have been updated."),
                        previewJson = helper.encodeLocalizedPayload(result),
                        success = result["success"] != false,
                        taskId = result["taskId"]?.toString()
                    )
                }
                "schedule_task_delete" -> {
                    helper.reportToolProgress(callback, toolName, "Timed tasks are being deleted")
                    val result = scheduleToolBridge.deleteTask(helper.jsonObjectToMap(args))
                    ToolExecutionResult.ScheduleResult(
                        toolName = toolName,
                        summaryText = helper.localized(result["summary"]?.toString() ?: "Timed tasks have been deleted"),
                        previewJson = helper.encodeLocalizedPayload(result),
                        success = result["success"] != false,
                        taskId = result["taskId"]?.toString()
                    )
                }
                else -> ToolExecutionResult.Error(toolName, "Unknown schedule tool")
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { ToolExecutionResult.Error(toolName, helper.localized(e.message ?: "Schedule bridge failed")) }
    }

    private suspend fun executeAlarmTool(toolName: String, args: JsonObject, callback: AgentCallback): ToolExecutionResult {
        return try {
            when (toolName) {
                "alarm_reminder_create" -> {
                    helper.reportToolProgress(callback, toolName, "Creating reminder alarm")
                    val mode = args["mode"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val title = args["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val triggerAt = args["triggerAt"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val message = args["message"]?.jsonPrimitive?.contentOrNull?.trim()
                    val timezone = args["timezone"]?.jsonPrimitive?.contentOrNull?.trim()
                    val allowWhileIdle = args["allowWhileIdle"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: true
                    val skipUi = args["skipUi"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
                    if (title.isBlank()) { throw IllegalArgumentException("title is required") }
                    if (triggerAt.isBlank()) { throw IllegalArgumentException("triggerAt is required") }
                    if (mode == "exact_alarm" && !alarmToolService.hasExactAlarmPermission()) {
                        alarmToolService.openExactAlarmPermissionSettings()
                        return helper.permissionRequiredResult(callback, listOf("Exact alarm permission (SCHEDULE_EXACT_ALARM)"))
                    }
                    if (mode == "exact_alarm" && !alarmToolService.hasNotificationPermission()) {
                        val granted = alarmToolService.requestNotificationPermission()
                        if (!granted) { return helper.permissionRequiredResult(callback, listOf("Notification permission (POST_NOTIFICATIONS)")) }
                    }
                    val payload = alarmToolService.createReminder(AgentAlarmCreateRequest(mode = mode, title = title, triggerAt = triggerAt, message = message, timezone = timezone, allowWhileIdle = allowWhileIdle, skipUi = skipUi))
                    val payloadJson = helper.encodeLocalizedPayload(payload)
                    ToolExecutionResult.ContextResult(
                        toolName = toolName,
                        summaryText = helper.localized(payload["summary"]?.toString().orEmpty().ifBlank { "Reminder alarm created" }),
                        previewJson = payloadJson, rawResultJson = payloadJson, success = payload["success"] != false
                    )
                }
                "alarm_reminder_list" -> {
                    helper.reportToolProgress(callback, toolName, "Reading reminder alarms")
                    val items = alarmToolService.listExactReminders()
                    val payload = mapOf("count" to items.size, "items" to items)
                    val payloadJson = helper.encodeLocalizedPayload(payload)
                    ToolExecutionResult.ContextResult(
                        toolName = toolName,
                        summaryText = helper.localized(if (items.isEmpty()) "No reminder alarms." else "Reminder alarms: ${items.size}."),
                        previewJson = payloadJson, rawResultJson = payloadJson, success = true
                    )
                }
                "alarm_reminder_delete" -> {
                    helper.reportToolProgress(callback, toolName, "Deleting reminder alarm")
                    val alarmId = args["alarmId"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (alarmId.isBlank()) { throw IllegalArgumentException("alarmId is required") }
                    val payload = alarmToolService.deleteExactReminder(alarmId)
                    val payloadJson = helper.encodeLocalizedPayload(payload)
                    ToolExecutionResult.ContextResult(
                        toolName = toolName,
                        summaryText = helper.localized(payload["summary"]?.toString().orEmpty().ifBlank { "Reminder alarm deleted" }),
                        previewJson = payloadJson, rawResultJson = payloadJson, success = payload["success"] != false
                    )
                }
                else -> ToolExecutionResult.Error(toolName, "Unknown alarm tool")
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { ToolExecutionResult.Error(toolName, helper.localized(e.message ?: "Alarm tool failed")) }
    }

    private suspend fun executeMusicTool(args: JsonObject, workspace: AgentWorkspaceDescriptor, callback: AgentCallback): ToolExecutionResult {
        val toolName = "music_playback_control"
        return try {
            val action = args["action"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase().orEmpty()
            val source = args["source"]?.jsonPrimitive?.contentOrNull?.trim()
            val title = args["title"]?.jsonPrimitive?.contentOrNull?.trim()
            val loop = args["loop"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
            val positionSeconds = args["positionSeconds"]?.jsonPrimitive?.intOrNull
            if (action.isBlank()) { throw IllegalArgumentException("action is required") }
            if (!source.isNullOrBlank()) {
                val needsWorkspaceResolution = source.startsWith("clawbot://", ignoreCase = true) ||
                    source.startsWith("omnibot://", ignoreCase = true) ||
                    source.startsWith(AgentWorkspaceManager.SHELL_ROOT_PATH) ||
                    source.startsWith("/") || !source.contains("://")
                if (needsWorkspaceResolution) { helper.requireWorkspaceStorageAccess(callback)?.let { return it } }
                val publicCandidates = buildList {
                    add(source)
                    if (source.startsWith("file://", ignoreCase = true)) { Uri.parse(source).path?.let { add(it) } }
                }
                helper.requirePublicStorageAccessIfNeeded(callback, *publicCandidates.toTypedArray())?.let { return it }
            }
            helper.reportToolProgress(callback, toolName, when (action) {
                "play" -> if (source.isNullOrBlank()) "Sending system play command" else "Preparing audio playback"
                "pause" -> "Pausing playback"
                "resume" -> "Resuming playback"
                "stop" -> "Stopping playback"
                "seek" -> "Adjusting playback position"
                "status" -> "Reading playback status"
                "next" -> "Skipping to the next track"
                "previous" -> "Returning to the previous track"
                else -> "Executing music playback control"
            })
            val payload = when (action) {
                "play" -> musicToolService.play(AgentMusicPlayRequest(source = source, title = title, loop = loop), workspace)
                "pause" -> musicToolService.pause()
                "resume" -> musicToolService.resume()
                "stop" -> musicToolService.stop()
                "seek" -> { if (positionSeconds == null) throw IllegalArgumentException("The seek action requires positionSeconds"); musicToolService.seek(positionSeconds) }
                "status" -> musicToolService.status()
                "next" -> musicToolService.next()
                "previous" -> musicToolService.previous()
                else -> throw IllegalArgumentException("Unsupported action: $action")
            }
            val payloadJson = helper.encodeLocalizedPayload(payload)
            ToolExecutionResult.ContextResult(
                toolName = toolName,
                summaryText = helper.localized(payload["summary"]?.toString().orEmpty().ifBlank { "Music playback control executed" }),
                previewJson = payloadJson, rawResultJson = payloadJson, success = payload["success"] != false
            )
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { ToolExecutionResult.Error(toolName, helper.localized(e.message ?: "Music tool failed")) }
    }
}
