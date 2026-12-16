package com.clawbot.ai.flow

import android.content.Context
import com.clawbot.ai.baselib.llm.ChatCompletionRequest
import java.io.File

data class ClawBotFlowSkillLocation(
    val androidRoot: File,
    val shellRoot: String,
    val source: String,
)

interface ClawBotFlowPlatform {
    suspend fun startProcess(
        context: Context,
        command: String,
        environment: Map<String, String>,
    ): Process

    suspend fun ensurePython(context: Context, expectedVersion: String)

    suspend fun resolveRuntimeSkill(
        context: Context,
        refresh: Boolean,
    ): ClawBotFlowSkillLocation

    suspend fun resolvePackagedRuntimeSkill(context: Context): ClawBotFlowSkillLocation =
        resolveRuntimeSkill(context, refresh = false)

    fun allowsPackagedRuntimeFallback(): Boolean = true

    suspend fun bootstrapRuntimeSkill(
        context: Context,
        location: ClawBotFlowSkillLocation,
    ): ClawBotFlowSkillLocation

    suspend fun reclaimRuntimeSkill(context: Context)

    suspend fun completeJson(request: ChatCompletionRequest): String
}
