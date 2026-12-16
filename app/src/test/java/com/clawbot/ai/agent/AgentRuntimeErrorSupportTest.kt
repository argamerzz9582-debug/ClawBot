package com.clawbot.ai.agent

import java.security.cert.CertPathValidatorException
import javax.net.ssl.SSLHandshakeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentRuntimeErrorSupportTest {
    private companion object {
        const val TEST_FAILURE = "\u6d4b\u8bd5\u5931\u8d25"
    }

    @Test
    fun `identity admission errors retain their actionable kind across ACP`() {
        val missing = runCatching {
            AgentConversationModePolicy.resolveHarness("agent", null, null, null, "clawbot-acp")
        }.exceptionOrNull()!!
        val conflict = runCatching {
            AgentConversationModePolicy.resolveHarness("agent", null, "clawbot-acp", "codex-acp", "clawbot-acp")
        }.exceptionOrNull()!!
        for ((error, kind) in listOf(missing to "agent_identity_required", conflict to "agent_owner_conflict")) {
            val wrapped = IllegalStateException("ACP admission failed", error)
            assertEquals(kind, AgentRuntimeErrorSupport.failureKind(wrapped))
            val outgoing = AgentRuntimeErrorSupport.acpPromptFailure("Admission failed", wrapped)
            val incoming = com.agentclientprotocol.protocol.JsonRpcException(
                outgoing.code, outgoing.message,
                kotlinx.serialization.json.Json.parseToJsonElement(outgoing.data.toString()),
            )
            assertEquals(kind, AgentRuntimeErrorSupport.failureKind(incoming))
            assertTrue(AgentRuntimeErrorSupport.userFacingMessage(incoming).orEmpty().contains("conversation"))
        }
    }

    @Test
    fun `harness upgrade requirement survives launch wrapping and ACP serialization`() {
        val error = IllegalStateException(
            "Failed to initialize ACP agent OpenCode",
            AgentRuntimeUpgradeRequiredException("OpenCode"),
        )
        assertEquals("harness_upgrade_required", AgentRuntimeErrorSupport.failureKind(error))
        assertEquals(
            "This assistant runtime needs an upgrade. Update or reinstall it in Agent settings.",
            AgentRuntimeErrorSupport.userFacingMessage(error),
        )
        val outgoing = AgentRuntimeErrorSupport.acpPromptFailure("Upgrade required", error)
        val incoming = com.agentclientprotocol.protocol.JsonRpcException(
            outgoing.code, outgoing.message,
            kotlinx.serialization.json.Json.parseToJsonElement(outgoing.data.toString()),
        )
        assertEquals("harness_upgrade_required", AgentRuntimeErrorSupport.failureKind(incoming))
        assertEquals(AgentRuntimeErrorSupport.userFacingMessage(error), AgentRuntimeErrorSupport.userFacingMessage(incoming))
        assertNull(AgentRuntimeErrorSupport.failureKind(IllegalStateException("A file says runtime needs an upgrade")))
    }

    @Test fun `structured provider failures do not depend on message language`() {
        for ((status, code, kind) in listOf(
            Triple(401, "unknown", "provider_authentication_failed"),
            Triple(403, "permission_denied", "provider_request_rejected"),
            Triple(503, "server_error", "provider_service_unavailable"),
            Triple(404, "model_not_found", "provider_model_unavailable"),
        )) {
            for (failure in listOf(
                AgentProviderStreamException(status, code, TEST_FAILURE),
                AgentStreamRequestException(status, TEST_FAILURE, """{"error":{"code":"$code"}}"""),
            )) {
                assertEquals(kind, AgentRuntimeErrorSupport.failureKind(failure))
                val outgoing = AgentRuntimeErrorSupport.acpPromptFailure(TEST_FAILURE, failure)
                val incoming = com.agentclientprotocol.protocol.JsonRpcException(outgoing.code, outgoing.message,
                    kotlinx.serialization.json.Json.parseToJsonElement(outgoing.data.toString()))
                assertEquals(kind, AgentRuntimeErrorSupport.failureKind(incoming))
                assertEquals(TEST_FAILURE, incoming.message)
                assertEquals(setOf("failureKind"), (incoming.data as kotlinx.serialization.json.JsonObject).keys)
            }
        }
    }

    @Test
    fun `provider quota rate and unspecified request limits stay distinct`() {
        for ((code, expected) in listOf(
            "insufficient_quota" to "provider_quota_exceeded",
            "rate_limit_exceeded" to "provider_rate_limited",
            "unknown" to "provider_request_limited",
        )) {
            val http = AgentStreamRequestException(429, "limited", """{"error":{"code":"$code","message":"limited"}}""")
            assertEquals(expected, AgentRuntimeErrorSupport.failureKind(http))
            val accumulator = AgentLlmStreamAccumulator(json = kotlinx.serialization.json.Json)
            accumulator.consume("""{"error":{"code":"$code","message":"limited"},"status_code":429}""")
            val failure = runCatching { accumulator.buildTurn() }.exceptionOrNull()!!
            assertEquals(expected, AgentRuntimeErrorSupport.failureKind(IllegalStateException("outer", failure)))
            assertTrue(AgentRuntimeErrorSupport.userFacingMessage(failure) != null)
        }
        assertNull(AgentRuntimeErrorSupport.failureKind(IllegalStateException("A file mentions insufficient_quota")))
    }

    @Test
    fun requestTimeoutDoesNotClaimMissingCredentialsOrEmptyModels() {
        val error = IllegalStateException("model fetch failed", java.net.SocketTimeoutException("timeout"))
        assertEquals("provider_request_timeout", AgentRuntimeErrorSupport.failureKind(error))
        assertTrue(AgentRuntimeErrorSupport.userFacingMessage(error)!!.contains("Provider request timed out"))
    }
    @Test
    fun authenticationFailureIsNotReportedAsMissingModel() {
        for (message in listOf("\u83b7\u53d6\u6a21\u578b\u5217\u8868\u5931\u8d25 (401)\uff1aInvalid API Key",
            "AuthenticationError: OpenAIException \u8eab\u4efd\u9a8c\u8bc1\u5931\u8d25\u3002Error happened to model=GLM-4.5-Air")) {
            val error = IllegalStateException(message)
            assertEquals("provider_authentication_failed", AgentRuntimeErrorSupport.failureKind(error))
            assertTrue(AgentRuntimeErrorSupport.userFacingMessage(error)!!.contains("authentication failed"))
        }
    }
    @Test
    fun `incomplete call diagnostic never invents a retry`() {
        val message = AgentRuntimeErrorSupport.userFacingMessage(AgentIncompleteToolCallException(0)).orEmpty()
        assertTrue(message.contains("incomplete tool call"))
        assertTrue(!message.contains("retried automatically"))
    }

    @Test
    fun `upstream invalid model failure explains model selection without a cache refresh`() {
        val error = IllegalStateException("chat completion stream request failed(404): NotFoundError: OpenAIException - Invalid model.Error happened to model=GLM-5")
        assertEquals("provider_model_unavailable", AgentRuntimeErrorSupport.failureKind(error))
        assertTrue(AgentRuntimeErrorSupport.userFacingMessage(error).orEmpty().contains("choose an available model"))
        assertTrue(!AgentRuntimeErrorSupport.userFacingMessage(error).orEmpty().contains("refresh"))
    }

    @Test
    fun `provider connection abort identifies an interrupted response`() {
        val error = AgentStreamRequestException(200, "Software caused connection abort", null)
        assertEquals("provider_stream_interrupted", AgentRuntimeErrorSupport.failureKind(error))
        assertTrue(AgentRuntimeErrorSupport.userFacingMessage(error).orEmpty().contains("connection was interrupted"))
    }

    @Test
    fun `certificate chain failures explain the device clock and preserve tls`() {
        val handshake = SSLHandshakeException("handshake failed").apply {
            initCause(
                CertPathValidatorException(
                    "Trust anchor for certification path not found"
                )
            )
        }
        val error = IllegalStateException("Chain validation failed", handshake)

        val message = AgentRuntimeErrorSupport.userFacingMessage(error)

        assertTrue(message.orEmpty().contains("automatic date and time"))
        assertTrue(message.orEmpty().contains("will not disable certificate verification"))
        assertEquals(
            AgentRuntimeErrorSupport.PROVIDER_TLS_CERTIFICATE_FAILURE,
            AgentRuntimeErrorSupport.failureKind(error)
        )
    }

    @Test
    fun `ordinary acp failures are not relabeled as certificate failures`() {
        val error = IllegalStateException("ACP session is already active")

        assertNull(AgentRuntimeErrorSupport.userFacingMessage(error))
        assertNull(AgentRuntimeErrorSupport.failureKind(error))
    }

    @Test
    fun `provider stream idle timeout maps to a recoverable provider message`() {
        val error = AgentStreamIdleTimeoutException(90_000L)

        assertEquals(
            AgentRuntimeErrorSupport.PROVIDER_STREAM_IDLE_TIMEOUT,
            AgentRuntimeErrorSupport.failureKind(error)
        )
        assertTrue(
            AgentRuntimeErrorSupport.userFacingMessage(error)
                .orEmpty()
                .contains("stopped sending stream updates")
        )
    }

    @Test
    fun `provider readiness failures get actionable boundary kinds`() {
        val error = IllegalStateException(
            "Agent Provider is not bound to scene.dispatch.model."
        )

        assertEquals(
            AgentRuntimeErrorSupport.PROVIDER_NOT_BOUND,
            AgentRuntimeErrorSupport.failureKind(error)
        )
        assertTrue(
            AgentRuntimeErrorSupport.userFacingMessage(error)
                .orEmpty()
                .contains("Dispatch Model")
        )
    }

    @Test
    fun `provider binding error names the Agent scene and explains the boundary`() {
        val message = AgentRuntimeErrorSupport.userFacingMessage(
            IllegalStateException(
                "Agent Provider is not bound to scene.dispatch.model."
            )
        ).orEmpty()

        assertTrue(message.contains("scene.dispatch.model"))
        assertTrue(message.contains("Harness installation does not require this binding"))
    }

    @Test
    fun `clawbot missing verified binding maps to provider not bound`() {
        val error = IllegalStateException(
            "No verified Provider/model binding for ClawBot ACP. " +
                "Select a model in scene.dispatch.model and retry."
        )

        assertEquals(
            AgentRuntimeErrorSupport.PROVIDER_NOT_BOUND,
            AgentRuntimeErrorSupport.failureKind(error)
        )
    }

    @Test
    fun `incomplete provider tool calls get an actionable boundary error`() {
        val error = IllegalStateException(
            "stream parsing failed",
            AgentIncompleteToolCallException(toolCallIndex = 1)
        )

        val message = AgentRuntimeErrorSupport.userFacingMessage(error).orEmpty()

        assertEquals(
            AgentRuntimeErrorSupport.PROVIDER_TOOL_CALL_INCOMPLETE,
            AgentRuntimeErrorSupport.failureKind(error)
        )
        assertTrue(message.contains("tool call"))
        assertTrue(message.contains("Provider"))
        assertTrue(!message.contains("missing function.name"))
    }

    @Test
    fun `harness preparation does not turn another switch into a wait`() {
        val error = IllegalStateException(
            "Harness preparation is already running for kimi-code-acp. " +
                "Wait for that installation to finish before starting another unprepared Harness."
        )

        assertEquals(
            AgentRuntimeErrorSupport.HARNESS_PREPARATION_IN_PROGRESS,
            AgentRuntimeErrorSupport.failureKind(error)
        )
        assertTrue(
            AgentRuntimeErrorSupport.userFacingMessage(error)
                .orEmpty()
                .contains("will not wait")
        )
    }

    @Test
    fun `missing official harness profile points to preparation instead of raw stderr`() {
        val error = IllegalStateException(
            "agent: profile \"acp\" does not exist"
        )

        assertEquals(
            AgentRuntimeErrorSupport.HARNESS_PROFILE_MISSING,
            AgentRuntimeErrorSupport.failureKind(error)
        )
        assertTrue(
            AgentRuntimeErrorSupport.userFacingMessage(error)
                .orEmpty()
                .contains("official ACP profile")
        )
    }

    @Test
    fun `Na failure kinds survive the boundary without exposing messages`() {
        val cause = java.io.IOException("https://secret.invalid/?token=raw-secret")
        val error = com.clawbot.ai.agent.runtime.NaRuntimeException(
            "na_connection_failed", "session_create", cause = cause,
        )
        val detail = AgentRuntimeErrorSupport.boundaryFailureDetails("session/new", error)
        assertEquals("na_connection_failed", detail["failureKind"])
        assertEquals("session/new", detail["method"])
        assertEquals("session_create", detail["phase"])
        assertEquals("java.io.IOException", detail["causeType"])
        assertTrue(!detail.toString().contains("raw-secret"))
        assertTrue(!detail.toString().contains("secret.invalid"))
        assertTrue(AgentRuntimeErrorSupport.userFacingMessage(error).orEmpty().contains("Na"))
        val outgoing = AgentRuntimeErrorSupport.acpPromptFailure("Safe failure", error)
        val incoming = com.agentclientprotocol.protocol.JsonRpcException(
            outgoing.code, outgoing.message,
            kotlinx.serialization.json.Json.parseToJsonElement(outgoing.data.toString()),
        )
        assertEquals("na_connection_failed", AgentRuntimeErrorSupport.failureKind(incoming))
        assertEquals(AgentRuntimeErrorSupport.userFacingMessage(error), AgentRuntimeErrorSupport.userFacingMessage(incoming))
    }

    @Test
    fun `Na http diagnostics keep status and only app-owned fields`() {
        val error = com.clawbot.ai.agent.runtime.naHttpFailure(503, "message_admission")
        val detail = AgentRuntimeErrorSupport.boundaryFailureDetails("session/prompt", error)
        assertEquals(503, detail["httpStatus"])
        assertEquals("message_admission", detail["phase"])
        assertEquals("na_service_unavailable", detail["failureKind"])
        val unknown = AgentRuntimeErrorSupport.boundaryFailureDetails(
            "Bearer raw-secret", IllegalStateException("token=raw-secret"),
        )
        assertEquals("other", unknown["method"])
        assertTrue(!unknown.toString().contains("raw-secret"))
    }

    @Test
    fun `diagnostic messages redact credentials without truncating the provider detail`() {
        val error = IllegalStateException(
            "request failed Bearer abc.def token=secret-value " + "x".repeat(500)
        )

        val diagnostic = AgentRuntimeErrorSupport.safeDiagnosticMessage(error)

        assertTrue(diagnostic.length > 300)
        assertTrue(!diagnostic.contains("abc.def"))
        assertTrue(!diagnostic.contains("secret-value"))
    }
}
