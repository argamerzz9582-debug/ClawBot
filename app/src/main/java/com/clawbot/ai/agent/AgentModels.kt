@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.clawbot.ai.agent

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Agent Related Data Models
 */

/**
 * The agent final response
 */
@Serializable
data class AgentFinalResponse(
    val content: String = "",
    val finishReason: String? = null,
    val latestPromptTokens: Int? = null,
    val promptTokenThreshold: Int? = null,
    val completionTokens: Int? = null,
    val cachedTokens: Int? = null,
    val cacheCreationTokens: Int? = null,
    val totalTokens: Int? = null,
    val modelMessage: com.clawbot.ai.baselib.llm.ChatCompletionMessage? = null,
)

/**
 * Agent results
 */
sealed class AgentResult {
    data class Success(
        val response: AgentFinalResponse,
        val outputKind: String = AgentOutputKind.NONE.value,
        val hasUserVisibleOutput: Boolean = false,
        val latestPromptTokens: Int? = null,
        val promptTokenThreshold: Int? = null,
        val completionTokens: Int? = null,
        val cachedTokens: Int? = null,
        val cacheCreationTokens: Int? = null,
        val totalTokens: Int? = null
    ) : AgentResult()
    
    data class Error(
        val message: String,
        val exception: Exception? = null
    ) : AgentResult()
}

enum class AgentOutputKind(val value: String) {
    CHAT_MESSAGE("chat_message"),
    CLARIFY("clarify"),
    TASK_STARTED("task_started"),
    PERMISSION_REQUIRED("permission_required"),
    TOOL_RESULT("tool_result"),
    NONE("none")
}

/**
 * Tool implementation results
 */
sealed class ToolExecutionResult {
    open val artifacts: List<ArtifactRef> = emptyList()
    open val workspaceId: String? = null
    open val actions: List<ArtifactAction> = emptyList()

    data class ChatMessage(
        val message: String
    ) : ToolExecutionResult()
    
    data class Clarify(
        val question: String,
        val missingFields: List<String>?
    ) : ToolExecutionResult()
    
    data class Error(
        val toolName: String,
        val message: String
    ) : ToolExecutionResult()

    data class PermissionRequired(
        val missing: List<String>
    ) : ToolExecutionResult()

    data class ScheduleResult(
        val toolName: String,
        val summaryText: String,
        val previewJson: String,
        val success: Boolean = true,
        val taskId: String? = null,
        override val artifacts: List<ArtifactRef> = emptyList(),
        override val workspaceId: String? = null,
        override val actions: List<ArtifactAction> = emptyList()
    ) : ToolExecutionResult()

    data class McpResult(
        val toolName: String,
        val serverName: String,
        val summaryText: String,
        val previewJson: String,
        val rawResultJson: String,
        val success: Boolean = true,
        override val artifacts: List<ArtifactRef> = emptyList(),
        override val workspaceId: String? = null,
        override val actions: List<ArtifactAction> = emptyList()
    ) : ToolExecutionResult()

    data class MemoryResult(
        val toolName: String,
        val summaryText: String,
        val previewJson: String,
        val rawResultJson: String,
        val success: Boolean = true,
        override val artifacts: List<ArtifactRef> = emptyList(),
        override val workspaceId: String? = null,
        override val actions: List<ArtifactAction> = emptyList()
    ) : ToolExecutionResult()

    data class TerminalResult(
        val toolName: String,
        val summaryText: String,
        val previewJson: String,
        val rawResultJson: String,
        val success: Boolean = true,
        val timedOut: Boolean = false,
        val terminalOutput: String = "",
        val terminalSessionId: String? = null,
        val terminalStreamState: String = "completed",
        override val artifacts: List<ArtifactRef> = emptyList(),
        override val workspaceId: String? = null,
        override val actions: List<ArtifactAction> = emptyList()
    ) : ToolExecutionResult()

    data class Interrupted(
        val toolName: String,
        val summaryText: String = "Tool calls have been manually stopped by the user",
        val previewJson: String = "{}",
        val rawResultJson: String = "{}",
        val interruptedBy: String = "user",
        val interruptionReason: String = "manual_stop",
        val terminalOutput: String = "",
        val terminalSessionId: String? = null,
        val terminalStreamState: String = "interrupted",
        override val artifacts: List<ArtifactRef> = emptyList(),
        override val workspaceId: String? = null,
        override val actions: List<ArtifactAction> = emptyList()
    ) : ToolExecutionResult()

    data class ContextResult(
        val toolName: String,
        val summaryText: String,
        val previewJson: String,
        val rawResultJson: String,
        val success: Boolean = true,
        val imageDataUrl: String? = null,
        override val artifacts: List<ArtifactRef> = emptyList(),
        override val workspaceId: String? = null,
        override val actions: List<ArtifactAction> = emptyList()
    ) : ToolExecutionResult()
}

/**
 * Agent Status
 */
enum class AgentStatus {
    IDLE,
    THINKING,
    EXECUTING_TOOL,
    WAITING_INPUT,
    COMPLETED,
    ERROR
}

/**
 * Agent callback interface
 */
interface AgentCallback {
    /**
     * Agents start thinking.
     */
    suspend fun onThinkingStart()
    
    /**
     * Agent Thinking Updates
     */
    suspend fun onThinkingUpdate(thinking: String)

    /** Provider input snapshot, projected as an official ACP pending tool call; not execution. */
    suspend fun onToolCallInput(toolCall: AssistantToolCall, toolType: String?) = Unit
    
    /**
     * The tool call begins.
     */
    suspend fun onToolCallStart(toolName: String, arguments: JsonObject)

    suspend fun onToolCallStart(
        toolCallId: String,
        toolName: String,
        arguments: JsonObject
    ) {
        onToolCallStart(toolName, arguments)
    }

    /**
     * ACP-aware tool metadata supplied by the runtime tool registry.  The
     * default keeps older callbacks source-compatible while adapters that
     * expose ACP can avoid guessing a tool kind from its display name.
     */
    suspend fun onToolCallStart(
        toolCallId: String,
        toolName: String,
        arguments: JsonObject,
        toolType: String?,
    ) {
        onToolCallStart(toolCallId, toolName, arguments)
    }
    
    /**
     * Tool Call Progress Update
     */
    suspend fun onToolCallProgress(
        toolName: String,
        progress: String,
        extras: Map<String, Any?> = emptyMap()
    )

    suspend fun onToolCallProgress(
        toolCallId: String,
        toolName: String,
        progress: String,
        extras: Map<String, Any?> = emptyMap()
    ) {
        onToolCallProgress(toolName, progress, extras)
    }
    
    /**
     * Tool call completed
     */
    suspend fun onToolCallComplete(toolName: String, result: ToolExecutionResult)

    suspend fun onToolCallComplete(
        toolCallId: String,
        toolName: String,
        result: ToolExecutionResult
    ) {
        onToolCallComplete(toolName, result)
    }

    /** Persist the exact bounded messages that were sent back to the model. */
    suspend fun onToolReplayReady(
        toolCallId: String,
        assistantMessage: com.clawbot.ai.baselib.llm.ChatCompletionMessage,
        toolResultMessage: com.clawbot.ai.baselib.llm.ChatCompletionMessage
    ) = Unit
    
    /**
     * Chat message
     */
    suspend fun onChatMessage(message: String)

    /**
     * Chat messages (supports streaming increments)
     */
    suspend fun onChatMessage(message: String, isFinal: Boolean) {
        onChatMessage(message)
    }

    /**
     * Chat messages (supports streaming increments and throughput statistics)
     */
    suspend fun onChatMessage(
        message: String,
        isFinal: Boolean,
        prefillTokensPerSecond: Double?,
        decodeTokensPerSecond: Double?
    ) {
        onChatMessage(message, isFinal)
    }

    /**
     * The prompt token statistical update after the master model round call
     */
    suspend fun onPromptTokenUsageChanged(
        latestPromptTokens: Int,
        promptTokenThreshold: Int?
    ) = Unit

    /**
     * Conversational Context Compression State Change
     */
    suspend fun onContextCompactionStateChanged(
        isCompacting: Boolean,
        latestPromptTokens: Int?,
        promptTokenThreshold: Int?
    ) = Unit
    
    /**
     * Requires user input (question)
     */
    suspend fun onClarifyRequired(question: String, missingFields: List<String>?)
    
    /**
     * Agent is completed
     */
    suspend fun onComplete(result: AgentResult)
    
    /**
     * Agent is wrong.
     */
    suspend fun onError(error: String)

    /**
     * The agent executes an error, and retryable=true indicates that the current round can be retreded manually.
     */
    suspend fun onError(error: String, retryable: Boolean) {
        onError(error)
    }

    /**
     * Lack of authority prior to the implementation of the mandate.
     */
    suspend fun onPermissionRequired(missing: List<String>)
}
