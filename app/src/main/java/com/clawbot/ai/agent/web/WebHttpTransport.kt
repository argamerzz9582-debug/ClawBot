package com.clawbot.ai.agent.web

import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InterruptedIOException
import java.net.InetAddress
import java.net.ProtocolException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal class WebRequestException(
    val code: String,
    message: String,
    val status: Int? = null,
) : IOException(message)

internal data class WebHttpResponse(
    val requestedUrl: String,
    val finalUrl: String,
    val status: Int,
    val contentType: String?,
    val bytes: ByteArray,
    val truncated: Boolean,
)

/**
 * The independent anonymous HTTP client.
 * Do not reuse your browser cookies, caches, or authenticators, and cancel all on-the-way requests for current run ownership when turned off.
 */
internal class WebHttpTransport(
    baseClient: OkHttpClient = defaultPublicClient(),
    private val allowPrivateAddresses: Boolean = false,
) : Closeable {
    private val client = baseClient.newBuilder()
        .cookieJar(CookieJar.NO_COOKIES)
        .cache(null)
        .authenticator(Authenticator.NONE)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .callTimeout(30, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .let { builder ->
            if (allowPrivateAddresses) builder else builder.dns(PublicOnlyDns)
        }
        .build()

    private val closed = AtomicBoolean(false)
    private val activeCalls = ConcurrentHashMap.newKeySet<Call>()

    fun ensureActive() {
        if (closed.get() || Thread.currentThread().isInterrupted) {
            throw WebRequestException("WEB_CANCELLED", "The website request has been cancelled.")
        }
    }

    fun cancelActiveCalls() {
        activeCalls.forEach(Call::cancel)
    }

    fun validateDestination(rawUrl: String): HttpUrl =
        validateUrl(rawUrl, allowPrivateAddresses)

    suspend fun get(
        rawUrl: String,
        headers: Map<String, String> = emptyMap(),
        maxBytes: Int = MAX_RESPONSE_BYTES,
        bindCancel: ((() -> Unit) -> Unit)? = null,
    ): WebHttpResponse = request(
        rawUrl = rawUrl,
        method = "GET",
        headers = headers,
        maxBytes = maxBytes,
        bindCancel = bindCancel,
    )

    suspend fun request(
        rawUrl: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        contentType: String? = null,
        maxBytes: Int = MAX_RESPONSE_BYTES,
        bindCancel: ((() -> Unit) -> Unit)? = null,
    ): WebHttpResponse = withContext(Dispatchers.IO) {
        require(maxBytes in 1..MAX_RESPONSE_BYTES)
        val normalizedMethod = method.trim().uppercase(Locale.ROOT)
        if (normalizedMethod != "GET" && normalizedMethod != "POST") {
            throw WebRequestException("INVALID_ARGUMENT", "Supports only GET or POST requests")
        }
        val initial = validateDestination(rawUrl)
        var url = initial
        var currentMethod = normalizedMethod
        var currentBody = if (normalizedMethod == "POST") (body ?: byteArrayOf()) else null
        val visited = hashSetOf<String>()
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30)
        val parentJob = currentCoroutineContext()[Job]

        repeat(MAX_REDIRECTS + 1) { redirectCount ->
            ensureActive()
            currentCoroutineContext().ensureActive()
            if (!visited.add("$currentMethod:$url")) {
                throw WebRequestException("WEB_REDIRECT_LOOP", "Web redirection forms a loop")
            }
            val remainingNs = deadline - System.nanoTime()
            if (remainingNs <= 0L) {
                throw WebRequestException("WEB_TIMEOUT", "Web request timeout")
            }

            val sameOrigin = url.scheme == initial.scheme &&
                url.host == initial.host &&
                url.port == initial.port
            val requestBuilder = Request.Builder()
                .url(url)
                .header("User-Agent", DEFAULT_USER_AGENT)
                .header("Accept", DEFAULT_ACCEPT)
                .header("Accept-Language", DEFAULT_ACCEPT_LANGUAGE)

            headers.forEach { (rawName, rawValue) ->
                val name = rawName.trim()
                val value = rawValue.trim()
                if (name.isEmpty()) return@forEach
                validateHeader(name, value)
                if (!sameOrigin && isSensitiveHeader(name)) return@forEach
                requestBuilder.header(name, value)
            }

            if (currentMethod == "POST") {
                val mediaType = (contentType ?: "application/json; charset=utf-8").toMediaTypeOrNull()
                requestBuilder.post((currentBody ?: byteArrayOf()).toRequestBody(mediaType))
            } else {
                requestBuilder.get()
            }

            val call = client.newCall(requestBuilder.build())
            call.timeout().timeout(remainingNs, TimeUnit.NANOSECONDS)
            activeCalls += call
            val cancelReg = parentJob?.invokeOnCompletion { call.cancel() }
            bindCancel?.invoke { call.cancel() }
            if (closed.get() || parentJob?.isCancelled == true) call.cancel()

            try {
                call.execute().use { response ->
                    ensureActive()
                    currentCoroutineContext().ensureActive()
                    if (response.code in REDIRECT_STATUS) {
                        if (redirectCount == MAX_REDIRECTS) {
                            throw WebRequestException("WEB_REDIRECT_LIMIT", "The number of page redirects exceeds the limit")
                        }
                        val location = response.header("Location")
                            ?: throw WebRequestException("WEB_REDIRECT_INVALID", "Web redirection lack of destination address")
                        val resolved = url.resolve(location)
                            ?: throw WebRequestException("WEB_REDIRECT_INVALID", "Web redirect addresses are invalid")
                        url = validateUrl(resolved.toString(), allowPrivateAddresses)
                        if (response.code in setOf(301, 302, 303) && currentMethod == "POST") {
                            currentMethod = "GET"
                            currentBody = null
                        }
                    } else {
                        val status = response.code
                        if (!response.isSuccessful) {
                            // Non-2xx does not read the body and avoids backscopy or sensitive information on the wrong page from entering the model context
                            return@withContext WebHttpResponse(
                                requestedUrl = initial.toString(),
                                finalUrl = url.toString(),
                                status = status,
                                contentType = response.header("Content-Type"),
                                bytes = byteArrayOf(),
                                truncated = false,
                            )
                        }
                        val responseBody = response.body
                        val output = ByteArrayOutputStream(minOf(maxBytes, 16_384))
                        var truncated = false
                        responseBody.byteStream().use { input ->
                            val buffer = ByteArray(8_192)
                            while (true) {
                                ensureActive()
                                currentCoroutineContext().ensureActive()
                                val capacity = maxBytes - output.size()
                                val count = input.read(buffer, 0, minOf(buffer.size, capacity + 1))
                                if (count < 0) break
                                if (count > capacity) {
                                    output.write(buffer, 0, capacity)
                                    truncated = true
                                    break
                                }
                                output.write(buffer, 0, count)
                            }
                        }
                        ensureActive()
                        currentCoroutineContext().ensureActive()
                        return@withContext WebHttpResponse(
                            requestedUrl = initial.toString(),
                            finalUrl = url.toString(),
                            status = status,
                            contentType = response.header("Content-Type"),
                            bytes = output.toByteArray(),
                            truncated = truncated,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: WebRequestException) {
                throw failure
            } catch (_: InterruptedIOException) {
                currentCoroutineContext().ensureActive()
                ensureActive()
                throw WebRequestException("WEB_TIMEOUT", "Web page connection or read timeout")
            } catch (_: ProtocolException) {
                currentCoroutineContext().ensureActive()
                ensureActive()
                throw WebRequestException("WEB_PROTOCOL_ERROR", "The server returned an unprocessable HTTP response")
            } catch (_: UnknownHostException) {
                currentCoroutineContext().ensureActive()
                ensureActive()
                throw WebRequestException("WEB_HOST_UNAVAILABLE", "Unable to resolve the destination host or destination address is not allowed to access")
            } catch (_: IOException) {
                currentCoroutineContext().ensureActive()
                ensureActive()
                throw WebRequestException("WEB_NETWORK_ERROR", "If you can't complete a web request, check the network connection or destination address")
            } finally {
                cancelReg?.dispose()
                activeCalls -= call
            }
        }
        throw WebRequestException("WEB_REDIRECT_LIMIT", "The number of page redirects exceeds the limit")
    }

    override fun close() {
        closed.set(true)
        cancelActiveCalls()
    }

    companion object {
        const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024
        private const val MAX_URL_CHARS = 8_192
        private const val MAX_REDIRECTS = 5
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
        private const val DEFAULT_ACCEPT =
            "text/html,application/xhtml+xml,text/plain,text/markdown,application/json;q=0.9,*/*;q=0.1"
        private const val DEFAULT_ACCEPT_LANGUAGE = "en-US,en;q=0.9"
        private val REDIRECT_STATUS = setOf(301, 302, 303, 307, 308)

        private val PublicOnlyDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val addresses = Dns.SYSTEM.lookup(hostname)
                if (addresses.isEmpty() || addresses.any(::isBlockedAddress)) {
                    throw UnknownHostException("Target host must resolve to a public address")
                }
                return addresses
            }
        }

        private fun defaultPublicClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()

        fun validateUrl(raw: String, allowPrivateAddresses: Boolean = false): HttpUrl {
            if (raw.isBlank() || raw.length > MAX_URL_CHARS || raw.any { it.isISOControl() }) {
                throw WebRequestException("INVALID_URL", "The URL is empty, too long, or contains invalid characters.")
            }
            val parsed = raw.trim().toHttpUrlOrNull()
                ?: throw WebRequestException("INVALID_URL", "Supports only the full http:// or https:// URL")
            if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
                throw WebRequestException("URL_CREDENTIALS_UNSUPPORTED", "This tool does not accept URLs that contain user name or password.")
            }
            if (!allowPrivateAddresses) {
                val host = parsed.host.lowercase(Locale.ROOT)
                if (host == "localhost" || host.endsWith(".localhost") || host == "ip6-localhost") {
                    throw WebRequestException("DISALLOWED_HOST", "Do not support access to local or intranet addresses")
                }
            }
            return parsed.newBuilder().fragment(null).build().also { normalized ->
                if (normalized.toString().length > MAX_URL_CHARS) {
                    throw WebRequestException("INVALID_URL", "The encoded URL exceeds the length limit")
                }
            }
        }

        private fun isBlockedAddress(address: InetAddress): Boolean {
            if (address.isAnyLocalAddress ||
                address.isLoopbackAddress ||
                address.isLinkLocalAddress ||
                address.isSiteLocalAddress ||
                address.isMulticastAddress
            ) {
                return true
            }
            val raw = address.address
            // IPv4 carrier-grade NAT (100.64.0.0/10)
            if (raw.size == 4) {
                val first = raw[0].toInt() and 0xff
                val second = raw[1].toInt() and 0xff
                if (first == 100 && second in 64..127) return true
                if (first == 0) return true
            }
            // IPv6 Unique Local Address (fc00::/7)
            if (raw.size == 16 && (raw[0].toInt() and 0xfe) == 0xfc) {
                return true
            }
            return false
        }

        private fun validateHeader(name: String, value: String) {
            if (name.length > 128 || value.length > 4096 ||
                name.any { it.isISOControl() || it == ':' || it.isWhitespace() } ||
                value.any { it == '\r' || it == '\n' || it == '\u0000' }
            ) {
                throw WebRequestException("INVALID_ARGUMENT", "Request header name or value containing invalid characters")
            }
        }

        private fun isSensitiveHeader(name: String): Boolean {
            val lower = name.lowercase(Locale.ROOT)
            return lower == "authorization" || lower == "proxy-authorization" ||
                lower == "cookie" || lower == "x-api-key" || lower == "api-key" ||
                "token" in lower || "secret" in lower || "key" in lower
        }
    }
}
