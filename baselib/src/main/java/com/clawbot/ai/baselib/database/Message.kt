package com.clawbot.ai.baselib.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "messages")
data class Message(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: String ,//Message ID
    val type: Int,//1 Ordinary Message 2 Card Message
    val user: Int,//1 user 2 Robot 3 system
    val content: String,
    val createdAt: Long = Date().time,
    val updatedAt: Long = Date().time,
)

data class PagedMessagesResult(
    val messageList: List<Message>,
    val hasMore: Boolean
)