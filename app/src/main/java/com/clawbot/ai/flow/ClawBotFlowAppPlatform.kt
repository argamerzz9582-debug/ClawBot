package com.clawbot.ai.flow

import android.content.Context
import com.clawbot.ai.baselib.util.ClawBotLog
import com.clawbot.ai.assists.controller.http.HttpController
import com.clawbot.ai.assists.controller.http.SceneChatCompletionResponse
import com.clawbot.ai.baselib.llm.ChatCompletionRequest
import com.clawbot.ai.terminal.EmbeddedTerminalRuntime
import com.clawbot.ai.terminal.EmbeddedTerminalSetupManager
import com.clawbot.ai.plugin.runtime.RuntimeSkillBundleManager
import com.ai.assistance.operit.terminal.TerminalManager
import com.rk.terminal.runtime.TerminalDistribution
import java.util.UUID

internal class ClawBotFlowAppPlatform(
    private val runtimeSkills: RuntimeSkillBundleManager,
) : ClawBotFlowPlatform {
    private companion object {
        const val TAG = "[ClawBotFlowAppPlatform]"
        const val PREFS_NAME = "clawbot_flow_python_runtime"
        const val READY_VERSION_KEY = "python_ready_version"
    }

    override suspend fun startProcess(
        context: Context,
        command: String,
        environment: Map<String, String>,
    ): Process = TerminalManager.getInstance(context.applicationContext)
        .startLongLivedProcess(
            command = command,
            executorKey = "clawbot-flow-${UUID.randomUUID()}",
            redirectErrorStream = false,
            extraEnvironment = environment,
        )

    override suspend fun ensurePython(context: Context, expectedVersion: String) {
        val appContext = context.applicationContext
        val terminalStartedAt = System.currentTimeMillis()
        val terminalStatus = EmbeddedTerminalRuntime.warmup(appContext)
        log(
            "terminal_ready initialized=${terminalStatus.initialized} " +
                "durationMs=${System.currentTimeMillis() - terminalStartedAt}",
        )
        require(terminalStatus.success && terminalStatus.initialized) {
            terminalStatus.message.ifBlank { "clawbot_flow_terminal_runtime_unavailable" }
        }
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val distribution = TerminalDistribution.selected()
        val environmentVersion = "$expectedVersion+system-numpy-v3+${distribution.id}"
        if (prefs.getString(READY_VERSION_KEY, null) == environmentVersion) {
            val cachedProbe = TerminalManager.getInstance(appContext).executeHiddenCommand(
                command = "python3 -c 'import sys,numpy; raise SystemExit(0 if (\"%d.%d\" % sys.version_info[:2]) == \"$expectedVersion\" else 1)'",
                executorKey = "clawbot-flow-python-cache-probe",
                timeoutMs = 10_000L,
            )
            if (cachedProbe.isOk && cachedProbe.exitCode == 0) {
                log("python_ready_cached version=$environmentVersion")
                return
            }
            log("python_cache_stale version=$environmentVersion")
        }
        val pythonBootstrap = EmbeddedTerminalSetupManager(appContext).installPackages(
            selectedPackageIds = listOf("python"),
        )
        require(pythonBootstrap.success) {
            pythonBootstrap.message.ifBlank { pythonBootstrap.output }
                .ifBlank { "clawbot_flow_python_install_failed" }
        }
        val startedAt = System.currentTimeMillis()
        log("python_probe_start version=$expectedVersion")
        val command = buildClawBotFlowPythonPrepareCommand(
            expectedVersion = expectedVersion,
            distributionId = distribution.id,
        )
        val result = TerminalManager.getInstance(appContext).executeHiddenCommand(
            command = command,
            executorKey = "clawbot-flow-python-runtime",
            timeoutMs = 5 * 60_000L,
            onOutputChunk = { chunk ->
                chunk.lineSequence()
                    .map(String::trim)
                    .filter(String::isNotBlank)
                    .forEach { line -> log("python_prepare_output $line") }
            },
        )
        require(result.isOk && result.exitCode == 0) {
            buildClawBotFlowPythonFailureMessage(
                error = result.error,
                output = result.output,
                rawOutputPreview = result.rawOutputPreview,
            )
        }
        prefs.edit().putString(READY_VERSION_KEY, environmentVersion).apply()
        log(
            "python_probe_ready version=$expectedVersion " +
                "durationMs=${System.currentTimeMillis() - startedAt}",
        )
    }

    private fun log(message: String) {
        runCatching { ClawBotLog.i(TAG, message) }
    }

    override suspend fun resolveRuntimeSkill(
        context: Context,
        refresh: Boolean,
    ): ClawBotFlowSkillLocation {
        val location = runtimeSkills.resolve(refresh)
        return ClawBotFlowSkillLocation(
            androidRoot = location.androidRoot,
            shellRoot = location.shellRoot,
            source = location.source,
        )
    }

    override suspend fun resolvePackagedRuntimeSkill(context: Context): ClawBotFlowSkillLocation {
        val location = runtimeSkills.resolvePackaged(refresh = true)
        return ClawBotFlowSkillLocation(
            androidRoot = location.androidRoot,
            shellRoot = location.shellRoot,
            source = location.source,
        )
    }

    override fun allowsPackagedRuntimeFallback(): Boolean =
        runtimeSkills.allowsPackagedFallback()

    override suspend fun bootstrapRuntimeSkill(
        context: Context,
        location: ClawBotFlowSkillLocation,
    ): ClawBotFlowSkillLocation {
        val ready = runtimeSkills.bootstrap(
            com.clawbot.ai.plugin.runtime.RuntimeSkillLocation(
                androidRoot = location.androidRoot,
                shellRoot = location.shellRoot,
                source = location.source,
                staged = location.source == "market-pending",
            )
        )
        return ClawBotFlowSkillLocation(
            androidRoot = ready.androidRoot,
            shellRoot = ready.shellRoot,
            source = ready.source,
        )
    }

    override suspend fun reclaimRuntimeSkill(context: Context) {
        runtimeSkills.reclaim()
    }

    override suspend fun completeJson(request: ChatCompletionRequest): String {
        val response = HttpController.postSceneChatCompletion(request)
        return resolveClawBotFlowJsonCompletion(response)
    }

}

internal fun buildClawBotFlowPythonFailureMessage(
    error: String,
    output: String,
    rawOutputPreview: String,
): String {
    val details = sequenceOf(error, output, rawOutputPreview)
        .map(EmbeddedTerminalRuntime::sanitizeTerminalNoise)
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinct()
        .joinToString("\n")
        .takeLast(1200)
    return details.ifBlank { "clawbot_flow_python_runtime_not_preinstalled" }
}

internal fun buildClawBotFlowPythonPrepareCommand(
    expectedVersion: String,
    distributionId: String = "alpine",
): String {
    require(Regex("""\d+\.\d+""").matches(expectedVersion)) {
        "invalid_python_version"
    }
    require(distributionId == "alpine" || distributionId == "ubuntu") {
        "unsupported_terminal_distribution"
    }
    val repairCommand = if (distributionId == "ubuntu") {
        """
            if ! DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends python3-numpy; then
              echo 'CLAWBOT_FLOW_PYTHON_STAGE=repair_index_refresh package=python-numpy'
              apt-get update
              DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends python3-numpy
            fi
        """.trimIndent()
    } else {
        """
            if ! apk --no-check-certificate add --no-cache py3-numpy; then
              echo 'CLAWBOT_FLOW_PYTHON_STAGE=repair_index_refresh package=python-numpy'
              apk --no-check-certificate update
              apk --no-check-certificate add --no-cache py3-numpy
            fi
        """.trimIndent()
    }
    return """
        set -e
        expected='$expectedVersion'
        echo 'CLAWBOT_FLOW_PYTHON_STAGE=probe_start'
        command -v python3 >/dev/null 2>&1 || {
          echo 'CLAWBOT_FLOW_PYTHON_STAGE=error reason=python_missing' >&2
          exit 12
        }
        python3 -c 'import sys; print("%d.%d" % sys.version_info[:2])' | grep -qx "${'$'}expected" || {
          echo 'CLAWBOT_FLOW_PYTHON_STAGE=error reason=python_version_mismatch' >&2
          exit 13
        }
        if ! python3 -c 'import numpy' >/dev/null 2>&1; then
          echo 'CLAWBOT_FLOW_PYTHON_STAGE=repair_start package=python-numpy'
          $repairCommand
          printf '%s\n' '$distributionId-python$expectedVersion-numpy-v1' > /etc/clawbot-python-environment
          echo 'CLAWBOT_FLOW_PYTHON_STAGE=repair_ready package=python-numpy'
        else
          echo 'CLAWBOT_FLOW_PYTHON_STAGE=probe_ready source=environment'
        fi
        python3 -c 'import numpy' >/dev/null 2>&1
        echo 'CLAWBOT_FLOW_PYTHON_STAGE=ready'
    """.trimIndent()
}

internal fun resolveClawBotFlowJsonCompletion(response: SceneChatCompletionResponse): String {
    check(response.success) { response.message.ifBlank { "model_completion_failed" } }
    val toolCall = response.toolCalls.singleOrNull {
        it.function.name == "submit_json"
    } ?: error("model_completion_submit_json_required")
    return toolCall.function.arguments.trim().ifBlank {
        error("model_completion_submit_json_empty")
    }
}
