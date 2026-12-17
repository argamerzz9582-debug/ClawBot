package com.clawbot.ai.terminal

import android.content.Context
import com.ai.assistance.operit.terminal.TerminalManager
import com.ai.assistance.operit.terminal.provider.type.TerminalType
import com.ai.assistance.operit.terminal.setup.EnvironmentSetupLogic
import com.ai.assistance.operit.terminal.utils.SourceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class EmbeddedTerminalSetupManager(
    private val context: Context
) {
    private companion object {
        // Inventory can perform the first rootfs extraction as part of setup.
        const val SETUP_COMMAND_TIMEOUT_MS = 15 * 60 * 1000L
    }
    data class PackageDefinition(
        val id: String,
        val command: String,
        val categoryId: String
    )

    data class InstallResult(
        val success: Boolean,
        val message: String,
        val output: String = ""
    ) {
        fun toMap(): Map<String, Any?> = mapOf(
            "success" to success,
            "message" to message,
            "output" to output
        )
    }

    data class PackageInventoryItem(
        val ready: Boolean?,
        val version: String? = null
    ) {
        fun toMap(): Map<String, Any?> = mapOf(
            "ready" to ready,
            "version" to version
        )
    }

    data class InstallSessionSnapshot(
        val sessionId: String? = null,
        val running: Boolean = false,
        val completed: Boolean = false,
        val success: Boolean? = null,
        val message: String = "",
        val selectedPackageIds: List<String> = emptyList()
    ) {
        fun toMap(): Map<String, Any?> = mapOf(
            "sessionId" to sessionId,
            "running" to running,
            "completed" to completed,
            "success" to success,
            "message" to message,
            "selectedPackageIds" to selectedPackageIds
        )
    }

    private val sourceManager = SourceManager(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val installSessionMutex = Mutex()
    @Volatile
    private var installSessionSnapshot = InstallSessionSnapshot()

    private val packageDefinitions: List<PackageDefinition> =
        EnvironmentSetupLogic.packageDefinitions.map { pkg ->
            PackageDefinition(id = pkg.id, command = pkg.command, categoryId = pkg.categoryId)
        }

    suspend fun getPackageInstallStatus(
        packageIds: List<String> = packageDefinitions.map { it.id }
    ): Map<String, Boolean> = withContext(Dispatchers.IO) {
        val inventory = getPackageInventory()
        packageIds.associateWith { id ->
            checkNotNull(inventory[id]?.ready) { "The component $id detects failure, please re-detect and install it." }
        }
    }

    suspend fun getPackageInventory(): Map<String, PackageInventoryItem> = withContext(Dispatchers.IO) {
        withLocalTerminalManager { manager ->
            val packageIds = packageDefinitions.map { it.id }
            val result = manager.executeHiddenCommand(
                command = EnvironmentSetupLogic.buildInventoryProbeCommand(packageIds),
                executorKey = "embedded-terminal-setup-inventory",
                timeoutMs = SETUP_COMMAND_TIMEOUT_MS
            )
            val cleanedOutput = EmbeddedTerminalRuntime.trimTerminalOutput(
                EmbeddedTerminalRuntime.sanitizeTerminalNoise(
                    result.output.ifBlank { result.rawOutputPreview }
                )
            )
            if (!result.isOk || result.exitCode != 0) {
                val details = cleanedOutput
                    .ifBlank { result.rawOutputPreview.trim() }
                    .ifBlank { result.error.trim() }
                    .takeLast(1000)
                throw IllegalStateException(
                    if (details.isNotBlank()) {
                        "Environmental detection fails to confirm component status: $details"
                    } else {
                        "Environment check failed; unable to confirm component status."
                    }
                )
            }
            val parsed = EnvironmentSetupLogic.parseInventoryProbeOutput(cleanedOutput)
            packageDefinitions.associate { pkg ->
                val probe = parsed[pkg.id]
                pkg.id to PackageInventoryItem(
                    ready = probe?.ready,
                    version = probe?.version
                )
            }
        }
    }

    suspend fun installPackages(
        selectedPackageIds: List<String>,
        onProgress: suspend (kind: String, message: String) -> Unit = { _, _ -> }
    ): InstallResult = withContext(Dispatchers.IO) {
        val requestedIds = selectedPackageIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (requestedIds.isEmpty()) {
            return@withContext InstallResult(
                success = false,
                message = "Please select at least one component that needs to be installed."
            )
        }

        try {
            onProgress("status", "Checking selected development tools")
            val currentStatus = getPackageInstallStatus(requestedIds)
            val installIds = requestedIds.filter { currentStatus[it] != true }
            if (installIds.isEmpty()) {
                onProgress("status", "Selected development tools are ready")
                return@withContext InstallResult(
                    success = true,
                    message = "All selected components are already installed."
                )
            }

            val commands = buildInstallCommands(installIds)
            if (commands.isEmpty()) {
                return@withContext InstallResult(
                    success = false,
                    message = "No installation command is generated, check the selected component."
                )
            }

            onProgress("status", "Installing selected development tools: ${installIds.joinToString(", ")}")
            val commandSequence = commands + EnvironmentSetupLogic.buildValidationCommands(installIds)
            val output = StringBuilder()
            val hiddenResult = withLocalTerminalManager { manager ->
                manager.executeHiddenCommand(
                    command = EnvironmentSetupLogic.buildAnnotatedInstallExecutionCommand(commandSequence),
                    executorKey = "embedded-terminal-setup",
                    timeoutMs = SETUP_COMMAND_TIMEOUT_MS,
                    onOutputChunk = { chunk ->
                        val normalized = chunk.replace("\r\n", "\n").replace('\r', '\n')
                        if (normalized.isNotBlank()) {
                            output.append(normalized)
                            if (!normalized.endsWith("\n")) {
                                output.append('\n')
                            }
                            onProgress("output", normalized)
                        }
                    }
                )
            }

            if (!hiddenResult.isOk || hiddenResult.exitCode != 0) {
                val details = hiddenResult.output.trim()
                    .ifBlank { hiddenResult.rawOutputPreview.trim() }
                    .ifBlank { hiddenResult.error.trim() }
                return@withContext InstallResult(
                    success = false,
                    message = if (details.isNotBlank()) {
                        "Environmental configuration failure: $details"
                    } else {
                        "Environment setup failed. Please try again later."
                    },
                    output = output.toString().trim()
                )
            }

            onProgress("status", "Verifying selected development tools")
            val refreshedStatus = getPackageInstallStatus(installIds)
            val remaining = installIds.filter { refreshedStatus[it] != true }
            if (remaining.isNotEmpty()) {
                val diagnostics = buildPostInstallDiagnostics(remaining)
                return@withContext InstallResult(
                    success = false,
                    message = buildInstallValidationFailureMessage(
                        remaining = remaining,
                        diagnostics = diagnostics
                    ),
                    output = output.toString().trim()
                )
            }

            onProgress("status", "Development environment setup complete")
            InstallResult(
                success = true,
                message = "Environment configuration completed: ${installIds.joinToString(", ")}",
                output = output.toString().trim()
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onProgress("error", error.message ?: "Environment setup failed. Please try again later.")
            InstallResult(
                success = false,
                message = error.message ?: "Environment setup failed. Please try again later."
            )
        }
    }

    fun getInstallSessionSnapshot(): InstallSessionSnapshot = installSessionSnapshot

    suspend fun startInstallSession(selectedPackageIds: List<String>): InstallSessionSnapshot =
        withContext(Dispatchers.IO) {
            val requestedIds = selectedPackageIds
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            if (requestedIds.isEmpty()) {
                val snapshot = InstallSessionSnapshot(
                    running = false,
                    completed = true,
                    success = false,
                    message = "Please select at least one component that needs to be installed.",
                    selectedPackageIds = emptyList()
                )
                updateInstallSessionSnapshot(snapshot)
                return@withContext snapshot
            }

            installSessionMutex.withLock {
                val currentSnapshot = installSessionSnapshot
                if (currentSnapshot.running && !currentSnapshot.sessionId.isNullOrBlank()) {
                    return@withLock currentSnapshot
                }

                val currentStatus = getPackageInstallStatus(requestedIds)
                val installIds = requestedIds.filter { currentStatus[it] != true }
                if (installIds.isEmpty()) {
                    val snapshot = InstallSessionSnapshot(
                        running = false,
                        completed = true,
                        success = true,
                        message = "All selected components are already installed.",
                        selectedPackageIds = requestedIds
                    )
                    updateInstallSessionSnapshot(snapshot)
                    return@withLock snapshot
                }

                val commands = buildInstallCommands(installIds)
                if (commands.isEmpty()) {
                    val snapshot = InstallSessionSnapshot(
                        running = false,
                        completed = true,
                        success = false,
                        message = "No installation command is generated, check the selected component.",
                        selectedPackageIds = installIds
                    )
                    updateInstallSessionSnapshot(snapshot)
                    return@withLock snapshot
                }

                withLocalTerminalManager { manager ->
                    val previousSessionId = currentSnapshot.sessionId
                    if (!currentSnapshot.running && !previousSessionId.isNullOrBlank()) {
                        runCatching { manager.closeSession(previousSessionId) }
                    }

                    val session = manager.createNewSession("Environment Config", TerminalType.LOCAL)
                    manager.switchToSession(session.id)

                    val startedSnapshot = InstallSessionSnapshot(
                        sessionId = session.id,
                        running = true,
                        completed = false,
                        success = null,
                        message = "The environment configuration is in progress, please view the installation output at the terminal below.",
                        selectedPackageIds = installIds
                    )
                    updateInstallSessionSnapshot(startedSnapshot)

                    val commandSequence = commands + EnvironmentSetupLogic.buildValidationCommands(installIds)
                    scope.launch {
                        withLocalTerminalManager { sessionManager ->
                            sessionManager.sendCommandToSession(
                                sessionId = session.id,
                                command = EnvironmentSetupLogic.buildAnnotatedInstallExecutionCommand(commandSequence)
                            )
                        }
                    }

                    startedSnapshot
                }
            }
        }

    suspend fun dismissInstallSession() = withContext(Dispatchers.IO) {
        installSessionMutex.withLock {
            val snapshot = installSessionSnapshot
            val sessionId = snapshot.sessionId
            if (!sessionId.isNullOrBlank()) {
                withLocalTerminalManager { manager ->
                    runCatching { manager.closeSession(sessionId) }
                }
            }
            updateInstallSessionSnapshot(InstallSessionSnapshot())
        }
    }

    private suspend fun <T> withLocalTerminalManager(
        block: suspend (TerminalManager) -> T
    ): T {
        val manager = TerminalManager.getInstance(context)
        val previousType = manager.getPreferredTerminalType()
        manager.setPreferredTerminalType(TerminalType.LOCAL)
        return try {
            block(manager)
        } finally {
            manager.setPreferredTerminalType(previousType)
        }
    }

    private suspend fun updateInstallSessionSnapshot(snapshot: InstallSessionSnapshot) {
        installSessionSnapshot = snapshot
    }

    private fun buildInstallCommands(selectedPackageIds: List<String>): List<String> {
        return EnvironmentSetupLogic.buildInstallCommands(
            selectedPackageIds = selectedPackageIds,
            sourceManager = sourceManager,
            context = context,
        )
    }

    private suspend fun buildPostInstallDiagnostics(remainingIds: List<String>): String {
        if (!remainingIds.contains("nodejs")) {
            return ""
        }
        return withLocalTerminalManager { manager ->
            val result = manager.executeHiddenCommand(
                command = """
                    echo "node_path=${'$'}(command -v node 2>/dev/null || echo missing)"
                    echo "node_realpath=${'$'}(readlink -f "${'$'}(command -v node 2>/dev/null)" 2>/dev/null || echo missing)"
                    echo "node_version=${'$'}(node -v 2>&1 || echo missing)"
                    echo "npm_path=${'$'}(command -v npm 2>/dev/null || echo missing)"
                    echo "npm_version=${'$'}(npm -v 2>&1 || echo missing)"
                """.trimIndent(),
                executorKey = "embedded-terminal-setup-nodejs-diagnostics",
                timeoutMs = 20_000L
            )
            EmbeddedTerminalRuntime.trimTerminalOutput(
                EmbeddedTerminalRuntime.sanitizeTerminalNoise(
                    result.output.ifBlank { result.rawOutputPreview }
                )
            ).trim()
        }
    }

    private fun buildInstallValidationFailureMessage(
        remaining: List<String>,
        diagnostics: String,
        tailOutput: String = ""
    ): String {
        val message = StringBuilder("The following components have not yet passed the check after installation: ${remaining.joinToString(", ")}")
        if (diagnostics.isNotBlank()) {
            message.append("\n")
            message.append(diagnostics)
        }
        if (tailOutput.isNotBlank()) {
            message.append("\n")
            message.append(tailOutput)
        }
        return message.toString()
    }

    private suspend fun checkPackageInstalled(
        manager: TerminalManager,
        pkg: PackageDefinition
    ): Boolean {
        val command = EnvironmentSetupLogic.buildCheckCommand(pkg.id, pkg.command)
        val result = manager.executeHiddenCommand(
            command = command,
            executorKey = "embedded-terminal-setup-check-${pkg.id}",
            timeoutMs = 20_000L
        )
        val output = result.output.trim()
        if (!result.isOk && output.isBlank()) {
            return false
        }
        return EnvironmentSetupLogic.isPackageInstalled(pkg.id, output)
    }
}
