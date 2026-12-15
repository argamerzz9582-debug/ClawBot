package com.clawbot.ai.media

import com.clawbot.ai.baselib.account.AccountApiException
import com.clawbot.ai.baselib.account.AccountCredentialStorageException
import com.clawbot.ai.baselib.account.AccountNotAuthenticatedException
import com.clawbot.ai.baselib.account.AiAccessMode
import com.clawbot.ai.baselib.account.AiRequestAccess
import com.clawbot.ai.baselib.account.ClawBotAccount
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.Response

internal data class PlatformGatewayCredentials(
    val gatewayBaseUrl: String,
    val bearerToken: String,
)

internal data class PlatformGatewayError(
    val code: String?,
    val message: String?,
)

internal class PlatformGatewayException(
    val statusCode: Int?,
    val errorCode: String?,
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)

/** Executes an official gateway request and refreshes the account token once on 401. */
internal class PlatformMediaGatewayExecutor(
    private val executeRequest: suspend (Request) -> Response,
    private val accessProvider: () -> AiRequestAccess = ClawBotAccount::currentAiRequestAccess,
    private val refreshSession: suspend () -> Unit = {
        ClawBotAccount.repository().refreshSession()
    },
) {
    suspend fun execute(requestFactory: (PlatformGatewayCredentials) -> Request): Response {
        val first = executeRequest(requestFactory(requireCredentials(accessProvider())))
        if (first.code != 401) {
            return first
        }
        first.close()
        try {
            refreshSession()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            throw refreshFailure(error)
        }
        return executeRequest(requestFactory(requireCredentials(accessProvider())))
    }

    private fun refreshFailure(error: Throwable): PlatformGatewayException {
        val sessionIsInvalid = error is AccountNotAuthenticatedException ||
            (error is AccountApiException && (
                error.statusCode == 401 ||
                    error.errorCode.equals("invalid_refresh_token", ignoreCase = true)
                ))
        if (sessionIsInvalid) {
            return PlatformGatewayException(
                statusCode = 401,
                errorCode = "invalid_access_token",
                message = "The login status has expired, please log in again",
                cause = error,
            )
        }
        if (error is AccountCredentialStorageException) {
            return PlatformGatewayException(
                statusCode = null,
                errorCode = "account_credential_storage_unavailable",
                message = "The login certificate cannot be read for a while, please restart the application and try again.",
                cause = error,
            )
        }
        return PlatformGatewayException(
            statusCode = null,
            errorCode = "account_refresh_failed",
            message = "The login status cannot be verified for a while, please check the network and try again",
            cause = error,
        )
    }

    private fun requireCredentials(access: AiRequestAccess): PlatformGatewayCredentials {
        if (access.mode != AiAccessMode.PLATFORM || !access.usesPlatform) {
            throw PlatformGatewayException(
                statusCode = null,
                errorCode = "platform_unavailable",
                message = access.unavailableReason ?: "Platform AI is currently unavailable",
            )
        }
        val gateway = access.platformGatewayUrl?.trim()?.trimEnd('/').orEmpty()
        val parsed = gateway.toHttpUrlOrNull()
        if (parsed == null || !parsed.isHttps) {
            throw PlatformGatewayException(
                statusCode = null,
                errorCode = "invalid_gateway_url",
                message = "The official AI gateway address is invalid",
            )
        }
        val token = access.bearerToken?.trim().orEmpty()
        if (token.isEmpty()) {
            throw PlatformGatewayException(
                statusCode = 401,
                errorCode = "invalid_access_token",
                message = "The login status has expired, please log in again",
            )
        }
        return PlatformGatewayCredentials(gateway, token)
    }
}

internal object PlatformMediaProtocol {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun endpoint(credentials: PlatformGatewayCredentials, path: String): String {
        require(path.startsWith('/')) { "gateway path must start with /" }
        return credentials.gatewayBaseUrl + path
    }

    fun parseErrorEnvelope(bytes: ByteArray): PlatformGatewayError? {
        if (bytes.isEmpty()) return null
        val text = bytes.toString(Charsets.UTF_8).trim()
        if (!text.startsWith('{')) return null
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: return null
        val error = root["error"]
        if (error == null) {
            val success = (root["success"] as? JsonPrimitive)?.booleanOrNull
            if (success != false) return null
            return PlatformGatewayError(
                code = root["code"].primitiveContent(),
                message = root["message"].primitiveContent(),
            )
        }
        return when (error) {
            is JsonObject -> PlatformGatewayError(
                code = error["code"].primitiveContent(),
                message = error["message"].primitiveContent(),
            )
            is JsonPrimitive -> PlatformGatewayError(
                code = null,
                message = error.contentOrNull,
            )
            else -> PlatformGatewayError(code = null, message = null)
        }
    }

    fun requireSuccessfulResponse(statusCode: Int, bytes: ByteArray) {
        val error = parseErrorEnvelope(bytes)
        if (statusCode in 200..299 && error == null) {
            return
        }
        val code = error?.code?.trim()?.takeIf(String::isNotEmpty)
        throw PlatformGatewayException(
            statusCode = statusCode,
            errorCode = code,
            message = userMessage(statusCode, code),
        )
    }

    fun readBodyLimited(response: Response, maxBytes: Long): ByteArray {
        require(maxBytes > 0) { "maxBytes must be positive" }
        val body = response.body ?: return ByteArray(0)
        val declared = body.contentLength()
        if (declared > maxBytes) {
            throw responseTooLarge(maxBytes)
        }
        body.byteStream().use { input ->
            val output = ByteArrayOutputStream(
                declared.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: 8192
            )
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > maxBytes) {
                    throw responseTooLarge(maxBytes)
                }
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }
    }

    private fun userMessage(statusCode: Int, code: String?): String {
        stableUserMessageForErrorCode(code)?.let { return it }
        return when (code?.lowercase()) {
            "invalid_access_token" -> "The login status has expired, please log in again"
            "account_credential_storage_unavailable" -> "The login certificate cannot be read for a while, please restart the application and try again."
            "account_refresh_failed" -> "The login status cannot be verified for a while, please check the network and try again"
            "access_denied" -> "The current official model or interface is not available"
            else -> when (statusCode) {
                401 -> "The login status has expired, please log in again"
                403 -> "The current official model or interface is not available"
                413 -> "The media file is too large, please reduce the retry"
                429 -> "Request too often, please try again later"
                in 400..499 -> "The official AI request parameter is invalid"
                else -> "Official AI services are temporarily unavailable, please try again later"
            }
        }
    }

    fun stableUserMessageForErrorCode(code: String?): String? =
        when (code?.trim()?.lowercase()) {
            "insufficient_energy", "insufficient_quota", "insufficient_platform_quota",
            "quota_exceeded", "quota_exhausted" ->
                "Platform quota is insufficient, please recharge or switch BYOK"
            "quota_service_unavailable", "platform_quota_service_unavailable" ->
                "The platform credit service is temporarily unavailable, please try again later"
            "platform_pricing_unavailable", "platform_model_pricing_unavailable" ->
                "Platform billing configuration is temporarily unavailable, please try again later"
            "platform_model_service_unavailable" ->
                "The official model service is temporarily unavailable, please try again later."
            else -> null
        }

    private fun responseTooLarge(maxBytes: Long): PlatformGatewayException =
        PlatformGatewayException(
            statusCode = null,
            errorCode = "response_too_large",
            message = "Official AI returned too large media files (up to ${maxBytes / (1024 * 1024)} MB)",
        )

    private fun kotlinx.serialization.json.JsonElement?.primitiveContent(): String? =
        runCatching { this?.jsonPrimitive?.contentOrNull }.getOrNull()
}

internal suspend fun Call.awaitResponse(): Response =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, error: IOException) {
                if (!continuation.isCompleted) {
                    continuation.resumeWithException(error)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isCompleted) {
                    response.close()
                } else {
                    continuation.resume(response)
                }
            }
        })
    }
