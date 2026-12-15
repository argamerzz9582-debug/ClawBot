package com.clawbot.ai.agent.runtime

import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

/** Client-owned settings/resources, never another Agent execution lifecycle.
 * Operation names map to fixed service routes; caller input cannot select a URL. */
internal data class NaPersonalRoute(
    val operation: String,
    val method: String,
    val path: String,
    val payload: Map<String, Any?>? = null,
)

/** Fixed read routes with encoded, bounded query fields. Resource controls never
 * accept an arbitrary URL, method, header, credential or provider destination. */
private fun naPersonalQueryRoute(operation: String, id: Any?, payload: Map<String, Any?>): NaPersonalRoute? {
    val base = when (operation) {
        "composio.catalog" -> "/api/integrations/composio/catalog"
        "composio.catalogToolkit" -> "/api/integrations/composio/catalog"
        "composio.authConfigs" -> "/api/integrations/composio/auth-configs"
        "composio.events.catalog" -> "/api/integrations/composio/events/catalog"
        "composio.events.describe" -> "/api/integrations/composio/events/catalog"
        "connectors.resultPage" -> "/api/connectors/results"
        else -> return null
    }
    val allowed = when (operation) {
        "composio.catalog" -> setOf("query", "cursor", "limit", "category")
        "composio.catalogToolkit" -> setOf("toolkit")
        "composio.authConfigs" -> setOf("toolkit", "refresh")
        "composio.events.catalog" -> setOf("toolkit", "cursor", "limit")
        "composio.events.describe" -> setOf("slug")
        else -> setOf("offset", "limit")
    }
    require(payload.keys.all { it in allowed }) { "The Na directory reads fields that are not supported." }
    val url = ("https://na.invalid" + base).toHttpUrl().newBuilder()
    if (operation == "connectors.resultPage") {
        require(id is String && id.matches(Regex("[0-9a-f-]{36}"))) { "Na results are not marked." }
        url.addPathSegment(id)
    } else {
        require(id == null) { "This Na read operation does not accept the resource identifier." }
    }
    for ((key, value) in payload) {
        if (value == null) continue
        if (key == "limit" || key == "offset") {
            val maximum = if (key == "limit") { if (operation == "connectors.resultPage") 8000 else 100 } else Int.MAX_VALUE
            require(value is Number && value.toDouble().isFinite() && value.toDouble() == value.toLong().toDouble() && value.toLong() in (if (key == "offset") 0L else 1L)..maximum.toLong()) { "The Na page range is invalid." }
            url.addQueryParameter(key, value.toLong().toString())
        } else if (key == "refresh") {
            require(value is Boolean) { "Na refresh parameters are invalid." }
            url.addQueryParameter(key, value.toString())
        } else {
            require(value is String && value.length <= (if (key == "cursor") 4096 else 500) && value.none { it == '\u0000' || it == '\r' || it == '\n' }) { "The Na directory query is invalid." }
            if (key == "toolkit") require(value.matches(Regex("[a-z0-9_][a-z0-9_-]{0,63}"))) { "The Na application logo is invalid." }
            if (operation == "composio.catalogToolkit" || operation == "composio.events.describe") {
                require(value.matches(Regex("[A-Za-z0-9_][A-Za-z0-9_-]{0,199}"))) { "The Na directory logo is invalid." }
                url.addPathSegment(value)
            } else url.addQueryParameter(key, value)
        }
    }
    if (operation in setOf("composio.catalogToolkit", "composio.authConfigs")) require(payload["toolkit"] is String) { "Please select a specific application." }
    if (operation == "composio.events.describe") require(payload["slug"] is String) { "Please select specific events." }
    val built = url.build()
    return NaPersonalRoute(operation, "GET", built.encodedPath + (built.encodedQuery?.let { "?$it" } ?: ""))
}

internal fun naPersonalRoute(operation: String, id: Any?, payload: Map<String, Any?>): NaPersonalRoute {
    naPersonalQueryRoute(operation, id, payload)?.let { return it }
    val routes = mapOf(
        "status" to ("GET" to "/api/status"),
        "profile.read" to ("GET" to "/api/profile"),
        "profile.update" to ("PATCH" to "/api/profile"),
        "onboarding.start" to ("POST" to "/api/onboarding/start"),
        "onboarding.complete" to ("POST" to "/api/onboarding/complete"),
        "composio.read" to ("GET" to "/api/integrations/composio"),
        "composio.settings.read" to ("GET" to "/api/integrations/composio/settings"),
        "composio.settings.update" to ("PUT" to "/api/integrations/composio/settings"),
        "composio.authorize" to ("POST" to "/api/integrations/composio/authorize"),
        "composio.disconnect" to ("DELETE" to "/api/integrations/composio"),
        "connectors.read" to ("GET" to "/api/connectors"),
        "connectors.search" to ("POST" to "/api/connectors/search"),
        "connectors.describe" to ("POST" to "/api/connectors/describe"),
        "connectors.execute" to ("POST" to "/api/connectors/execute"),
        "connectors.result" to ("GET" to "/api/connectors/actions/{id}"),
        "connectors.grants.list" to ("GET" to "/api/connectors/grants"),
        "connectors.grants.create" to ("POST" to "/api/connectors/grants"),
        "connectors.grants.revoke" to ("DELETE" to "/api/connectors/grants/{id}"),
        "composio.events.settings.read" to ("GET" to "/api/integrations/composio/events/settings"),
        "composio.events.settings.update" to ("PUT" to "/api/integrations/composio/events/settings"),
        "composio.events.list" to ("GET" to "/api/integrations/composio/events"),
        "composio.events.create" to ("POST" to "/api/integrations/composio/events"),
        "composio.events.update" to ("PATCH" to "/api/integrations/composio/events/instances/{id}"),
        "composio.events.delete" to ("DELETE" to "/api/integrations/composio/events/instances/{id}"),
        "composio.events.webhook" to ("POST" to "/api/integrations/composio/events/webhook"),
        "composio.events.webhookRemove" to ("DELETE" to "/api/integrations/composio/events/webhook"),
        "composio.events.reconcile" to ("POST" to "/api/integrations/composio/events/reconcile"),
        "memories.list" to ("GET" to "/api/memories"),
        "memories.search" to ("POST" to "/api/memories/search"),
        "memories.save" to ("POST" to "/api/memories"),
        "memories.update" to ("PUT" to "/api/memories/{id}"),
        "memories.delete" to ("DELETE" to "/api/memories/{id}"),
        "routines.list" to ("GET" to "/api/routines"),
        "routines.create" to ("POST" to "/api/routines"),
        "routines.update" to ("PATCH" to "/api/routines/{id}"),
        "routines.delete" to ("DELETE" to "/api/routines/{id}"),
        "routines.run" to ("POST" to "/api/routines/{id}/run"),
        "scenarios.list" to ("GET" to "/api/scenarios"),
        "scenarios.activate" to ("POST" to "/api/scenarios/{id}/activate"),
        "notifications.list" to ("GET" to "/api/notifications"),
        "notifications.read" to ("PATCH" to "/api/notifications/{id}"),
        "notifications.readAll" to ("POST" to "/api/notifications/read-all"),
        "actions.list" to ("GET" to "/api/actions"),
        "actions.approve" to ("POST" to "/api/actions/{id}/approve"),
        "actions.reject" to ("POST" to "/api/actions/{id}/reject"),
    )
    val (method, template) = routes[operation] ?: throw IllegalArgumentException("Na does not support this personal assistant operation.")
    val path = if (template.contains("{id}")) {
        require(id is String && id.matches(Regex("[A-Za-z0-9_-]{1,200}"))) { "The Na resource identification is invalid." }
        template.replace("{id}", id)
    } else {
        require(id == null) { "This Na operation does not accept the resource identification." }
        template
    }
    require(method != "GET" || payload.isEmpty()) { "Na reads the operation does not accept the parameter text." }
    if (operation in setOf("actions.approve", "actions.reject", "routines.run", "notifications.readAll", "onboarding.start")) {
        require(payload.isEmpty()) { "This Na operation does not accept additional parameters." }
    }
    return NaPersonalRoute(operation, method, path, if (method == "GET") null else payload)
}

internal fun naPersonalOwner(prefix: String, accountGeneration: Long, configurationRevision: Long): String =
    "na-personal:" + MessageDigest.getInstance("SHA-256")
        .digest("$prefix:$accountGeneration:$configurationRevision".toByteArray())
        .joinToString("") { "%02x".format(it) }

internal fun requireNaPersonalOwner(expected: String, supplied: Any?, initialStatus: Boolean) {
    require((initialStatus && supplied == null) || supplied == expected) {
        "If your Na account or connection has changed, please reopen your personal assistant."
    }
}

/** The captured connection holds credentials, not this response or the Flutter
 * resource model. Only safe GETs use the existing bounded transport retry. */
internal suspend fun naPersonalHttpRequest(
    connection: NaCloudConnection,
    client: OkHttpClient,
    route: NaPersonalRoute,
    assertCurrent: () -> Unit = {},
): Map<String, Any?> = withContext(Dispatchers.IO) {
    val gson = GsonBuilder().serializeNulls().create()
    val builder = Request.Builder().url(connection.apiBaseUrl + route.path).header("Accept", "application/json")
    val encoded = route.payload?.let { gson.toJson(it).toByteArray(Charsets.UTF_8) }
    require(encoded == null || encoded.size <= (if (route.operation == "composio.settings.update") 2 else 1) * 1024 * 1024) { "Na requests the text more than the size allowed." }
    val body = encoded?.let { bytes ->
        val delegate = bytes.toRequestBody("application/json".toMediaType())
        // OkHttp can follow a 503 + Retry-After: 0 despite disabled connection
        // retries. Personal mutations must expose that first response once.
        object : RequestBody() {
            override fun contentType() = delegate.contentType()
            override fun contentLength() = delegate.contentLength()
            override fun isOneShot() = true
            override fun writeTo(sink: BufferedSink) = delegate.writeTo(sink)
        }
    }
    builder.method(route.method, body)
    assertCurrent()
    connection.execute(client, builder.build()) { response ->
        val bytes = ByteArrayOutputStream()
        response.body.byteStream().use { stream ->
            val chunk = ByteArray(8192)
            while (true) {
                val length = stream.read(chunk)
                if (length < 0) break
                check(bytes.size() + length <= 2 * 1024 * 1024) { "Na responds to more than 2 MiB, please try again after reducing the query range." }
                bytes.write(chunk, 0, length)
            }
        }
        assertCurrent()
        val value = runCatching {
            gson.fromJson<Map<String, Any?>>(bytes.toByteArray().toString(Charsets.UTF_8), object : TypeToken<Map<String, Any?>>() {}.type)
        }.getOrNull()
        if (response.code == 401) error("The Na access authorization is disabled, please reconnect.")
        check(response.isSuccessful) {
            val public = naPersonalPublicError(response.code, value?.get("error"), connection.managed)
            route.payload.orEmpty().filterKeys { it in setOf("apiKey", "signingSecret", "secret") }
                .values.filterIsInstance<String>().filter { it.isNotEmpty() }
                .fold(public) { safe, submitted -> safe.replace(submitted, "[REDACTED]") }
        }
        check(value != null) { "Na returned invalid resource data." }
        if (route.operation.endsWith(".authorize") && !(value["noAuth"] == true && value["connected"] == true)) {
            validateNaPersonalAuthorizationUrl(route.operation, value["url"])
        }
        when {
            route.operation.startsWith("composio.settings.") -> naPublicComposioSettings(value)
            route.operation.startsWith("composio.events.settings.") || route.operation in setOf("composio.events.webhook", "composio.events.webhookRemove") -> {
                val settings = value["settings"] as? Map<*, *> ?: error("Na returned an invalid event setting.")
                val fields = setOf("enabled", "revision", "publicUrl", "signingSecretConfigured", "configured", "subscriptionId", "providerRegistered", "deliveryVerifiedAt", "requiresPublicEndpoint")
                mapOf("settings" to settings.entries.filter { it.key in fields }.associate { it.key.toString() to it.value })
            }
            else -> value
        }
    }.also { assertCurrent() }
}

internal fun validateNaPersonalAuthorizationUrl(operation: String, raw: Any?) {
    require(raw is String) { "Na does not return a valid authorization address." }
    val url = raw.toHttpUrl()
    val allowed = when (operation) {
        "composio.authorize" -> setOf("connect.composio.dev", "app.composio.dev")
        else -> emptySet()
    }
    require(url.scheme == "https" && url.host in allowed && url.port == 443 && url.username.isEmpty() && url.password.isEmpty()) {
        "The authorization address returned by Na is not trusted."
    }
    if (operation == "composio.authorize") require(
        url.encodedPath.matches(Regex("/link/[A-Za-z0-9_-]+/?")) && url.query == null && url.fragment == null,
    ) { "The connection authorization address returned by Na is invalid." }
}

/** Standalone Na deliberately returns public validation messages. Keep those
 * actionable without surfacing credential-looking values or access URLs. */
internal fun naPersonalPublicError(status: Int, raw: Any?, managed: Boolean): String {
    if (managed || raw !is String || raw.isBlank()) return naCloudPublicError(status, raw)
    return raw.take(2000)
        .replace(Regex("https?://[^\\s<>]+", RegexOption.IGNORE_CASE), "[URL REDACTED]")
        .replace(Regex("bearer\\s+[^\\s,;]+", RegexOption.IGNORE_CASE), "[REDACTED]")
        .replace(Regex("(?:api[_-]?key|access[_-]?token|refresh[_-]?token|client[_-]?secret|password)\\s*[:=]\\s*[^\\s,;]+", RegexOption.IGNORE_CASE), "[REDACTED]")
        .replace(Regex("\\b(?:sk|ak)[_-][A-Za-z0-9_-]{8,}"), "[REDACTED]")
        .replace(Regex("[\\p{Cntrl}]+"), " ").take(500)
}


/** Write-only project credentials never cross back into Flutter, including if
 * an older/custom service accidentally includes one in its settings payload. */
internal fun naPublicComposioSettings(value: Map<String, Any?>): Map<String, Any?> {
    val raw = value["settings"] as? Map<*, *> ?: error("Na returned an invalid connection service setting.")
    val publicFields = setOf("enabled", "apiKeyConfigured", "configured", "toolkits", "authConfigs", "revision")
    return mapOf("settings" to raw.entries.filter { it.key in publicFields }.associate { it.key.toString() to it.value })
}
