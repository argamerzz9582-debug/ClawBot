package com.clawbot.ai.baselib.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "conversations")
data class Conversation(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // Dialogue Title (Users can edit)
    val title: String,

    // Title ownership is independent of message/history snapshots.
    @androidx.room.ColumnInfo(defaultValue = "'legacy'")
    val titleSource: String = "temporary",
    @androidx.room.ColumnInfo(defaultValue = "1")
    val titleGenerationAttempted: Boolean = false,

    // Mode of dialogue
    val mode: String = "normal",

    // Has it been archived?
    val isArchived: Boolean = false,

    // Whether to top
    val isPinned: Boolean = false,

    // The main session for the timing task subsession
    val parentConversationId: Long? = null,

    // The main session mode for a timed task subsession
    val parentConversationMode: String? = null,

    // Trigger the timed task of the sub-session ID
    val scheduledTaskId: String? = null,

    // Dialogue summary (AI generation, about 6 words)
    val summary: String? = null,

    // Historical Context Compression Summary (not presented as a regular chat message)
    val contextSummary: String? = null,

    // It has been compressed. contextSummary The last entry database ID
    val contextSummaryCutoffEntryDbId: Long? = null,

    // Last updated time contextSummary
    val contextSummaryUpdatedAt: Long = 0,

    // Status of dialogue
    val status: Int = 0, // 0: ongoing, 1: Completed

    // The last message.
    val lastMessage: String? = null,

    // Number of messages
    val messageCount: Int = 0,

    // The number of prompt tokens called by the last master model
    val latestPromptTokens: Int = 0,

    // The prompt token compression threshold used in the current session
    val promptTokenThreshold: Int = 128_000,

    // Last updated time latestPromptTokens
    val latestPromptTokensUpdatedAt: Long = 0,

    // Creation time
    val createdAt: Long = Date().time,

    // Updated time
    val updatedAt: Long = Date().time
)
