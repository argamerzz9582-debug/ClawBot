package com.clawbot.ai.agent

import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

data class FailureLearningHookPayload(
    val entryId: String,
    val logFile: File,
    val logShellPath: String? = null,
    val guidance: String,
    val relatedHints: List<String>,
    val signature: String = "",
    val occurrences: Int = 1,
    val reusedEntry: Boolean = false
) {
    fun toPayload(): Map<String, Any?> {
        return linkedMapOf(
            "skillId" to SelfImprovingSkillFailureHook.SKILL_ID,
            "entryId" to entryId,
            "logPath" to (logShellPath ?: logFile.absolutePath),
            "guidance" to guidance,
            "relatedHints" to relatedHints,
            "signature" to signature,
            "occurrences" to occurrences,
            "reusedEntry" to reusedEntry
        )
    }
}

data class FailureLearningResolution(
    val entryId: String,
    val lesson: String,
    val shouldPromoteDaily: Boolean
)

object SelfImprovingSkillFailureHook {
    const val SKILL_ID = "self-improving-agent"

    private const val ERRORS_FILE_NAME = "ERRORS.md"
    private const val ERRORS_HEADER = "# Errors\n"
    private const val MAX_FIELD_CHARS = 2000
    private const val MAX_GUIDANCE_CHARS = 1200
    private const val MAX_ERROR_ENTRIES = 80
    private const val STATUS_PENDING = "pending"
    private const val STATUS_RESOLVED = "resolved"
    private const val STAGE_EXECUTION = "execution"

    // Legacy ERRORS.md blocks remain readable and migrate field-by-field when
    // updated. Escapes are intentional compatibility keys, not UI copy.
    private val metadataAliases = mapOf(
        "Fingerprint" to listOf("\u6307\u7eb9"),
        "Occurrences" to listOf("\u51fa\u73b0\u6b21\u6570"),
        "Last seen" to listOf("\u6700\u8fd1\u53d1\u751f"),
        "Latest Agent run" to listOf("\u6700\u8fd1 Agent run"),
        "First Agent run" to listOf("\u9996\u6b21 Agent run"),
        "Failure stage" to listOf("\u5931\u8d25\u9636\u6bb5"),
        "Argument keys" to listOf("\u53c2\u6570\u952e"),
        "Resolved at" to listOf("\u89e3\u51b3\u65f6\u95f4"),
        "Resolution" to listOf("\u89e3\u51b3\u65b9\u5f0f")
    )
    private val sectionAliases = mapOf(
        "### Summary" to listOf("### \u6458\u8981"),
        "### Suggested fix" to listOf("### \u5efa\u8bae\u4fee\u590d"),
        "### Metadata" to listOf("### \u5143\u6570\u636e")
    )

    fun resolveInstalledSkill(
        installedSkills: List<SkillIndexEntry>,
        skillLoader: SkillLoader
    ): ResolvedSkillContext? {
        val entry = installedSkills.firstOrNull { it.id == SKILL_ID } ?: return null
        return skillLoader.load(entry, "Automatic failure review")
    }

    fun shouldHandle(result: ToolExecutionResult): Boolean {
        return when (result) {
            is ToolExecutionResult.Error -> true
            is ToolExecutionResult.TerminalResult -> !result.success
            is ToolExecutionResult.Interrupted -> false
            is ToolExecutionResult.ContextResult -> !result.success
            is ToolExecutionResult.MemoryResult -> !result.success
            is ToolExecutionResult.McpResult -> !result.success
            is ToolExecutionResult.ScheduleResult -> !result.success
            else -> false
        }
    }

    fun capture(
        skillsRoot: File,
        skill: ResolvedSkillContext,
        userMessage: String,
        toolName: String,
        toolType: String,
        argumentsJson: String?,
        result: ToolExecutionResult,
        agentRunId: String = "unknown",
        failureStage: String = STAGE_EXECUTION
    ): FailureLearningHookPayload? {
        return runCatching {
            val skillRoot = File(skillsRoot, SKILL_ID)
            val dataDir = File(skillRoot, "data").apply { mkdirs() }
            val errorsFile = File(dataDir, ERRORS_FILE_NAME)
            ensureErrorsFile(errorsFile)

            val summary = truncateText(redactSensitiveText(failureSummary(result)), 160)
            val details = truncateText(
                redactSensitiveText(failureDetails(result)),
                MAX_FIELD_CHARS
            )
            val userGoal = truncateText(redactSensitiveText(userMessage.trim()), 400)
            val argsBlock = truncateText(
                redactSensitiveText(argumentsJson?.trim().orEmpty()),
                800
            )
            val argumentKeys = extractArgumentKeys(argumentsJson)
            val signature = failureSignature(
                toolName,
                "$summary\n${details.take(600)}"
            )
            val timestamp = Instant.now().toString()
            val blocks = extractBlocks(errorsFile.readText()).toMutableList()
            val existingIndex = blocks.indexOfLast { block ->
                metadataValue(block, "Fingerprint") == signature
            }

            val entryId: String
            val occurrences: Int
            val reusedEntry: Boolean
            if (existingIndex >= 0) {
                val previous = blocks.removeAt(existingIndex)
                entryId = entryIdFromBlock(previous) ?: newEntryId()
                occurrences = (metadataValue(previous, "Occurrences")?.toIntOrNull() ?: 1) + 1
                var updated = replaceStatus(previous, STATUS_PENDING)
                updated = upsertMetadataLine(updated, "Occurrences", occurrences.toString())
                updated = upsertMetadataLine(updated, "Last seen", timestamp)
                updated = upsertMetadataLine(updated, "Latest Agent run", agentRunId)
                updated = upsertMetadataLine(updated, "Failure stage", failureStage)
                if (argumentKeys.isNotEmpty()) {
                    updated = upsertMetadataLine(
                        updated,
                        "Argument keys",
                        argumentKeys.joinToString(", ")
                    )
                }
                blocks += updated
                reusedEntry = true
            } else {
                entryId = newEntryId()
                occurrences = 1
                reusedEntry = false
                blocks += buildString {
                    appendLine("## [$entryId] $toolName")
                    appendLine()
                    appendLine("**Recorded**: $timestamp")
                    appendLine("**Priority**: high")
                    appendLine("**Status**: $STATUS_PENDING")
                    appendLine("**Domain**: runtime")
                    appendLine()
                    appendLine("### Summary")
                    appendLine(summary)
                    appendLine()
                    appendLine("### Error")
                    appendLine("```")
                    appendLine(details)
                    appendLine("```")
                    appendLine()
                    appendLine("### Context")
                    appendLine("- User goal: ${userGoal.ifBlank { "(empty)" }}")
                    appendLine("- Tool name: $toolName")
                    appendLine("- Tool type: $toolType")
                    appendLine("- Tool arguments: ${argsBlock.ifBlank { "(empty)" }}")
                    appendLine()
                    appendLine("### Suggested fix")
                    appendLine("(Pending)")
                    appendLine()
                    appendLine("### Metadata")
                    appendLine("- Source: auto_failure_hook")
                    appendLine("- Scope: skill")
                    appendLine("- Related skill: $SKILL_ID")
                    appendLine("- Fingerprint: $signature")
                    appendLine("- Occurrences: 1")
                    appendLine("- First Agent run: $agentRunId")
                    appendLine("- Latest Agent run: $agentRunId")
                    appendLine("- Last seen: $timestamp")
                    appendLine("- Failure stage: $failureStage")
                    if (argumentKeys.isNotEmpty()) {
                        appendLine("- Argument keys: ${argumentKeys.joinToString(", ")}")
                    }
                    appendLine()
                    appendLine("---")
                }.trim()
            }
            persistBlocks(errorsFile, blocks)

            val relatedHints = relatedHints(errorsFile, toolName, entryId)
            val guidance = buildGuidance(skill, relatedHints, occurrences)
            FailureLearningHookPayload(
                entryId = entryId,
                logFile = errorsFile,
                guidance = truncateText(guidance, MAX_GUIDANCE_CHARS),
                relatedHints = relatedHints,
                signature = signature,
                occurrences = occurrences,
                reusedEntry = reusedEntry
            )
        }.getOrNull()
    }

    /**
     * Close the most recent failure from this run when the same tool later
     * succeeds. This is the after-tool half of the learning hook for failures
     * where the remediation is directly observable: argument parse/schema
     * failures followed by a successful call. Runtime failures still need a
     * concrete model-authored fix and remain pending.
     */
    fun resolveAfterSuccess(
        skillsRoot: File,
        agentRunId: String,
        toolName: String,
        argumentsJson: String?,
        result: ToolExecutionResult
    ): FailureLearningResolution? {
        if (!isSuccessfulResult(result)) return null
        return runCatching {
            val errorsFile = File(File(File(skillsRoot, SKILL_ID), "data"), ERRORS_FILE_NAME)
            if (!errorsFile.exists()) return null
            val blocks = extractBlocks(errorsFile.readText()).toMutableList()
            val index = blocks.indexOfLast { block ->
                toolNameFromBlock(block).equals(toolName, ignoreCase = true) &&
                    metadataValue(block, "Latest Agent run") == agentRunId &&
                    statusFromBlock(block) == STATUS_PENDING
            }
            if (index < 0) return null

            val block = blocks[index]
            val entryId = entryIdFromBlock(block) ?: return null
            val stage = metadataValue(block, "Failure stage") ?: STAGE_EXECUTION
            val argumentRecovery = stage == "argument_parse" || stage == "argument_validation"
            if (!argumentRecovery) return null
            val summary = extractSectionFirstLine(block, "### Summary")
                ?.trim()
                .orEmpty()
                .ifBlank { "Tool call failed" }
            val capturedKeys = metadataValue(block, "Argument keys")
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val successfulKeys = extractArgumentKeys(argumentsJson)
            val relevantKeys = (capturedKeys + successfulKeys)
                .distinct()
                .take(12)
            val lesson = buildString {
                append("When ").append(toolName).append(" failed with \"")
                    .append(summary.take(120)).append("\", checking and correcting the arguments against the tool schema")
                if (relevantKeys.isNotEmpty()) {
                    append(" (fields: ").append(relevantKeys.joinToString(", ")).append(")")
                }
                append(" resolved the failure in the same Agent run.")
            }
            val resolvedAt = Instant.now().toString()
            var updated = replaceStatus(block, STATUS_RESOLVED)
            updated = replaceSectionFirstLine(updated, "### Suggested fix", lesson)
            updated = upsertMetadataLine(updated, "Resolved at", resolvedAt)
            updated = upsertMetadataLine(updated, "Resolution", "same_run_verified_success")
            blocks[index] = updated
            persistBlocks(errorsFile, blocks)
            FailureLearningResolution(
                entryId = entryId,
                lesson = lesson,
                shouldPromoteDaily = true
            )
        }.getOrNull()
    }

    private fun buildGuidance(
        skill: ResolvedSkillContext,
        relatedHints: List<String>,
        occurrences: Int
    ): String {
        val base = buildString {
            appendLine(
                if (occurrences > 1) {
                    "self-improving-agent merged this repeated failure ($occurrences occurrences total) without adding a duplicate log."
                } else {
                    "self-improving-agent automatically reviewed and recorded this failure."
                }
            )
            appendLine(skill.stepGuidance(800))
            if (relatedHints.isNotEmpty()) {
                appendLine("Related history:")
                relatedHints.forEach { hint ->
                    appendLine("- $hint")
                }
            }
            append("Do not mechanically repeat the step that just failed; adjust the plan using the failure result first.")
            appendLine()
            append(
                "After finding a fix, use memory_write_daily to record a short \"when X, do Y\" rule" +
                    " (or memory_upsert_longterm when stable across sessions), then update this ERRORS entry's Suggested fix and Status." +
                    "Past failure lessons are indexed in memory search and recalled before relevant actions."
            )
        }.trim()
        return base
    }

    /**
     * Compact one-liners extracted from `data/ERRORS.md` for the memory
     * retrieval index, so past tool/environment failures surface proactively via
     * `memory_search` / prefetch — not only when the same tool fails again.
     * Format: `[toolName] summary` (plus ` → fix` once Suggested fix is filled).
     * Newest first, capped at [limit].
     */
    fun collectSearchableLessons(skillsRoot: File, limit: Int = 40): List<String> {
        return runCatching {
            val errorsFile = File(File(File(skillsRoot, SKILL_ID), "data"), ERRORS_FILE_NAME)
            if (!errorsFile.exists()) {
                return emptyList()
            }
            extractBlocks(errorsFile.readText())
                .asReversed()
                .mapNotNull { block -> lessonLineFromBlock(block) }
                .take(limit)
        }.getOrDefault(emptyList())
    }

    private fun lessonLineFromBlock(block: String): String? {
        val toolName = Regex("^## \\[[^\\]]+]\\s*(.*)$", RegexOption.MULTILINE)
            .find(block)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()
        val summary = extractSectionFirstLine(block, "### Summary")?.trim().orEmpty()
        if (summary.isBlank()) {
            return null
        }
        val fix = extractSectionFirstLine(block, "### Suggested fix")
            ?.trim()
            ?.takeUnless { it.isBlank() || it == "(Pending)" || it == "\uFF08\u5f85\u8865\u5145\uFF09" }
        val occurrences = metadataValue(block, "Occurrences")
            ?.toIntOrNull()
            ?.takeIf { it > 1 }
        return buildString {
            if (toolName.isNotBlank()) {
                append("[").append(toolName).append("] ")
            }
            append(summary)
            if (occurrences != null) {
                append(" (×").append(occurrences).append(")")
            }
            if (fix != null) {
                append(" → ").append(fix)
            }
        }.trim().takeUnless { it.isBlank() }
    }

    private fun failureSummary(result: ToolExecutionResult): String {
        return when (result) {
            is ToolExecutionResult.Error -> result.message
            is ToolExecutionResult.TerminalResult -> result.summaryText
            is ToolExecutionResult.Interrupted -> result.summaryText
            is ToolExecutionResult.ContextResult -> result.summaryText
            is ToolExecutionResult.MemoryResult -> result.summaryText
            is ToolExecutionResult.McpResult -> result.summaryText
            is ToolExecutionResult.ScheduleResult -> result.summaryText
            else -> "Tool call failed"
        }.ifBlank { "Tool call failed" }
    }

    private fun failureDetails(result: ToolExecutionResult): String {
        return when (result) {
            is ToolExecutionResult.Error -> result.message
            is ToolExecutionResult.TerminalResult -> {
                result.rawResultJson.ifBlank {
                    result.terminalOutput.ifBlank { result.summaryText }
                }
            }
            is ToolExecutionResult.Interrupted -> {
                result.rawResultJson.ifBlank {
                    result.terminalOutput.ifBlank { result.summaryText }
                }
            }
            is ToolExecutionResult.ContextResult -> result.rawResultJson.ifBlank { result.summaryText }
            is ToolExecutionResult.MemoryResult -> result.rawResultJson.ifBlank { result.summaryText }
            is ToolExecutionResult.McpResult -> result.rawResultJson.ifBlank { result.summaryText }
            is ToolExecutionResult.ScheduleResult -> result.previewJson.ifBlank { result.summaryText }
            else -> "Tool call failed"
        }.ifBlank { "Tool call failed" }
    }

    private fun ensureErrorsFile(file: File) {
        file.parentFile?.mkdirs()
        if (!file.exists()) {
            file.writeText(ERRORS_HEADER)
        }
    }

    private fun isSuccessfulResult(result: ToolExecutionResult): Boolean {
        return when (result) {
            is ToolExecutionResult.TerminalResult -> result.success
            is ToolExecutionResult.ContextResult -> result.success
            is ToolExecutionResult.MemoryResult -> result.success
            is ToolExecutionResult.McpResult -> result.success
            is ToolExecutionResult.ScheduleResult -> result.success
            else -> false
        }
    }

    private fun failureSignature(toolName: String, evidence: String): String {
        val normalized = evidence
            .lowercase(Locale.ROOT)
            .replace(Regex("[0-9a-f]{8,}", RegexOption.IGNORE_CASE), "#")
            .replace(Regex("\\d+"), "#")
            .replace(Regex("\\s+"), " ")
            .trim()
        val input = "${toolName.trim().lowercase(Locale.ROOT)}|$normalized"
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(16)
    }

    private fun extractArgumentKeys(argumentsJson: String?): List<String> {
        if (argumentsJson.isNullOrBlank()) return emptyList()
        return Regex("\\\"([^\\\"]+)\\\"\\s*:")
            .findAll(argumentsJson)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(12)
            .toList()
    }

    private fun redactSensitiveText(raw: String): String {
        if (raw.isBlank()) return raw
        val sensitiveAssignment = Regex(
            "(?i)([\\\"']?(?:(?:x[-_])?api[_-]?key|access[_-]?token|refresh[_-]?token|client[_-]?secret|token|secret|password|authorization|cookie|credential|private[_-]?key)[\\\"']?\\s*[:=]\\s*)([\\\"'][^\\\"'\\n]*[\\\"']|[^\\s,}]+)"
        )
        return sensitiveAssignment.replace(raw) { match ->
            "${match.groupValues[1]}\"[REDACTED]\""
        }
            .replace(Regex("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+"), "Bearer [REDACTED]")
            .replace(Regex("\\bsk-[A-Za-z0-9_-]{12,}\\b"), "[REDACTED_KEY]")
    }

    private fun persistBlocks(file: File, blocks: List<String>) {
        val pendingIndexes = blocks.indices
            .filter { index -> statusFromBlock(blocks[index]) == STATUS_PENDING }
            .takeLast(MAX_ERROR_ENTRIES / 2)
            .toSet()
        val retainedIndexes = buildSet {
            addAll(pendingIndexes)
            for (index in blocks.indices.reversed()) {
                if (size >= MAX_ERROR_ENTRIES) break
                add(index)
            }
        }
        val retained = blocks.filterIndexed { index, _ -> index in retainedIndexes }
        val content = buildString {
            append(ERRORS_HEADER)
            if (retained.isNotEmpty()) {
                appendLine()
                append(retained.joinToString("\n\n") { it.trim() })
                appendLine()
            }
        }
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeText(content)
        if (!temp.renameTo(file)) {
            file.writeText(content)
            temp.delete()
        }
    }

    private fun entryIdFromBlock(block: String): String? {
        return Regex("^## \\[([^]]+)]", RegexOption.MULTILINE)
            .find(block)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    private fun toolNameFromBlock(block: String): String {
        return Regex("^## \\[[^]]+]\\s*(.*)$", RegexOption.MULTILINE)
            .find(block)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()
    }

    private fun statusFromBlock(block: String): String? {
        return Regex(
            "^\\*\\*(?:Status|\u72b6\u6001)\\*\\*:\\s*(\\S+)",
            RegexOption.MULTILINE
        ).find(block)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun replaceStatus(block: String, status: String): String {
        val regex = Regex(
            "^\\*\\*(?:Status|\u72b6\u6001)\\*\\*:\\s*.*$",
            RegexOption.MULTILINE
        )
        if (regex.containsMatchIn(block)) {
            return regex.replaceFirst(block, "**Status**: $status")
        }
        val priority = Regex(
            "^\\*\\*(?:Priority|\u4f18\u5148\u7ea7)\\*\\*:\\s*high$",
            RegexOption.MULTILINE
        )
        return priority.replaceFirst(block, "**Priority**: high\n**Status**: $status")
    }

    private fun metadataValue(block: String, label: String): String? {
        for (candidate in listOf(label) + metadataAliases[label].orEmpty()) {
            val regex = Regex(
                "^- ${Regex.escape(candidate)}:\\s*(.*)$",
                RegexOption.MULTILINE
            )
            val value = regex.find(block)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            if (value != null) return value
        }
        return null
    }

    private fun upsertMetadataLine(block: String, label: String, value: String): String {
        val line = "- $label: $value"
        for (candidate in listOf(label) + metadataAliases[label].orEmpty()) {
            val regex = Regex(
                "^- ${Regex.escape(candidate)}:\\s*.*$",
                RegexOption.MULTILINE
            )
            if (regex.containsMatchIn(block)) {
                return regex.replaceFirst(block, line)
            }
        }
        val headings = listOf("### Metadata") + sectionAliases["### Metadata"].orEmpty()
        val heading = headings.firstOrNull(block::contains)
            ?: return block.trimEnd() + "\n\n### Metadata\n$line\n"
        val migrated = block.replaceFirst(heading, "### Metadata")
        val insertAt = migrated.indexOf("### Metadata") + "### Metadata".length
        return migrated.substring(0, insertAt) + "\n$line" + migrated.substring(insertAt)
    }

    private fun replaceSectionFirstLine(
        block: String,
        heading: String,
        value: String
    ): String {
        val lines = block.lines().toMutableList()
        val headings = listOf(heading) + sectionAliases[heading].orEmpty()
        val headingIndex = lines.indexOfFirst { it.trim() in headings }
        if (headingIndex < 0) return block
        lines[headingIndex] = heading
        for (index in headingIndex + 1 until lines.size) {
            val current = lines[index].trim()
            if (current.startsWith("### ")) break
            if (current.isNotEmpty()) {
                lines[index] = value
                return lines.joinToString("\n")
            }
        }
        lines.add(headingIndex + 1, value)
        return lines.joinToString("\n")
    }

    private fun newEntryId(): String {
        val date = DateTimeFormatter.BASIC_ISO_DATE
            .withZone(ZoneOffset.UTC)
            .format(Instant.now())
        val suffix = UUID.randomUUID().toString()
            .replace("-", "")
            .take(3)
            .uppercase(Locale.US)
        return "ERR-$date-$suffix"
    }

    private fun relatedHints(
        errorsFile: File,
        toolName: String,
        currentEntryId: String,
        limit: Int = 2
    ): List<String> {
        val normalizedToolName = toolName.trim().lowercase(Locale.ROOT)
        if (normalizedToolName.isBlank() || !errorsFile.exists()) {
            return emptyList()
        }
        return extractBlocks(errorsFile.readText())
            .asReversed()
            .mapNotNull { block ->
                val entryId = Regex("^## \\[([^\\]]+)]", RegexOption.MULTILINE)
                    .find(block)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?: return@mapNotNull null
                if (entryId == currentEntryId) {
                    return@mapNotNull null
                }
                if (toolNameFromBlock(block).lowercase(Locale.ROOT) != normalizedToolName) {
                    return@mapNotNull null
                }
                val summary = extractSectionFirstLine(block, "### Summary")
                    ?: return@mapNotNull null
                "$entryId $summary"
            }
            .take(limit)
    }

    private fun extractBlocks(content: String): List<String> {
        val matcher = Regex("^## \\[", RegexOption.MULTILINE)
            .findAll(content)
            .toList()
        if (matcher.isEmpty()) {
            return emptyList()
        }
        return matcher.mapIndexed { index, matchResult ->
            val start = matchResult.range.first
            val end = matcher.getOrNull(index + 1)?.range?.first ?: content.length
            content.substring(start, end).trim()
        }
    }

    private fun extractSectionFirstLine(
        block: String,
        heading: String
    ): String? {
        val lines = block.lines()
        val headings = listOf(heading) + sectionAliases[heading].orEmpty()
        val startIndex = lines.indexOfFirst { it.trim() in headings }
        if (startIndex < 0) {
            return null
        }
        for (index in startIndex + 1 until lines.size) {
            val line = lines[index].trim()
            if (line.isBlank()) {
                continue
            }
            if (line.startsWith("### ")) {
                return null
            }
            return line
        }
        return null
    }

    private fun truncateText(text: String, maxChars: Int): String {
        val normalized = text.replace("\r\n", "\n").trim()
        return if (normalized.length <= maxChars) {
            normalized
        } else {
            normalized.take(maxChars) + "\n..."
        }
    }
}
