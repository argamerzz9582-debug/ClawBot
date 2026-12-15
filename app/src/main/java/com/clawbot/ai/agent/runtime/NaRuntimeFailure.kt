package com.clawbot.ai.agent.runtime

import com.clawbot.ai.baselib.account.AccountApiException
import com.clawbot.ai.baselib.account.AccountNotAuthenticatedException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlinx.coroutines.CancellationException

/** Safe diagnostic vocabulary at the existing Na request boundary. */
internal interface NaRuntimeFailure {
    val failureKind: String
    val statusCode: Int?
    val phase: String?
}

internal val naRuntimeFailureKinds = setOf(
    "na_connection_failed", "na_request_timeout", "na_tls_certificate_failure",
    "na_authentication_required", "na_permission_denied", "na_connection_changed",
    "na_owner_conflict", "na_service_unavailable", "na_rate_limited",
    "na_request_rejected", "na_response_invalid", "na_admission_unconfirmed",
)

internal val naRuntimeFailurePhases = setOf(
    "connection", "session_create", "session_load", "message_admission", "run_read",
    "attachment_upload", "request", "response", "status",
)

internal class NaRuntimeException(
    override val failureKind: String,
    override val phase: String? = null,
    override val statusCode: Int? = null,
    cause: Throwable? = null,
) : IllegalStateException(naRuntimeFailureMessage(failureKind), cause), NaRuntimeFailure {
    init {
        require(failureKind in naRuntimeFailureKinds) { "Unknown Na failure kind" }
        require(phase == null || phase in naRuntimeFailurePhases) { "Unknown Na request phase" }
        require(statusCode == null || statusCode in 100..599) { "Invalid HTTP status" }
    }
}

internal fun naHttpFailure(
    statusCode: Int,
    phase: String,
    cause: Throwable? = null,
): NaRuntimeException = NaRuntimeException(
    failureKind = when (statusCode) {
        401 -> "na_authentication_required"
        403 -> "na_permission_denied"
        408 -> "na_request_timeout"
        429 -> "na_rate_limited"
        in 500..599 -> "na_service_unavailable"
        else -> "na_request_rejected"
    },
    phase = phase,
    statusCode = statusCode,
    cause = cause,
)

/** Classification does not retry a request or change its logical turn. */
internal fun naConnectionFailure(error: Throwable, phase: String): Throwable {
    if (error is CancellationException || error is NaRuntimeFailure) return error
    val causes = generateSequence(error) { it.cause }.take(16).toList()
    if (causes.any { it is CancellationException || it is NaRuntimeFailure }) return error
    causes.filterIsInstance<AccountApiException>().firstOrNull()?.let {
        return naHttpFailure(it.statusCode, phase, cause = error)
    }
    val kind = when {
        causes.any { it is AccountNotAuthenticatedException } -> "na_authentication_required"
        causes.any { it is SSLHandshakeException || it is SSLPeerUnverifiedException ||
            it is CertificateException || it is CertPathValidatorException } -> "na_tls_certificate_failure"
        causes.any { it is SocketTimeoutException ||
            (it is InterruptedIOException && it.message?.equals("timeout", ignoreCase = true) == true) } -> "na_request_timeout"
        causes.any { it is IOException } -> "na_connection_failed"
        else -> return error
    }
    return NaRuntimeException(kind, phase, cause = error)
}

internal fun naRuntimeFailureMessage(kind: String): String = when (kind) {
    "na_connection_failed" -> "Could not connect to Na. Check your connection and try again."
    "na_request_timeout" -> "The connection to Na timed out. Try again shortly."
    "na_tls_certificate_failure" -> "Could not verify the secure connection to Na. Check your network and device time."
    "na_authentication_required" -> "The Na connection is no longer authenticated. Sign in again or check the connection settings."
    "na_permission_denied" -> "Your account does not have permission for this Na action. Check its authorization."
    "na_connection_changed" -> "The Na connection changed. Reopen this conversation."
    "na_owner_conflict" -> "This Na conversation belongs to another account or connection. Switch back or start a new conversation."
    "na_service_unavailable" -> "Na is temporarily unavailable. Try again later."
    "na_rate_limited" -> "Na is rate limiting requests. Try again later."
    "na_request_rejected" -> "Na did not accept this request. Reopen the conversation and try again."
    "na_response_invalid" -> "Na returned an invalid response. Try again later."
    "na_admission_unconfirmed" -> "It is not yet confirmed whether Na accepted this request. Reopen the conversation to check its status."
    else -> "The Na action could not be completed. Try again."
}
