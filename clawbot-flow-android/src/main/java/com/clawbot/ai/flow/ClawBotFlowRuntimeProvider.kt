package com.clawbot.ai.flow

import android.content.Context
import com.clawbot.ai.baselib.util.ClawBotLog
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class PreparedClawBotFlowRuntime(
    val manifest: ClawBotFlowRuntimeManifest,
    val androidPythonSourceRoot: File,
    val shellPythonSourcePath: String,
    val shellSitePackagesPath: String,
    val shellOmniTransferRoot: String,
    val shellOmniTransferCheckpointPath: String,
    val source: String,
)

class ClawBotFlowRuntimeProvider {
    private val prepareMutex = Mutex()

    @Volatile
    private var prepared: PreparedClawBotFlowRuntime? = null

    suspend fun install(
        context: Context,
        platform: ClawBotFlowPlatform,
    ): PreparedClawBotFlowRuntime = prepareMutex.withLock {
        // Installing the plugin only needs to make its skill bundle and
        // manifest available.  Python/bootstrap repair is deliberately left
        // to the first actual ClawBotFlow tool call (or the background warmup).
        // Keeping this phase lightweight prevents plugin restoration from
        // blocking ACP's first response on apk index/network work.
        prepared?.let { return@withLock it }
        prepareFresh(
            context.applicationContext,
            platform,
            refresh = false,
            ensurePython = false,
        )
    }

    suspend fun update(
        context: Context,
        platform: ClawBotFlowPlatform,
    ): PreparedClawBotFlowRuntime = prepareMutex.withLock {
        prepared = null
        prepareFresh(context.applicationContext, platform, refresh = true)
    }

    suspend fun prepare(
        context: Context,
        platform: ClawBotFlowPlatform,
    ): PreparedClawBotFlowRuntime {
        prepared?.let { return it }
        return prepareMutex.withLock {
            prepared?.let {
                platform.ensurePython(context.applicationContext, it.manifest.pythonVersion)
                return@withLock it
            }
            prepareFresh(context.applicationContext, platform, refresh = false)
        }
    }

    suspend fun preparePackaged(
        context: Context,
        platform: ClawBotFlowPlatform,
    ): PreparedClawBotFlowRuntime = prepareMutex.withLock {
        prepared = null
        prepareFresh(
            appContext = context.applicationContext,
            platform = platform,
            refresh = false,
            packagedOnly = true,
        )
    }

    suspend fun reclaim(
        context: Context,
        platform: ClawBotFlowPlatform,
    ) = prepareMutex.withLock {
        prepared = null
        platform.reclaimRuntimeSkill(context.applicationContext)
    }

    private suspend fun prepareFresh(
        appContext: Context,
        platform: ClawBotFlowPlatform,
        refresh: Boolean,
        packagedOnly: Boolean = false,
        ensurePython: Boolean = true,
    ): PreparedClawBotFlowRuntime {
        val startedAt = System.currentTimeMillis()
        log("prepare_start refresh=$refresh")
        var location = if (packagedOnly) {
            platform.resolvePackagedRuntimeSkill(appContext)
        } else {
            platform.resolveRuntimeSkill(appContext, refresh = refresh)
        }
        log(
            "prepare_skill_resolved durationMs=${System.currentTimeMillis() - startedAt} " +
                "source=${location.source}",
        )
        val manifest = withContext(Dispatchers.IO) {
            val manifestFile = File(location.androidRoot, MANIFEST_PATH)
            require(manifestFile.isFile) { "clawbot_flow_skill_manifest_missing" }
            manifestFile.inputStream().use(::parseClawBotFlowRuntimeManifest)
        }
        if (ensurePython) {
            platform.ensurePython(appContext, manifest.pythonVersion)
            log(
                "prepare_python_ready durationMs=${System.currentTimeMillis() - startedAt} " +
                    "python=${manifest.pythonVersion}",
            )
        } else {
            log(
                "prepare_python_deferred durationMs=${System.currentTimeMillis() - startedAt} " +
                    "python=${manifest.pythonVersion}",
            )
        }
        location = platform.bootstrapRuntimeSkill(appContext, location)
        log(
            "prepare_bootstrap_ready durationMs=${System.currentTimeMillis() - startedAt}",
        )
        val runtime = withContext(Dispatchers.IO) {
            requireRuntimeFiles(location.androidRoot, manifest)
            alignPythonStoreWithRuntime(appContext, manifest)
            PreparedClawBotFlowRuntime(
                manifest = manifest,
                androidPythonSourceRoot = File(
                    location.androidRoot,
                    "scripts/runtime/python",
                ),
                shellPythonSourcePath = "${location.shellRoot}/scripts/runtime/python",
                shellSitePackagesPath =
                    "${location.shellRoot}/vendor/site-packages",
                shellOmniTransferRoot =
                    "${location.shellRoot}/scripts/runtime/.runtime/omnitransfer",
                shellOmniTransferCheckpointPath =
                    "${location.shellRoot}/scripts/runtime/.runtime/omnitransfer/" +
                        "src/omnitransfer/${manifest.clawbotTransferCheckpoint}",
                source = location.source,
            )
        }
        return runtime.also {
            prepared = it
            log(
                "prepare_ready durationMs=${System.currentTimeMillis() - startedAt} " +
                    "runtime=${manifest.version}",
            )
        }
    }

    private fun log(message: String) {
        runCatching { ClawBotLog.i(TAG, message) }
    }

    private fun requireRuntimeFiles(
        skillRoot: File,
        manifest: ClawBotFlowRuntimeManifest,
    ) {
        val required = requiredClawBotFlowRuntimePaths(manifest)
        val missing = required.filterNot { File(skillRoot, it).isFile }
        require(missing.isEmpty()) {
            "clawbot_flow_skill_runtime_incomplete:" + missing.joinToString(",")
        }
    }

    internal fun requiredClawBotFlowRuntimePaths(
        manifest: ClawBotFlowRuntimeManifest,
    ): List<String> = listOf(
            "scripts/runtime/python/clawbot_flow/bridge.py",
            "scripts/runtime/python/clawbot_flow/runlog.py",
            "vendor/site-packages/json_repair/__init__.py",
            "scripts/runtime/python/schemas/oob/oob_canonical_actions.v1.json",
            "scripts/runtime/python/schemas/oob/clawbot_flow_canonical_run_log.v1.json",
            "scripts/runtime/python/schemas/oob/clawbot_flow_function.v2.json",
            "scripts/runtime/python/schemas/oob/clawbot_flow_checker_rule.v2.json",
            "scripts/runtime/python/schemas/oob/clawbot_flow_android_bridge.v2.json",
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/runtime.py",
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/numpy_v9_matcher.py",
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/page_embedding.py",
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/unified_alignment.py",
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/visual_descriptor.py",
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/${manifest.clawbotTransferCheckpoint}",
        )

    private fun alignPythonStoreWithRuntime(
        context: Context,
        manifest: ClawBotFlowRuntimeManifest,
    ) {
        val storeDirectory = File(clawbotFlowInternalRoot(context), "clawbot_flow").apply { mkdirs() }
        alignClawBotFlowStoreWithRuntime(
            storeDirectory = storeDirectory,
            runtimeFingerprint = manifest.runtimeFingerprint(),
        )
    }

    private fun ClawBotFlowRuntimeManifest.runtimeFingerprint(): String = listOf(
        version,
        protocol,
        bridgeContractSha256,
        clawbotFlowCommit,
        clawbotFlowSourceSha256,
        clawbotFlowAdaptedSha256,
        clawbotTransferCommit,
        clawbotTransferSourceSha256,
        clawbotTransferCheckpoint,
        numpyVersion,
        jsonRepairVersion,
    ).joinToString(":")

    companion object {
        private const val TAG = "[ClawBotFlowRuntimeProvider]"
        const val SKILL_ID = "clawbot-flow-gui-runtime"
        private const val MANIFEST_PATH = "scripts/runtime/runtime.properties"
    }
}

fun alignClawBotFlowStoreWithRuntime(
    storeDirectory: File,
    runtimeFingerprint: String,
) {
    storeDirectory.mkdirs()
    val marker = File(storeDirectory, ".runtime_fingerprint")
    if (marker.takeIf(File::isFile)?.readText()?.trim() == runtimeFingerprint) return
    File(storeDirectory, "clawbot_flow.json.tmp").delete()
    marker.writeText(runtimeFingerprint)
}
