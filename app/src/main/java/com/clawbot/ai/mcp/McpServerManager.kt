package com.clawbot.ai.mcp

import android.content.Context
import android.content.pm.PackageManager
import com.clawbot.ai.baselib.permission.LocalNetworkPermission
import android.util.Base64
import com.clawbot.ai.baselib.util.ClawBotLog
import com.clawbot.ai.mcp.WebChatRoutes.receiveJson
import com.clawbot.ai.mcp.WebChatRoutes.respondJson
import com.clawbot.ai.webchat.AgentRunService
import com.clawbot.ai.webchat.BrowserMirrorService
import com.clawbot.ai.webchat.ConversationDomainService
import com.clawbot.ai.webchat.WebChatAvatarService
import com.clawbot.ai.webchat.WorkspaceFileService
import com.google.gson.Gson
import io.ktor.http.ContentDisposition
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Cookie
import io.ktor.serialization.gson.gson
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.UserIdPrincipal
import io.ktor.server.auth.bearer
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.modelcontextprotocol.kotlin.sdk.server.mcpStreamableHttp
import io.modelcontextprotocol.kotlin.sdk.types.McpJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.net.BindException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * MCP Service Manager — Responsible for lifecycle management, authentication, and state queries.
 *
 * The routing logic has been split to:
 * - [McpRoutes] — MCP endpoint (JSON-RPC, tool discovery/call)
 * - [WebChatRoutes] — WebChat API(Dialogue, event stream, workspace, browser)
 * - [WebChatStaticHandler] — React WebChat Static file hosting
 */
object McpServerManager {
    private const val TAG = "[McpServerManager]"
    private const val PREF_ENABLE = "mcp_server_enabled"
    private const val PREF_HOST = "mcp_server_host"
    private const val PREF_TOKEN_VAULT = "mcp_server_token_v2" // Legacy vault (migration source)
    private const val SECRET_MCP_ADMIN_TOKEN = "mcp_admin_token"
    private const val LEGACY_PLAIN_TOKEN_KEY = "mcp_server_token"
    private const val PREF_PORT = "mcp_server_port"
    private const val DEFAULT_PORT = 8899
    private const val LOOPBACK_HOST = "127.0.0.1"
    private const val PORT_SEARCH_ATTEMPTS = 100
    private const val WEBCHAT_SESSION_COOKIE = "clawbot_webchat_session"
    private const val WEBCHAT_SESSION_TTL_MS = 7L * 24L * 60L * 60L * 1000L

    internal val gson by lazy { Gson() }
    internal val serverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val mmkv by lazy { com.tencent.mmkv.MMKV.defaultMMKV() }
    private val appSecretStore by lazy { com.clawbot.ai.util.KeystoreSecretStore() }
    private val serverLock = Any()
    private val webChatSessionLock = Any()
    private val webChatSessions: MutableMap<String, Long> = mutableMapOf()

    @Volatile
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    @Volatile
    private var isRunning: Boolean = false

    @Volatile
    private var activeHost: String? = null

    /** plaintext tokens in memory to avoid frequent decryption */
    @Volatile
    private var cachedToken: String? = null

    // ==================== Public API ====================

    fun restoreIfEnabled(context: Context) {
        if (!mmkv.decodeBool(PREF_ENABLE, false)) return
        val port = mmkv.decodeInt(PREF_PORT, DEFAULT_PORT).takeIf { it > 0 } ?: DEFAULT_PORT
        serverScope.launch {
            runCatching { startServer(context, port) }
                .onFailure { ClawBotLog.e(TAG, "restoreIfEnabled failed: ${it.message}") }
        }
    }

    fun setEnabled(context: Context, enable: Boolean, port: Int? = null): McpServerState {
        if (enable) {
            val targetPort = port ?: mmkv.decodeInt(PREF_PORT, DEFAULT_PORT).takeIf { it > 0 } ?: DEFAULT_PORT
            return startServer(context, targetPort)
        } else {
            stopServer()
            mmkv.encode(PREF_ENABLE, false)
        }
        return currentState()
    }

    /**
     * Makes the authenticated MCP endpoint available to an in-app Agent.
     * Reuses the existing server and persisted port instead of creating a
     * second private protocol or a second server lifecycle.
     */
    fun ensureRunning(context: Context): McpServerState {
        val currentHost = permittedAdvertisedHost(context)
        if (isRunning && activeHost == currentHost) return currentState()
        val port = mmkv.decodeInt(PREF_PORT, DEFAULT_PORT).takeIf { it > 0 } ?: DEFAULT_PORT
        return startServer(context, port)
    }

    fun refreshToken(context: Context): McpServerState {
        val newToken = generateToken()
        // Fail closed: a Keystore failure aborts the rotation instead of
        // writing the new token anywhere weaker.
        appSecretStore.putSecret(SECRET_MCP_ADMIN_TOKEN, newToken)
        mmkv.remove(PREF_TOKEN_VAULT)
        mmkv.remove(LEGACY_PLAIN_TOKEN_KEY)
        cachedToken = newToken
        if (isRunning || mmkv.decodeBool(PREF_ENABLE, false)) {
            return restart(context)
        }
        return currentState()
    }

    fun currentState(): McpServerState {
        val resolvedHost = resolveAdvertisedHost()
        return McpServerState(
            enabled = mmkv.decodeBool(PREF_ENABLE, false) && isRunning,
            running = isRunning,
            host = resolvedHost,
            port = mmkv.decodeInt(PREF_PORT, DEFAULT_PORT).takeIf { it > 0 } ?: DEFAULT_PORT,
            token = ensureToken(),
        )
    }

    /**
     * Returns whether the user has enabled the persisted local MCP service.
     * This is deliberately separate from [McpServerState.running]: after a
     * process restart the preference can be true before the socket is restored.
     */
    internal fun isPersistedEnabled(): Boolean = mmkv.decodeBool(PREF_ENABLE, false)

    fun stopServer() {
        synchronized(serverLock) {
            stopServerLocked()
        }
    }

    // ==================== Internal method for routing file call ====================

    /**
     * WebChat authentication for WebChatRoutes/McpRoutes calls.
     * Returns true to pass, false means that the automatic response is 401/403.
     */
    suspend fun requireWebChatAuth(
        call: io.ktor.server.application.ApplicationCall
    ): Boolean {
        if (!isLanRequest(call)) {
            denyNonLocalPeer(call, endpoint = "webchat-auth")
            return false
        }
        val bearerToken = call.request.headers["Authorization"]
            ?.removePrefix("Bearer ")
            ?.trim()
        if (!bearerToken.isNullOrBlank() && timingSafeEquals(bearerToken, ensureToken())) {
            return true
        }
        pruneExpiredWebChatSessions()
        val sessionId = call.request.cookies[WEBCHAT_SESSION_COOKIE]
        val valid = synchronized(webChatSessionLock) {
            val expiresAt = sessionId?.let { webChatSessions[it] }
            expiresAt != null && expiresAt > System.currentTimeMillis()
        }
        if (valid) {
            return true
        }
        ClawBotLog.w(
            TAG,
            "Local server auth rejected: no valid bearer token or session cookie on webchat-auth",
        )
        call.respond(
            HttpStatusCode.Unauthorized,
            mapOf("error" to "Authentication required", "reason" to "missing_or_invalid_credentials"),
        )
        return false
    }

    /**
     * WebChat Session Creates endpoint processing.
     */
    suspend fun handleWebChatSessionBootstrap(
        call: io.ktor.server.application.ApplicationCall
    ) {
        if (!isLanRequest(call)) {
            denyNonLocalPeer(call, endpoint = "session-bootstrap")
            return
        }
        val body = runCatching { call.receiveJson() }.getOrDefault(emptyMap())
        val token = body["token"]?.toString()
            ?: call.request.headers["Authorization"]?.removePrefix("Bearer ")?.trim()
        if (token.isNullOrBlank() || !timingSafeEquals(token, ensureToken())) {
            ClawBotLog.w(
                TAG,
                "Local server auth rejected: token mismatch on session bootstrap " +
                    "(present=${!token.isNullOrBlank()})",
            )
            call.respond(
                HttpStatusCode.Forbidden,
                mapOf("error" to "Authentication failed", "reason" to "token_mismatch"),
            )
            return
        }
        pruneExpiredWebChatSessions()
        val sessionId = UUID.randomUUID().toString()
        synchronized(webChatSessionLock) {
            webChatSessions[sessionId] = System.currentTimeMillis() + WEBCHAT_SESSION_TTL_MS
        }
        call.response.cookies.append(
            Cookie(
                name = WEBCHAT_SESSION_COOKIE,
                value = sessionId,
                httpOnly = true,
                path = "/",
                maxAge = (WEBCHAT_SESSION_TTL_MS / 1000L).toInt()
            )
        )
        call.respondJson(
            mapOf(
                "success" to true,
                "server" to currentState().toMap()
            )
        )
    }

    /**
     * File download endpoint processing (supports file tokens and Bearer tokens).
     */
    suspend fun handleFileDownload(call: io.ktor.server.application.ApplicationCall) {
        val fileId = call.parameters["fileId"]
        if (fileId.isNullOrBlank()) {
            call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Invalid request"))
            return
        }

        val record = McpFileInbox.getFile(fileId)
        if (record == null) {
            call.respond(HttpStatusCode.NotFound, mapOf("error" to "Resource not found"))
            return
        }

        val token = call.request.queryParameters["token"]
        val authHeader = call.request.headers["Authorization"]
        val bearerToken = authHeader?.removePrefix("Bearer ")?.trim()
        val bearerOk = !bearerToken.isNullOrBlank() && timingSafeEquals(bearerToken, ensureToken())
        val tokenOk = McpFileInbox.isTokenValid(record, token)

        if (!tokenOk && !bearerOk) {
            ClawBotLog.w(TAG, "File download rejected: neither file token nor bearer token is valid")
            call.respond(
                HttpStatusCode.Forbidden,
                mapOf("error" to "Access denied", "reason" to "invalid_file_token"),
            )
            return
        }

        val file = File(record.path)
        if (!file.exists()) {
            McpFileInbox.removeFile(fileId)
            call.respond(HttpStatusCode.Gone, mapOf("error" to "Resource no longer available"))
            return
        }

        call.response.header(
            HttpHeaders.ContentDisposition,
            ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, record.fileName).toString()
        )
        call.response.header(HttpHeaders.CacheControl, "no-store")
        call.respondFile(file)
    }

    // ==================== private method ====================

    private fun restart(context: Context): McpServerState {
        val port = mmkv.decodeInt(PREF_PORT, DEFAULT_PORT).takeIf { it > 0 } ?: DEFAULT_PORT
        synchronized(serverLock) {
            stopServerLocked()
        }
        return startServer(context, port)
    }

    private fun startServer(context: Context, port: Int): McpServerState {
        synchronized(serverLock) {
            // Local ACP/DSH agents use loopback and must remain available even
            // when Wi-Fi is absent. WebChat still advertises the LAN address
            // whenever one exists.
            val lanIp = permittedAdvertisedHost(context)
            if (isRunning) {
                val currentPort = mmkv.decodeInt(PREF_PORT, DEFAULT_PORT).takeIf { it > 0 } ?: DEFAULT_PORT
                if (currentPort == port && activeHost == lanIp) {
                    return currentState()
                }
                stopServerLocked()
            }

            var preferredPort = port
            repeat(PORT_SEARCH_ATTEMPTS) {
                // Some Android builds report every fixed-port probe as
                // unavailable even though an ephemeral loopback port can be
                // bound. Keep the preferred-port scan, but never make ACP
                // unusable just because that probe is overly conservative.
                val resolvedPort = runCatching { resolveAvailablePort(preferredPort, 1) }
                    .getOrElse {
                        runCatching { reserveEphemeralPort() }
                            .onFailure { error ->
                                ClawBotLog.w(
                                    TAG,
                                    "MCP fixed-port probe failed and ephemeral fallback failed: " +
                                        (error.message ?: error.javaClass.simpleName),
                                )
                            }
                            .getOrNull()
                    }
                    ?: return@repeat
                val engine = buildServer(context, resolvedPort, lanIp)
                try {
                    engine.start(wait = false)
                    server = engine
                    isRunning = true
                    activeHost = lanIp
                    mmkv.encode(PREF_ENABLE, true)
                    mmkv.encode(PREF_PORT, resolvedPort)
                    mmkv.encode(PREF_HOST, lanIp)
                    if (resolvedPort != port) {
                        ClawBotLog.w(TAG, "MCP port $port occupied; switched to $resolvedPort")
                    }
                    ClawBotLog.i(TAG, "MCP server started at http://$lanIp:$resolvedPort")
                    return currentState()
                } catch (error: Exception) {
                    runCatching { engine.stop(500, 1_500) }
                    if (!hasAddressAlreadyInUse(error)) {
                        ClawBotLog.e(TAG, "startServer failed: ${error.message}")
                        return currentState()
                    }
                    ClawBotLog.w(TAG, "MCP port $resolvedPort became occupied; retrying")
                    preferredPort = resolvedPort + 1
                }
            }

            server = null
            isRunning = false
            activeHost = null
            mmkv.encode(PREF_ENABLE, false)
            ClawBotLog.e(TAG, "startServer failed: no available MCP port")
            return currentState()
        }
    }

    internal fun hasAddressAlreadyInUse(error: Throwable): Boolean {
        val seen = mutableSetOf<Throwable>()
        var current: Throwable? = error
        while (current != null && seen.add(current)) {
            if (current is BindException ||
                current.message?.contains("Address already in use", ignoreCase = true) == true
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    internal fun isTcpPortAvailable(port: Int): Boolean {
        if (port !in 1..65535) return false
        return runCatching {
            ServerSocket().use { socket ->
                socket.reuseAddress = false
                socket.bind(InetSocketAddress("0.0.0.0", port))
            }
        }.isSuccess
    }

    internal fun reserveEphemeralPort(): Int = ServerSocket(0).use { socket ->
        socket.localPort
    }

    internal fun resolveAvailablePort(
        preferredPort: Int,
        maxAttempts: Int = PORT_SEARCH_ATTEMPTS,
        isAvailable: (Int) -> Boolean = ::isTcpPortAvailable,
    ): Int {
        require(preferredPort in 1..65535) { "Invalid MCP port: $preferredPort" }
        require(maxAttempts > 0) { "MCP The number of port searches must be greater than 0" }
        val lastPort = (preferredPort.toLong() + maxAttempts - 1L).coerceAtMost(65535L).toInt()
        return (preferredPort..lastPort).firstOrNull(isAvailable)
            ?: error("The MCP port $preferredPort.$lastPort is occupied")
    }

    private fun buildServer(
        context: Context,
        port: Int,
        lanHost: String,
    ): EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration> {
        val token = ensureToken()
        val appContext = context.applicationContext
        val conversationService = ConversationDomainService(appContext)
        val workspaceFileService = WorkspaceFileService(appContext)
        val browserMirrorService = BrowserMirrorService(appContext)
        val agentRunService = AgentRunService(appContext)
        val webChatAvatarService = WebChatAvatarService(appContext)
        val allowedMcpHosts = listOf(
            lanHost,
            LOOPBACK_HOST,
            "localhost",
            "[::1]",
        ).distinct()
        // The SDK parses allowedOrigins as URLs before comparing only their
        // host component. Supplying bare hostnames would make server startup
        // fail even though allowedHosts intentionally uses bare host values.
        val allowedMcpOrigins = allowedMcpHosts.map { host -> "http://$host" }

        return embeddedServer(CIO, host = "0.0.0.0", port = port) {
            install(CallLogging)
            install(ContentNegotiation) {
                json(McpJson)
                gson()
            }
            install(Authentication) {
                bearer("bearer-auth") {
                    authenticate { credential ->
                        if (timingSafeEquals(credential.token, token)) {
                            UserIdPrincipal("mcp-client")
                        } else null
                    }
                }
            }
            intercept(ApplicationCallPipeline.Plugins) {
                if (call.request.path() == "/mcp") {
                    if (!isAllowedMcpRequestAuthority(
                            host = call.request.headers[HttpHeaders.Host].orEmpty(),
                            origin = call.request.headers[HttpHeaders.Origin],
                            allowedHosts = allowedMcpHosts,
                        )
                    ) {
                        call.respond(HttpStatusCode.Forbidden, mapOf("error" to "Invalid MCP origin"))
                        finish()
                        return@intercept
                    }
                    val bearerToken = call.request.headers[HttpHeaders.Authorization]
                        ?.removePrefix("Bearer ")
                        ?.trim()
                    if (bearerToken.isNullOrBlank() || !timingSafeEquals(bearerToken, token)) {
                        call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "Authentication required"))
                        finish()
                        return@intercept
                    }
                    if (ModernMcpProtocol.isModernRequest(call)) {
                        ModernMcpProtocol.handle(
                            call = call,
                            context = appContext,
                            scope = serverScope,
                        )
                        finish()
                    }
                }
            }
            mcpStreamableHttp(
                path = "/mcp",
                enableDnsRebindingProtection = true,
                allowedHosts = allowedMcpHosts,
                allowedOrigins = allowedMcpOrigins,
            ) {
                // This endpoint is the narrow ACP bridge: it intentionally
                // publishes only AndroidDeviceMcpServer tools.  ClawBot's
                // general Agent catalog remains internal to the app, while a
                // Harness discovers its own built-in tools from its protocol.
                AndroidDeviceMcpServer.create(appContext, serverScope)
            }
            routing {
                get("/") {
                    call.respondRedirect("/webchat/")
                }

                post("/webchat/api/session/bootstrap") {
                    handleWebChatSessionBootstrap(call)
                }

                // MCP Endpoint routing
                with(McpRoutes) {
                    registerMcpRoutes(context)
                }

                // WebChat API Route
                with(WebChatRoutes) {
                    registerWebChatRoutes(
                        conversationService,
                        workspaceFileService,
                        browserMirrorService,
                        agentRunService,
                        webChatAvatarService
                    )
                }

                // WebChat Static file
                with(WebChatStaticHandler) {
                    registerWebChatStaticRoutes(appContext)
                }
            }
        }
    }

    internal fun isAllowedMcpRequestAuthority(
        host: String,
        origin: String?,
        allowedHosts: List<String>,
    ): Boolean {
        val allowed = allowedHosts.mapNotNull(::extractMcpHost).toSet()
        if (extractMcpHost(host) !in allowed) return false
        if (origin.isNullOrBlank()) return true
        if (origin.equals("null", ignoreCase = true)) return false
        val originHost = runCatching { URI(origin).host }
            .getOrNull()
            ?.let(::extractMcpHost)
            ?: return false
        return originHost in allowed
    }

    private fun extractMcpHost(value: String): String? {
        val raw = value.trim()
        if (raw.isEmpty() || raw.any { it.isWhitespace() || it in "/@?#" }) return null
        val host = if (raw.startsWith("[")) {
            val closingBracket = raw.indexOf(']')
            if (closingBracket <= 1) return null
            val suffix = raw.substring(closingBracket + 1)
            if (suffix.isNotEmpty() &&
                (!suffix.startsWith(":") || suffix.drop(1).any { !it.isDigit() })
            ) {
                return null
            }
            raw.substring(1, closingBracket)
        } else {
            val colon = raw.indexOf(':')
            if (colon < 0) {
                raw
            } else {
                if (colon == 0 || raw.indexOf(':', colon + 1) >= 0) return null
                val port = raw.substring(colon + 1)
                if (port.any { !it.isDigit() }) return null
                raw.substring(0, colon)
            }
        }
        return host.lowercase().takeIf(String::isNotBlank)
    }

    private fun stopServerLocked() {
        runCatching {
            server?.stop(500, 1_500)
        }.onFailure {
            ClawBotLog.e(TAG, "stopServer error: ${it.message}")
        }
        server = null
        isRunning = false
        activeHost = null
        synchronized(webChatSessionLock) {
            webChatSessions.clear()
        }
    }

    private fun resolveLanIp(): String? {
        return runCatching { McpNetworkUtils.currentLanIp() }
            .onFailure { ClawBotLog.e(TAG, "resolveLanIp failed: ${it.message}") }
            .getOrNull()
    }

    private fun permittedAdvertisedHost(context: Context): String =
        if (LocalNetworkPermission.isGranted(context)) resolveLanIp() ?: LOOPBACK_HOST
        else LOOPBACK_HOST

    private fun resolveAdvertisedHost(): String? {
        val currentHost = resolveLanIp()
        return if (isRunning) {
            activeHost ?: mmkv.decodeString(PREF_HOST)
        } else {
            currentHost
        }
    }

    private fun pruneExpiredWebChatSessions() {
        val now = System.currentTimeMillis()
        synchronized(webChatSessionLock) {
            webChatSessions.entries.removeIf { (_, expiresAt) -> expiresAt <= now }
        }
    }

    private fun isLanRequest(call: io.ktor.server.application.ApplicationCall): Boolean {
        // Socket peer address only. X-Forwarded-For / X-Real-IP / Host are
        // client-controlled, and this embedded server has no trusted-proxy
        // configuration, so forwarded headers must never decide LAN status.
        val peerHost = call.request.origin.remoteHost
        return McpNetworkUtils.isLanAddress(peerHost)
    }

    /**
     * Rejects a request whose socket peer is not classified as local. The
     * client receives a machine-readable reason (never any secret), and the
     * peer string itself is logged so a misclassified address shows up in
     * logcat instead of a bare "Access denied".
     */
    private suspend fun denyNonLocalPeer(
        call: io.ktor.server.application.ApplicationCall,
        endpoint: String,
    ) {
        val peer = runCatching { call.request.origin.remoteHost }.getOrDefault("unknown")
        ClawBotLog.w(TAG, "Local server auth rejected: non-local peer '$peer' on $endpoint")
        call.respond(
            HttpStatusCode.Forbidden,
            mapOf("error" to "Access denied", "reason" to "origin_not_local"),
        )
    }

    // ==================== Token management ====================

    /**
     * Make sure that there is a valid token, take it first from memory cache, or decrypt it from an encrypted storage.
     * The first run is automatically generated and stored in MMKV with [TokenVault] encryption.
     */
    private fun ensureToken(): String {
        cachedToken?.let { return it }
        val token = McpAdminTokenMigration.resolve(
            cached = null,
            vaultSecret = runCatching {
                appSecretStore.getSecret(SECRET_MCP_ADMIN_TOKEN)
            }.getOrNull(),
            // Legacy reads may surface values the old weakly-keyed vault stored
            // (including its historical plaintext downgrade); they are sealed
            // into AppSecretStore immediately and the legacy keys are dropped.
            legacyVault = TokenVault.decryptFrom(mmkv, PREF_TOKEN_VAULT),
            legacyPlain = mmkv.decodeString(LEGACY_PLAIN_TOKEN_KEY),
            generate = { generateToken() },
            storeSecret = { value -> appSecretStore.putSecret(SECRET_MCP_ADMIN_TOKEN, value) },
            clearLegacy = {
                mmkv.remove(PREF_TOKEN_VAULT)
                mmkv.remove(LEGACY_PLAIN_TOKEN_KEY)
            }
        )
        cachedToken = token
        return token
    }

    private fun generateToken(): String {
        val random = SecureRandom()
        val buffer = ByteArray(32)
        random.nextBytes(buffer)
        return Base64.encodeToString(buffer, Base64.NO_WRAP or Base64.URL_SAFE)
    }

    // ==================== Safety tool method ====================

    /**
     * Time-series security comparisons prevent the inferred token content through a difference in response time.
     * Use [MessageDigest.isEqual] to ensure a constant time comparison.
     */
    private fun timingSafeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) {
            // Complete comparisons at different lengths to maintain a constant time
            MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
            return false
        }
        return MessageDigest.isEqual(a.toByteArray(), b.toByteArray())
    }
}

/**
 * Token Encryption Safe — AES-256-GCM plus decryption, the key is derived from the application signature.
 *
 * Storage format: Base64(IV[12] + ciphertext + GCM tag[16])
 */
private object TokenVault {
    private const val AES_KEY_SIZE = 32
    private const val GCM_IV_SIZE = 12
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private var cachedKey: SecretKeySpec? = null

    /**
     * The SHA-256 summary derived from the application of the signed certificate is derived from the AES key.
     * The same APK signature → the same key; after changing the signature, the old ciphertext cannot be decrypted (to be re-generated to tokens).
     */
    private fun deriveKey(context: Context): SecretKeySpec {
        cachedKey?.let { return it }
        val pm = context.packageManager
        val packageName = context.packageName
        val packageInfo = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val signatures = packageInfo.signingInfo?.apkContentsSigners.orEmpty()
        check(signatures.isNotEmpty()) { "No APK signing certificates found" }
        val digest = MessageDigest.getInstance("SHA-256")
        // Take all signatures as a summary to ensure that the same APK is consistent
        for (sig in signatures) {
            digest.update(sig.toByteArray())
        }
        val keyBytes = digest.digest().copyOf(AES_KEY_SIZE)
        val key = SecretKeySpec(keyBytes, "AES")
        cachedKey = key
        return key
    }

    // NOTE: encryptAndStore was removed: it downgraded to plaintext when
    // encryption failed. New writes go through AppSecretStore (fail closed).


    /**
     * Legacy migration read: decrypt the old vault value, tolerating the
     * historical plaintext downgrade so it can be re-sealed into
     * AppSecretStore. Never used for new writes.
     */
    fun decryptFrom(mmkv: com.tencent.mmkv.MMKV, key: String): String? {
        val stored = mmkv.decodeString(key) ?: return null
        try {
            val context = com.clawbot.ai.App.instance
            val secretKey = deriveKey(context)
            val combined = Base64.decode(stored, Base64.NO_WRAP or Base64.URL_SAFE)
            if (combined.size < GCM_IV_SIZE + 16) return null // The data is too short and illegal.
            val iv = combined.copyOfRange(0, GCM_IV_SIZE)
            val encrypted = combined.copyOfRange(GCM_IV_SIZE, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            val decrypted = cipher.doFinal(encrypted)
            return String(decrypted, Charsets.UTF_8)
        } catch (e: Exception) {
            ClawBotLog.e("TokenVault", "decryptFrom failed: ${e.message}")
            // Downgrade: If stored is plaintext (the first encrypted scenario failed), return directly
            if (stored.length in 32..128 && stored.all { it.isLetterOrDigit() || it in "_-=" }) {
                return stored
            }
            return null
        }
    }
}


/**
 * Resolves the MCP admin token, migrating legacy (weakly-encrypted or
 * plaintext) values into the fail-closed AppSecretStore. Never persists a
 * plaintext fallback: [storeSecret] failures propagate to the caller.
 */
internal object McpAdminTokenMigration {
    fun resolve(
        cached: String?,
        vaultSecret: String?,
        legacyVault: String?,
        legacyPlain: String?,
        generate: () -> String,
        storeSecret: (String) -> Unit,
        clearLegacy: () -> Unit
    ): String {
        cached?.takeIf { it.isNotBlank() }?.let { return it }
        vaultSecret?.takeIf { it.isNotBlank() }?.let { return it }
        val migrated = legacyVault?.takeIf { it.isNotBlank() }
            ?: legacyPlain?.takeIf { it.isNotBlank() }
        if (migrated != null) {
            storeSecret(migrated)
            clearLegacy()
            return migrated
        }
        val fresh = generate()
        storeSecret(fresh)
        return fresh
    }
}
