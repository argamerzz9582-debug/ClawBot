package com.clawbot.ai.agent.runtime

import com.clawbot.ai.baselib.account.AccountApiException
import com.clawbot.ai.baselib.account.AccountRepository
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.security.MessageDigest
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/** Immutable connection attribution for one host operation/prompt. Account
 * refresh never changes its owner, and cannot reroute an old task after login. */
internal class NaCloudConnection(
    val baseUrl: String,
    val account: AccountRepository? = null,
    val userId: String? = null,
    val generation: Long = 0,
    private val developmentToken: String = "",
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<NaCloudConnection> {
        fun officialBaseUrl(raw: String, debug: Boolean): String {
            val url = raw.trim().trimEnd('/').toHttpUrl()
            require(url.username.isEmpty() && url.password.isEmpty() && url.query == null && url.fragment == null && url.encodedPath == "/") {
                "The Cloud address must be a service portal without a path or credential."
            }
            require(url.scheme == "https" || (debug && url.scheme == "http" && url.host in setOf("127.0.0.1", "::1"))) {
                "Cloud connections must use HTTPS."
            }
            return url.toString().trimEnd('/')
        }

        suspend fun managed(raw: String, debug: Boolean, account: AccountRepository): NaCloudConnection {
            val base = officialBaseUrl(raw, debug)
            val generation = account.sessionGeneration.value
            val userId = account.withCloudAccessToken(expectedGeneration = generation) { user, _ -> user.id }
            return NaCloudConnection(base, account, userId, generation)
        }
    }

    val managed get() = account != null
    val apiBaseUrl get() = baseUrl + if (managed) "/v1/cloud/na" else ""
    val prefix = "na:" + MessageDigest.getInstance("SHA-256")
        .digest((baseUrl + (userId?.let { "\n$it" } ?: "")).toByteArray())
        .take(8).joinToString("") { "%02x".format(it) } + ":"

    suspend fun <T> execute(client: OkHttpClient, request: Request, retryReads: Boolean = true, consume: (Response) -> T): T {
        // Reject redirects at the client, and credentials to any unrelated URL.
        val target = request.url
        val expected = baseUrl.toHttpUrl()
        require(target.scheme == expected.scheme && target.host == expected.host && target.port == expected.port)
        if (managed) require(target.encodedPath.startsWith("/v1/cloud/"))
        suspend fun send(token: String): T {
            currentCoroutineContext().ensureActive()
            val authenticated = request.newBuilder().apply {
                if (token.isNotBlank()) header("Authorization", "Bearer $token")
            }.tag(NaHttpRequestGuard::class.java, NaHttpRequestGuard {
                account?.requireSessionGeneration(generation)
                request.tag(NaHttpRequestGuard::class.java)?.check?.invoke()
            }).build()
            return naHttpResponse(client, authenticated, retryReads) { response ->
                if (managed && response.code == 401) {
                    throw AccountApiException(401, "authentication_required", "Login is disabled, please reconnect.")
                }
                consume(response)
            }.also { currentCoroutineContext().ensureActive() }
        }
        return if (account == null) send(developmentToken) else account.withCloudAccessToken(
            expectedGeneration = generation, expectedUserId = userId,
            retryUnauthorized = request.method == "GET",
        ) { _, token -> send(token) }
    }

    suspend fun prepareWorkspace(client: OkHttpClient, allowClaim: Boolean = true) {
        if (!managed) return
        suspend fun workspace(method: String): Map<String, Any?> {
            val path = "/v1/cloud/workspace" + if (method == "POST") "/claim" else ""
            val request = Request.Builder().url(baseUrl + path).apply {
                if (method == "POST") post("{}".toRequestBody("application/json".toMediaType()))
            }.build()
            return execute(client, request) { response ->
                val body = response.body.string()
                val value = runCatching { Gson().fromJson<Map<String, Any?>>(body, object : TypeToken<Map<String, Any?>>() {}.type) }.getOrNull() ?: emptyMap()
                check(response.isSuccessful) { naCloudPublicError(response.code, value["error"]) }
                value
            }
        }
        var state = workspace("GET")
        if (state["workspace"] == null && allowClaim) state = workspace("POST")
        check(state["executionAvailable"] == true) { "The cloud space is not ready, please try again later." }
    }
}

internal fun naCloudPublicError(status: Int, raw: Any?): String {
    val code = (raw as? Map<*, *>)?.get("code")?.toString()
    return when (code) {
        "cloud_entitlement_required" -> "The current account does not yet have access to the Na Cloud."
        "cloud_entitlement_expired" -> "The Na cloud usage permissions for the current account have expired."
        "cloud_capacity_exhausted" -> "Na Cloud is full, please contact the administrator."
        "cloud_runtime_unavailable", "cloud_workspace_required" -> "The cloud space is not ready, please try again later."
        "account_authorization_unavailable" -> "The account service is temporarily unavailable, please try again later."
        else -> if (status == 401) "Login is disabled, please log in again." else "Na Cloud request failure (HTTP $status)."
    }
}
