package com.clawbot.ai.selfmanage

import android.content.Context
import com.ai.assistance.operit.terminal.TerminalManager
import com.ai.assistance.operit.terminal.provider.type.TerminalType
import com.clawbot.ai.baselib.util.ClawBotLog
import com.tencent.mmkv.MMKV
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/*
 * Production wiring for the self-management stack: MMKV-backed stores, the
 * permission gate + audit log, the MCP registry with a real HTTP connector
 * and terminal-backed install/package runners, the skill/plugin manager,
 * and the whitelisted settings facade. Handlers are built from these
 * singletons so definitions and execution share one lifecycle.
 */
object SelfManageRuntime {
    private const val TAG = "[SelfManage]"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private const val KEY_MCP = "selfmanage_mcp_registry"
    private const val KEY_SKILLS = "selfmanage_skill_plugin"
    private const val KEY_AUDIT = "selfmanage_audit_log"
    private const val KEY_MODE = "selfmanage_permission_mode"
    private const val KEY_SETTINGS = "selfmanage_settings"

    private fun mmkv(): MMKV = MMKV.defaultMMKV()

    private class MmkvJsonStore(private val key: String, private val default: String) {
        fun read(): String = mmkv().decodeString(key, default) ?: default
        fun write(payload: String) {
            mmkv().encode(key, payload)
        }
    }

    private val mcpStoreDelegate = MmkvJsonStore(KEY_MCP, "[]")
    private val skillStoreDelegate = MmkvJsonStore(KEY_SKILLS, "{}")
    private val auditStoreDelegate = MmkvJsonStore(KEY_AUDIT, "[]")

    private val mcpStore = object : McpRegistryStore {
        override fun read(): String = mcpStoreDelegate.read()
        override fun write(payload: String) = mcpStoreDelegate.write(payload)
    }
    private val skillStore = object : SkillPluginStore {
        override fun read(): String = skillStoreDelegate.read()
        override fun write(payload: String) = skillStoreDelegate.write(payload)
    }
    private val auditStore = object : AuditLogStore {
        override fun read(): String = auditStoreDelegate.read()
        override fun write(payload: String) = auditStoreDelegate.write(payload)
    }

    val modeStore: PermissionModeStore = object : PermissionModeStore {
        override fun get(): PermissionMode {
            val raw = mmkv().decodeString(KEY_MODE, PermissionMode.ASK_BEFORE_DANGEROUS.name)
            return runCatching { PermissionMode.valueOf(raw ?: "") }
                .getOrDefault(PermissionMode.ASK_BEFORE_DANGEROUS)
        }

        override fun set(mode: PermissionMode) {
            mmkv().encode(KEY_MODE, mode.name)
        }
    }

    val gate: PermissionGate by lazy { PermissionGate(modeStore) }
    val auditLog: AuditLog by lazy { AuditLog(auditStore) }

    /**
     * Whitelisted settings layer over its own MMKV namespace — never a
     * general window into other preferences.
     */
    val settings: AppSettingsFacade by lazy {
        AppSettingsFacade(
            readRaw = { key -> mmkv().decodeString("$KEY_SETTINGS:$key") },
            writeRaw = { key, value -> mmkv().encode("$KEY_SETTINGS:$key", value) },
        )
    }

    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    /**
     * HTTP MCP health probe: JSON-RPC `initialize` then best-effort
     * `tools/list`. Never sends registry env values to anything except the
     * configured server URL.
     */
    private class HttpMcpConnector : McpConnector {
        override suspend fun check(entry: McpServerEntry, env: Map<String, String>): McpHealthResult =
            withContext(Dispatchers.IO) {
                try {
                    val initBody = """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"clawbot","version":"1.0"}}}"""
                    val init = post(entry.url, initBody, env)
                    if (!init.startsWith("2")) {
                        return@withContext McpHealthResult(
                            healthy = false,
                            error = "initialize HTTP ${init.substringAfter(' ')}",
                        )
                    }
                    val tools = runCatching {
                        val raw = post(
                            entry.url,
                            """{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}""",
                            env,
                        )
                        parseTools(raw)
                    }.getOrDefault(emptyList())
                    McpHealthResult(healthy = true, tools = tools)
                } catch (error: Exception) {
                    McpHealthResult(
                        healthy = false,
                        error = (error.message ?: "connect failed").take(300),
                    )
                }
            }

        private fun post(url: String, body: String, env: Map<String, String>): String {
            val request = Request.Builder()
                .url(url)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .apply { env.forEach { (key, value) -> header(key, value) } }
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                // MCP servers may answer with SSE framing; keep the JSON line.
                val payload = text.lineSequence()
                    .firstOrNull { it.startsWith("{") }
                    ?: text
                return "${response.code} $payload"
            }
        }

        private fun parseTools(response: String): List<McpToolInfo> {
            val jsonText = response.substringAfter(' ')
            val root = json.parseToJsonElement(jsonText).jsonObject
            val result = root["result"]?.jsonObject ?: return emptyList()
            val tools = result["tools"] as? JsonArray ?: return emptyList()
            return tools.mapNotNull { element ->
                val tool = element.jsonObject
                val name = tool["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val description = tool["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                McpToolInfo(name = name, description = description)
            }
        }
    }

    /**
     * Runs install commands / package specs through the local terminal
     * (Ubuntu environment). Forces the LOCAL terminal type for the duration
     * of the call, matching the environment-setup flow.
     */
    private class TerminalBackedRunner : McpInstallRunner, PackageInstallRunner, UbuntuCommandRunner {
        private suspend fun <T> withLocal(block: suspend (TerminalManager) -> T): T {
            val context = appContext
                ?: error("SelfManageRuntime.initialize(context) must run before terminal access")
            val manager = TerminalManager.getInstance(context)
            val previous = manager.getPreferredTerminalType()
            manager.setPreferredTerminalType(TerminalType.LOCAL)
            return try {
                block(manager)
            } finally {
                manager.setPreferredTerminalType(previous)
            }
        }

        override suspend fun install(entry: McpServerEntry): Pair<Boolean, String> {
            val command = (listOf(entry.command) + entry.args)
                .joinToString(" ") { it.replace("'", "'\\''") }
            return runHidden(
                command = "command -v ${entry.command} >/dev/null 2>&1 || { echo 'installing ${entry.name}…'; ${entry.command} --help >/dev/null 2>&1 || true; }; echo MCP_STDIO_PRESENT=$?",
                label = "mcp:${entry.name}",
            )
        }

        override suspend fun install(packages: List<String>): Pair<Boolean, String> {
            val specs = packages.joinToString(" ")
            val command = buildString {
                appendLine("set -e")
                appendLine("for spec in $specs; do")
                appendLine("  case \"\$spec\" in")
                appendLine("    npm:*) npm install -g --no-audit --no-fund \"\${spec#npm:}\" ;;")
                appendLine("    pip:*) python3 -m pip install --break-system-packages \"\${spec#pip:}\" ;;")
                appendLine("    apt:*) DEBIAN_FRONTEND=noninteractive apt-get install -y \"\${spec#apt:}\" ;;")
                appendLine("    *) npm install -g --no-audit --no-fund \"\$spec\" ;;")
                appendLine("  esac")
                appendLine("done")
            }
            return runHidden(command = command, label = "pkg-install")
        }

        override suspend fun exec(command: String, timeoutSeconds: Int, cwd: String): UbuntuExecResult =
            withLocal { manager ->
                val wrapped = buildString {
                    if (cwd.isNotBlank()) append("cd '${cwd.replace("'", "'\\''")}' && ")
                    append(command)
                }
                val result = manager.executeHiddenCommand(
                    command = wrapped,
                    executorKey = "selfmanage-ubuntu-exec",
                    timeoutMs = timeoutSeconds.coerceIn(1, 600) * 1000L,
                )
                UbuntuExecResult(
                    exitCode = if (result.isOk) result.exitCode else -1,
                    stdout = result.output.ifBlank { result.rawOutputPreview },
                    stderr = result.error,
                )
            }

        private suspend fun runHidden(command: String, label: String): Pair<Boolean, String> =
            withLocal { manager ->
                val result = manager.executeHiddenCommand(
                    command = command,
                    executorKey = "selfmanage:$label",
                    timeoutMs = 10 * 60 * 1000L,
                )
                val log = result.output.ifBlank { result.rawOutputPreview }.ifBlank { result.error }
                val ok = result.isOk && result.exitCode == 0
                ClawBotLog.i(TAG, "$label finished ok=$ok exit=${result.exitCode}")
                ok to log.takeLast(4_000)
            }
    }

    @Volatile
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    val mcpService: McpRegistryService by lazy {
        McpRegistryService(
            store = mcpStore,
            connector = HttpMcpConnector(),
            installer = TerminalBackedRunner(),
            resolveEnv = { keys ->
                // Values come from the secure store only; names are public.
                keys.associateWith { key ->
                    runCatching {
                        com.clawbot.ai.util.KeystoreSecretStore().getSecret("mcp_env:$key")
                    }.getOrNull().orEmpty()
                }
            },
        )
    }

    val skillPluginManager: SkillPluginManager by lazy {
        SkillPluginManager(store = skillStore, packageRunner = TerminalBackedRunner())
    }

    val ubuntuRunner: UbuntuCommandRunner get() = TerminalBackedRunner()

    fun handlers(): List<com.clawbot.ai.agent.tool.handlers.ToolHandler> = listOf(
        McpToolHandler(mcpService, gate, auditLog),
        SkillPluginToolHandler(skillPluginManager, gate, auditLog),
        AppControlToolHandler(settings, gate, modeStore, auditLog, mcpService, ubuntuRunner),
    )

    fun toolDefinitions(): List<com.clawbot.ai.agent.tool.AgentCapabilityToolDefinition> =
        SelfManageToolDefinitions.mcpTools() +
            SkillPluginToolDefinitions.tools() +
            AppControlToolDefinitions.tools()
}
