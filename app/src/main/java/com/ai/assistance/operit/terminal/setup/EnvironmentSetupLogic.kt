package com.ai.assistance.operit.terminal.setup

import android.content.Context
import com.clawbot.ai.agent.runtime.ANTIGRAVITY_RUNTIME_HEALTH_COMMAND
import com.clawbot.ai.agent.runtime.AcpAgentCatalog
import com.clawbot.ai.agent.runtime.KIMI_CODE_NATIVE_HEALTH_COMMAND
import com.clawbot.ai.agent.runtime.KIMI_CODE_NPM_INSTALL_COMMAND
import com.clawbot.ai.agent.runtime.PI_RUNTIME_HEALTH_COMMAND
import com.ai.assistance.operit.terminal.utils.SourceManager
import com.rk.terminal.runtime.UbuntuRepositoryManager
import com.rk.terminal.ui.screens.settings.WorkingMode

object EnvironmentSetupLogic {
    data class PackageDefinition(
        val id: String,
        val command: String,
        val categoryId: String
    )

    private const val KIMI_CODE_VERSION_COMMAND = "kimi --version"

    /**
     * A setup run that is killed mid-install (app closed, terminal session
     * dropped) leaves dpkg in the "interrupted" state. Every later apt
     * command then fails immediately with exit code 100 —
     * "E: dpkg was interrupted, you must manually run 'dpkg --configure -a'" —
     * which previously surfaced only as a generic "Environment setup failed
     * with exit code: 100". Recover before touching apt: clear stale
     * package-manager locks, finish pending dpkg configuration, and let apt
     * repair half-installed dependencies. Every step is best-effort
     * (`|| true`) so recovery never masks the diagnostics of the real setup
     * commands that run after it. Ubuntu-only: Alpine has no dpkg.
     */
    internal val UBUNTU_DPKG_RECOVERY_COMMAND =
        "rm -f /var/lib/dpkg/lock-frontend /var/lib/dpkg/lock " +
            "/var/lib/apt/lists/lock /var/cache/apt/archives/lock || true; " +
            "dpkg --configure -a || true; " +
            "DEBIAN_FRONTEND=noninteractive apt-get -f install -y || true"

    val packageDefinitions: List<PackageDefinition> = listOf(
        PackageDefinition("nodejs", "node --version", "dev"),
        PackageDefinition("npm", "npm --version", "dev"),
        PackageDefinition("git", "git --version", "dev"),
        PackageDefinition("python", "python3 --version", "dev"),
        PackageDefinition("uv", "uv --version", "dev"),
        PackageDefinition("pip", "pip3 --version", "dev"),
        PackageDefinition("codex", "codex --version", "ai"),
        // claude-agent-acp is a long-lived ACP stdio server and does not
        // implement a terminating --version command.  Probing it by
        // launching the process blocks the setup coroutine forever; presence
        // of the installed executable is the safe readiness check.
        PackageDefinition("claude_code", "command -v claude-agent-acp", "ai"),
        PackageDefinition("opencode", "opencode --version", "ai"),
        PackageDefinition("kimi", KIMI_CODE_NATIVE_HEALTH_COMMAND, "ai"),
        PackageDefinition("pi", PI_RUNTIME_HEALTH_COMMAND, "ai"),
        PackageDefinition("antigravity", ANTIGRAVITY_RUNTIME_HEALTH_COMMAND, "ai"),
        PackageDefinition("ssh_client", "ssh -V 2>&1", "ssh"),
        PackageDefinition("sshpass", "sshpass -V 2>&1", "ssh"),
        PackageDefinition("openssh_server", "sshd -V 2>&1", "ssh")
    )

    data class PackageProbeResult(
        val ready: Boolean?,
        val version: String?
    )

    private data class ValidationCheck(
        val label: String,
        val command: String
    )

    private val alpineInstallPackageMap = linkedMapOf(
        "bash" to listOf("bash"),
        "curl" to listOf("curl"),
        "ripgrep" to listOf("ripgrep"),
        "tmux" to listOf("tmux"),
        "xz" to listOf("xz"),
        "nodejs" to listOf("nodejs", "npm"),
        "npm" to listOf("npm"),
        "git" to listOf("git"),
        "codex" to listOf("nodejs", "npm", "git", "bash", "curl", "ripgrep"),
        "claude_code" to listOf("nodejs", "npm", "git", "bash", "curl", "ripgrep"),
        "opencode" to listOf("nodejs", "npm", "git", "bash", "curl", "ripgrep"),
        "kimi" to listOf("nodejs", "npm", "git", "bash", "curl", "ripgrep"),
        "pi" to listOf("nodejs", "npm", "git", "bash", "curl", "ripgrep"),
        "antigravity" to listOf("nodejs", "git", "bash", "curl", "tar", "gzip", "ca-certificates"),
        "python" to listOf("python3"),
        "pip" to listOf("py3-pip"),
        "uv" to listOf("python3", "py3-pip"),
        "ssh_client" to listOf("openssh-client-default"),
        "sshpass" to listOf("sshpass"),
        "openssh_server" to listOf("openssh-server")
    )

    private val ubuntuInstallPackageMap = linkedMapOf(
        "bash" to listOf("bash"),
        "curl" to listOf("curl"),
        "ripgrep" to listOf("ripgrep"),
        "tmux" to listOf("tmux"),
        "xz" to listOf("xz-utils"),
        "nodejs" to listOf("nodejs"),
        "npm" to listOf("nodejs"),
        "git" to listOf("git"),
        "codex" to listOf("nodejs", "git", "bash", "curl", "ripgrep"),
        "claude_code" to listOf("nodejs", "git", "bash", "curl", "ripgrep"),
        "opencode" to listOf("nodejs", "git", "bash", "curl", "ripgrep"),
        "kimi" to listOf("nodejs", "git", "bash", "curl", "ripgrep"),
        "pi" to listOf("nodejs", "git", "bash", "curl", "ripgrep"),
        "antigravity" to listOf("nodejs", "git", "bash", "curl", "tar", "gzip", "ca-certificates"),
        "python" to listOf("python3"),
        "pip" to listOf("python3-pip"),
        "uv" to listOf("python3", "python3-pip"),
        "ssh_client" to listOf("openssh-client"),
        "sshpass" to listOf("sshpass"),
        "openssh_server" to listOf("openssh-server")
    )

    fun buildInstallCommands(
        selectedPackageIds: List<String>,
        sourceManager: SourceManager,
        context: Context? = null,
    ): List<String> {
        return buildInstallCommands(
            selectedPackageIds = selectedPackageIds,
            repositorySetupCommand = sourceManager.buildRepositorySetupCommand(),
            workingMode = sourceManager.distributionWorkingMode,
            harnessInstallCommands = context?.let(::catalogInstallCommands).orEmpty(),
        )
    }

    internal fun buildInstallCommands(
        selectedPackageIds: List<String>,
        repositorySetupCommand: String,
        workingMode: Int = WorkingMode.ALPINE,
        harnessInstallCommands: Map<String, String> = emptyMap(),
    ): List<String> {
        val requested = selectedPackageIds
            .map(::canonicalPackageId)
            .toSet()
        if (requested.isEmpty()) {
            return emptyList()
        }
        val repoSetup = repositorySetupCommand.trim()
        val installPackageMap = if (workingMode == WorkingMode.UBUNTU) {
            ubuntuInstallPackageMap
        } else {
            alpineInstallPackageMap
        }
        val systemPackages = requested
            .flatMap { installPackageMap[it].orEmpty() }
            .distinct()

        val commands = mutableListOf<String>()
        if (repoSetup.isNotBlank()) {
            commands += repoSetup
        }
        if (
            workingMode == WorkingMode.UBUNTU &&
            requested.any { it == "nodejs" || it == "npm" || it in NPM_AGENT_PACKAGE_IDS }
        ) {
            commands += UbuntuRepositoryManager.buildNodeRepositorySetupCommand()
        }
        if (systemPackages.isNotEmpty()) {
            commands += if (workingMode == WorkingMode.UBUNTU) {
                "apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends ${systemPackages.joinToString(" ")}"
            } else {
                buildAlpinePackageInstallCommand(systemPackages)
            }
        }

        if ("python" in requested || "pip" in requested || "uv" in requested) {
            commands += "ln -sf /usr/bin/python3 /usr/local/bin/python || true"
        }
        if ("pip" in requested || "uv" in requested) {
            commands += "ln -sf /usr/bin/pip3 /usr/local/bin/pip || true"
        }
        if ("uv" in requested) {
            commands += if (workingMode == WorkingMode.UBUNTU) {
                "python3 -m pip install --break-system-packages --upgrade uv"
            } else {
                "if ! apk add --no-cache uv; then python3 -m pip install --break-system-packages --upgrade uv; fi"
            }
        }
        if (requested.any { it in NPM_AGENT_PACKAGE_IDS }) {
            commands += "mkdir -p /root/.npm-global/bin"
            commands += "npm config set prefix /root/.npm-global"
            commands += "export PATH=\"/root/.npm-global/bin:${'$'}PATH\""
        }
        if ("codex" in requested) {
            commands += "npm install -g --no-audit --no-fund @openai/codex@latest"
            commands += "ln -sf /root/.npm-global/bin/codex /usr/local/bin/codex || true"
        }
        if ("claude_code" in requested) {
            commands += "npm install -g --no-audit --no-fund @agentclientprotocol/claude-agent-acp@latest"
            commands += "ln -sf /root/.npm-global/bin/claude-agent-acp /usr/local/bin/claude-agent-acp || true"
        }
        if ("opencode" in requested) {
            commands += harnessInstallCommands["opencode"]
                ?: throw IllegalStateException(
                    "The ACP Harness catalog is required to install OpenCode."
                )
            commands += "ln -sf /root/.npm-global/bin/opencode /usr/local/bin/opencode || true"
        }

        if ("kimi" in requested) {
            commands += KIMI_CODE_NPM_INSTALL_COMMAND
            commands += "ln -sf /root/.npm-global/bin/kimi /usr/local/bin/kimi || true"
        }
        if ("pi" in requested) {
            commands += harnessInstallCommands["pi"]
                ?: throw IllegalStateException("The ACP Harness catalog is required to install Pi.")
            commands += "ln -sf /root/.npm-global/bin/clawbot-pi-acp /usr/local/bin/clawbot-pi-acp || true"
        }
        if ("antigravity" in requested) {
            commands += harnessInstallCommands["antigravity"]
                ?: throw IllegalStateException("The ACP Harness catalog is required to install Antigravity.")
            commands += "ln -sf /root/.npm-global/bin/agy /usr/local/bin/agy || true"
        }
        if ("openssh_server" in requested) {
            commands += "mkdir -p /var/run/sshd /etc/ssh"
            commands += "ssh-keygen -A || true"
        }

        if (workingMode == WorkingMode.UBUNTU && commands.isNotEmpty()) {
            // Must run before the first apt command (repository setup) so an
            // interrupted dpkg state from a previous attempt cannot abort the
            // whole run with exit code 100. Only added when there is real
            // work to do — a retired-harness selection must stay empty.
            commands.add(0, UBUNTU_DPKG_RECOVERY_COMMAND)
        }
        return commands
    }

    private fun catalogInstallCommands(context: Context): Map<String, String> =
        AcpAgentCatalog.load(context).agents.mapNotNull { profile ->
            val packageId = profile.officialRuntime?.terminalPackageId ?: return@mapNotNull null
            val command = profile.officialRuntime?.managedInstallCommand
                ?: return@mapNotNull null
            packageId to command
        }.toMap()

    // A fresh shell keeps errexit effective even when the caller checks the
    // result with `if`/`&&`. Preserve exports across steps in this same shell.
    internal fun buildInstallExecutionCommand(commands: List<String>): String {
        val script = commands.joinToString("\n").ifBlank { ":" }
        return "/bin/sh -e -c '" + script.replace("'", "'\"'\"'") + "'"
    }

    /**
     * Same single-shell contract as [buildInstallExecutionCommand] — exports
     * persist across steps and errexit still aborts at the first failure —
     * but prints a per-step banner first so the live terminal/UI log shows
     * exactly which install step is running (and which one failed) instead of
     * an undifferentiated stream of apt output.
     */
    internal fun buildAnnotatedInstallExecutionCommand(commands: List<String>): String {
        if (commands.isEmpty()) return buildInstallExecutionCommand(commands)
        val total = commands.size
        val annotated = commands.mapIndexed { index, command ->
            val label = command
                .trim()
                .replace("\\", "")
                .replace("'", "")
                .replace("\n", " ")
                .take(60)
            "printf '\\033[34;1m[*]\\033[0m Step %d/%d: %s\\n' " +
                "${index + 1} $total '$label'\n" +
                command
        }.joinToString("\n")
        return "/bin/sh -e -c '" + annotated.replace("'", "'\"'\"'") + "'"
    }

    internal fun buildSetupScript(
        commands: List<String>,
        selectedPackageIds: List<String> = emptyList(),
        workingMode: Int = WorkingMode.ALPINE
    ): String {
        val validationChecks = buildValidationChecks(selectedPackageIds).let { checks ->
            if (workingMode != WorkingMode.UBUNTU) {
                checks
            } else {
                // Post-install verification before "ready" is printed: the
                // package manager must exist and the resolver config must be
                // present, otherwise apt would break on the next run.
                checks + listOf(
                    ValidationCheck("APT package manager", "command -v apt-get >/dev/null 2>&1"),
                    ValidationCheck("DNS resolver config", "test -e /etc/resolv.conf"),
                )
            }
        }
        val distributionName = if (workingMode == WorkingMode.UBUNTU) "Ubuntu" else "Alpine"
        return buildString {
            appendLine("#!/bin/sh")
            appendLine("""printf '\033[34;1m[*]\033[0m Starting the $distributionName development environment setup\n'""")
            appendLine("run_setup() {")
            appendLine("  ${buildInstallExecutionCommand(commands)}")
            appendLine("}")
            if (validationChecks.isNotEmpty()) {
                appendLine("run_validate() {")
                appendLine("  set -e")
                validationChecks.forEach { check ->
                    appendLine("""  printf '\033[34;1m[*]\033[0m Checking ${check.label}\n'""")
                    appendLine("  if ! (${check.command}); then")
                    appendLine("""    printf '\033[31;1m[!]\033[0m Check failed: ${check.label}\n'""")
                    appendLine("    return 1")
                    appendLine("  fi")
                }
                appendLine("}")
            }
            val setupCondition = if (validationChecks.isEmpty()) {
                "run_setup"
            } else {
                "run_setup && run_validate"
            }
            appendLine("if $setupCondition; then")
            appendLine("""  printf '\033[32;1m[+]\033[0m The selected environment is ready\n'""")
            appendLine("else")
            appendLine("  status=\$?")
            appendLine(
                """  printf '\033[31;1m[!]\033[0m Environment setup failed with exit code: %s\n' "${'$'}status" """,
            )
            if (workingMode == WorkingMode.UBUNTU) {
                appendLine(
                    """  if [ "${'$'}status" -eq 100 ]; then printf '\033[33;1m[!]\033[0m apt/dpkg reported an interrupted package state; re-run setup or use Repair in Settings to recover\n'; fi""",
                )
            }
            appendLine("fi")
            appendLine("echo")
            appendLine("if [ -x /bin/bash ]; then exec /bin/bash -l; else exec /bin/sh -l; fi")
        }.trimEnd()
    }

    internal fun buildValidationCommands(selectedPackageIds: List<String>): List<String> {
        return buildValidationChecks(selectedPackageIds).map { check ->
            "{ printf '\\033[34;1m[*]\\033[0m Checking ${check.label}\\n'; " +
                "if ! (${check.command}); then " +
                "printf '\\033[31;1m[!]\\033[0m Check failed: ${check.label}\\n'; exit 1; " +
                "fi; }"
        }
    }

    fun buildInventoryProbeCommand(selectedPackageIds: List<String>): String {
        val requested = selectedPackageIds
            .map(::canonicalPackageId)
            .filter { id -> packageDefinitions.any { it.id == id } }
            .distinct()
        if (requested.isEmpty()) {
            return buildCoreHealthProbeSnippet()
        }
        return buildCoreHealthProbeSnippet() + "\n" + requested.joinToString(separator = "\n") { packageId ->
            when (packageId) {
                "nodejs" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "command -v node >/dev/null 2>&1 && node -e 'process.cwd(); if (Number(process.versions.node.split(\".\")[0]) < 22) process.exit(1)' >/dev/null 2>&1",
                    versionCommand = "node --version"
                )
                "npm" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "command -v npm >/dev/null 2>&1 && npm --version >/dev/null 2>&1",
                    versionCommand = "npm --version"
                )
                "git" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "command -v git >/dev/null 2>&1",
                    versionCommand = "git --version"
                )
                "python" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "command -v python3 >/dev/null 2>&1 && python3 -c 'import os; os.getcwd()' >/dev/null 2>&1",
                    versionCommand = "python3 --version"
                )
                "uv" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "command -v uv >/dev/null 2>&1 && uv --version >/dev/null 2>&1",
                    versionCommand = "uv --version"
                )
                "pip" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "command -v pip3 >/dev/null 2>&1 && pip3 --version >/dev/null 2>&1",
                    versionCommand = "pip3 --version"
                )
                "codex" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "PATH=\"/root/.npm-global/bin:${'$'}PATH\"; export PATH; command -v codex >/dev/null 2>&1 && codex --version >/dev/null 2>&1",
                    versionCommand = "codex --version"
                )
                "claude_code" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "PATH=\"/root/.npm-global/bin:${'$'}PATH\"; export PATH; command -v claude-agent-acp >/dev/null 2>&1",
                    versionCommand = "command -v claude-agent-acp"
                )
                "opencode" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "PATH=\"/root/.npm-global/bin:${'$'}PATH\"; export PATH; command -v opencode >/dev/null 2>&1 && opencode --version >/dev/null 2>&1",
                    versionCommand = "opencode --version"
                )
                "pi" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = PI_RUNTIME_HEALTH_COMMAND,
                    versionCommand = "clawbot-pi-acp --version",
                )
                "kimi" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = KIMI_CODE_NATIVE_HEALTH_COMMAND,
                    versionCommand = KIMI_CODE_VERSION_COMMAND,
                )
                "antigravity" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = ANTIGRAVITY_RUNTIME_HEALTH_COMMAND,
                    versionCommand = "AGY_CLI_DISABLE_AUTO_UPDATE=true agy --version",
                )
                "ssh_client" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "command -v ssh >/dev/null 2>&1",
                    versionCommand = "ssh -V 2>&1"
                )
                "sshpass" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "command -v sshpass >/dev/null 2>&1",
                    versionCommand = "sshpass -V 2>&1"
                )
                "openssh_server" -> buildProbeSnippet(
                    packageId = packageId,
                    commandCheck = "command -v sshd >/dev/null 2>&1",
                    versionCommand = "sshd -V 2>&1"
                )
                else -> buildMissingProbeSnippet(packageId)
            }
        }
    }

    fun parseInventoryProbeOutput(output: String): Map<String, PackageProbeResult> {
        return output
            .lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.startsWith("__CLAWBOT_ENV__\t") }
            .mapNotNull { line ->
                val parts = line.split('\t', limit = 4)
                if (parts.size < 3) {
                    return@mapNotNull null
                }
                val packageId = canonicalPackageId(parts[1])
                val ready = when (parts[2]) {
                    "READY" -> true
                    "MISSING" -> false
                    "ERROR" -> null
                    else -> return@mapNotNull null
                }
                val version = parts.getOrNull(3)?.trim()?.ifBlank { null }
                packageId to PackageProbeResult(
                    ready = ready,
                    version = version
                )
            }
            .toMap()
    }

    fun buildCheckCommand(pkgId: String, command: String): String {
        val actual = when (canonicalPackageId(pkgId)) {
            "bash" -> "command -v bash"
            "curl" -> "command -v curl"
            "git" -> "command -v git"
            "nodejs" -> "command -v node && node -e 'process.cwd()'"
            "npm" -> "command -v npm && npm --version"
            "python" -> "command -v python3 && python3 -c 'import os; os.getcwd()'"
            "pip" -> "command -v pip3 && pip3 --version"
            "uv" -> "command -v uv && uv --version"
            "codex" -> "PATH=\"/root/.npm-global/bin:${'$'}PATH\"; export PATH; command -v codex && codex --version"
            "claude_code" -> "PATH=\"/root/.npm-global/bin:${'$'}PATH\"; export PATH; command -v claude-agent-acp"
            "opencode" -> "PATH=\"/root/.npm-global/bin:${'$'}PATH\"; export PATH; command -v opencode && opencode --version"
            "kimi" -> KIMI_CODE_NATIVE_HEALTH_COMMAND
            "pi" -> PI_RUNTIME_HEALTH_COMMAND
            "ripgrep" -> "command -v rg"
            "tmux" -> "command -v tmux"
            "xz" -> "command -v xz"
            "ssh_client" -> "command -v ssh"
            "sshpass" -> "command -v sshpass"
            "openssh_server" -> "command -v sshd"
            else -> command
        }
        return "if { $actual; } >/dev/null 2>&1; then echo INSTALLED; else echo MISSING; fi"
    }

    fun isPackageInstalled(pkgId: String, output: String): Boolean {
        val normalized = output.trim()
        val canonicalId = canonicalPackageId(pkgId)
        return normalized.contains("INSTALLED") || normalized.contains(canonicalId, ignoreCase = true)
    }

    private fun canonicalPackageId(packageId: String): String {
        return when (packageId.trim()) {
            "python3" -> "python"
            "pip3" -> "pip"
            "ssh" -> "ssh_client"
            "openssh_client" -> "ssh_client"
            "ssh_server" -> "openssh_server"
            "claude", "claude-code" -> "claude_code"
            "kimi-code", "kimi_code" -> "kimi"
            "pi-acp", "clawbot-pi-acp" -> "pi"
            "antigravity-acp", "agy" -> "antigravity"
            else -> packageId.trim()
        }
    }

    private fun buildValidationChecks(selectedPackageIds: List<String>): List<ValidationCheck> {
        val requested = selectedPackageIds
            .map(::canonicalPackageId)
            .filter { id ->
                alpineInstallPackageMap.containsKey(id) ||
                    ubuntuInstallPackageMap.containsKey(id) ||
                    packageDefinitions.any { it.id == id }
            }
            .distinct()
            .toSet()
        if (requested.isEmpty()) {
            return emptyList()
        }

        val checks = linkedMapOf(
            "Basic directory operations" to "cd /root >/dev/null 2>&1 && /bin/pwd >/dev/null 2>&1"
        )
        fun add(label: String, command: String) {
            checks.putIfAbsent(label, command)
        }

        if (
            requested.any {
                it == "nodejs" || it == "npm" || it in NPM_AGENT_PACKAGE_IDS
            }
        ) {
            add(
                "Node.js 22+",
                "node -e 'process.cwd(); if (Number(process.versions.node.split(\".\")[0]) < 22) process.exit(1)' >/dev/null 2>&1"
            )
        }
        if (requested.any { it == "npm" || it in NPM_AGENT_PACKAGE_IDS }) {
            add("npm", "npm --version >/dev/null 2>&1")
        }
        if ("git" in requested || requested.any { it in NPM_AGENT_PACKAGE_IDS }) {
            add("Git", "git --version >/dev/null 2>&1")
        }
        if (requested.any { it == "python" || it == "pip" || it == "uv" }) {
            add("Python cwd", "python3 -c 'import os; os.getcwd()' >/dev/null 2>&1")
        }
        if ("pip" in requested || "uv" in requested) {
            add("pip", "pip3 --version >/dev/null 2>&1")
        }
        if ("uv" in requested) {
            add("uv", "uv --version >/dev/null 2>&1")
        }
        if ("codex" in requested) {
            add(
                "Codex CLI",
                "PATH=\"/root/.npm-global/bin:${'$'}PATH\"; export PATH; codex --version >/dev/null 2>&1"
            )
        }
        if ("claude_code" in requested) {
            add(
                "Claude ACP adapter",
                "PATH=\"/root/.npm-global/bin:${'$'}PATH\"; export PATH; command -v claude-agent-acp >/dev/null 2>&1"
            )
        }
        if ("opencode" in requested) {
            add(
                "OpenCode CLI",
                "PATH=\"/root/.npm-global/bin:${'$'}PATH\"; export PATH; opencode --version >/dev/null 2>&1"
            )
        }
        if ("kimi" in requested) {
            add("Kimi Code", KIMI_CODE_NATIVE_HEALTH_COMMAND)
        }
        if ("pi" in requested) {
            add("Pi ACP adapter", PI_RUNTIME_HEALTH_COMMAND)
        }
        if ("ssh_client" in requested) {
            add("SSH client", "ssh -V >/dev/null 2>&1")
        }
        if ("sshpass" in requested) {
            add("sshpass", "sshpass -V >/dev/null 2>&1")
        }
        if ("openssh_server" in requested) {
            add("OpenSSH server", "command -v sshd >/dev/null 2>&1")
        }

        return checks.map { (label, command) -> ValidationCheck(label, command) }
    }

    private fun buildCoreHealthProbeSnippet(): String {
        return """
            if ! (cd /root && /bin/pwd >/dev/null); then
              printf '__CLAWBOT_ENV__\t%s\tBROKEN\t%s\n' 'core' 'cwd syscall failed'
              exit 38
            fi
        """.trimIndent()
    }

    private fun buildProbeSnippet(
        packageId: String,
        commandCheck: String,
        versionCommand: String
    ): String {
        return """
            (
            if $commandCheck; then
              if ! version="${'$'}($versionCommand 2>&1)"; then
                printf '__CLAWBOT_ENV__\t%s\tERROR\t\n' '$packageId'
                exit 0
              fi
              version="${'$'}(printf '%s\n' "${'$'}version" | head -n 1 | tr '\r' ' ')"
              printf '__CLAWBOT_ENV__\t%s\tREADY\t%s\n' '$packageId' "${'$'}version"
            else
              printf '__CLAWBOT_ENV__\t%s\tMISSING\t\n' '$packageId'
            fi
            ) || printf '__CLAWBOT_ENV__\t%s\tERROR\t\n' '$packageId'
        """.trimIndent()
    }

    private fun buildMissingProbeSnippet(packageId: String): String {
        return "printf '__CLAWBOT_ENV__\t%s\tMISSING\t\n' '$packageId'"
    }

    private val NPM_AGENT_PACKAGE_IDS = setOf(
        "codex",
        "claude_code",
        "opencode",
        "kimi",
        "pi",
    )
}
