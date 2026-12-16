package com.clawbot.ai.baselib.shizuku

import com.clawbot.ai.baselib.privileged.PrivilegedRequest
import com.clawbot.ai.baselib.privileged.PrivilegedResult
import com.clawbot.ai.baselib.privileged.PrivilegedProcessRunner
import com.clawbot.ai.baselib.privileged.PrivilegedProvider
import com.clawbot.ai.baselib.privileged.PrivilegedCommandExecutor

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import kotlinx.serialization.json.Json

@Keep
class ClawBotPrivilegedUserService() : IClawBotPrivilegedUserService.Stub() {

    private val backend = when (android.os.Process.myUid()) {
        0 -> ShizukuBackend.ROOT
        2000 -> ShizukuBackend.ADB
        else -> ShizukuBackend.NONE
    }
    private val executor = PrivilegedCommandExecutor(backend, PrivilegedProvider.SHIZUKU, PrivilegedProcessRunner())

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Suppress("unused")
    @Keep
    constructor(context: Context) : this() {
        Log.d(TAG, "Privileged user service created with context: $context")
    }

    override fun execute(requestJson: String?): String {
        val result = runCatching {
            val request = json.decodeFromString(PrivilegedRequest.serializer(), requestJson.orEmpty())
            executor.execute(request)
        }.getOrElse { error ->
            if (error is InterruptedException) Thread.interrupted()
            PrivilegedResult(
                requestId = "",
                action = "",
                success = false,
                code = "service_error",
                message = error.message ?: "Privileged service failed.",
                backend = backend
            )
        }
        // The Binder thread will reuse, and the request cancellation will not bring the interrupt flag into the next call.
        Thread.interrupted()
        return json.encodeToString(PrivilegedResult.serializer(), result)
    }

    override fun cancel(requestId: String?) {
        requestId?.let { executor.cancel(it) }
    }

    override fun destroy() {
        Log.i(TAG, "Privileged user service destroy requested")
        runCatching { executor.shutdown() }
        System.exit(0)
    }

    private companion object {
        private const val TAG = "ClawBotPrivilegedSvc"
    }
}
