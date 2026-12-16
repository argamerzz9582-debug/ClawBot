package com.clawbot.ai.ui.channel

import com.clawbot.ai.baselib.http.OkHttpManager
import com.clawbot.ai.baselib.util.ClawBotLog
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

class HttpChannel {

    val CHANNEL_NAME = "com.clawbot.ai/network"
    private val TAG = "HttpChannel"
    private var channel: MethodChannel? = null
    private var mainJob:CoroutineScope= CoroutineScope(SupervisorJob()+Dispatchers.IO)

    fun setChannel(flutterEngine: FlutterEngine) {
        channel = MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            CHANNEL_NAME
        )
        channel?.setMethodCallHandler { call, result ->
            when (call.method) {
                "sendRequest" -> {
                    handleSendRequest( call, result)
                }

                else -> {
                    result.notImplemented()
                }
            }
        }
    }

    private fun handleSendRequest(
        call: MethodCall,
        result: MethodChannel.Result
    ) {
        try {
            val arguments = call.arguments as? Map<*, *>
            val url = arguments?.get("url") as? String
            val method = arguments?.get("method") as? String ?: "GET"
            val headers = arguments?.get("headers") as? Map<*, *>
            val params = arguments?.get("params") as? Map<*, *>
            val body = arguments?.get("body") as? String

            val filePaths = arguments?.get("filePaths") as? List<*>

            if (url.isNullOrEmpty()) {
                result.error("INVALID_URL", "URL is required", null)
                return
            }

            // Executing a network request in an IO thread
            mainJob.launch(Dispatchers.IO) {
                try {
                    val request = buildRequest(
                        url,
                        method,
                        headers,
                        params,
                        body,
                        filePaths
                    )
                    val response = OkHttpManager.enqueue(request)

                    val responseBody = response.body?.string()
                    val responseHeaders = mutableMapOf<String, String>()
                    response.headers.forEach { (name, value) ->
                        responseHeaders[name] = value
                    }

                    val responseMap = mapOf(
                        "statusCode" to response.code,
                        "body" to responseBody,
                        "headers" to responseHeaders
                    )

                    withContext(Dispatchers.Main) {
                        result.success(responseMap)
                    }
                } catch (e: Exception) {
                    ClawBotLog.e(TAG, "Network request failed", e)
                    withContext(Dispatchers.Main) {
                        result.error("NETWORK_ERROR", e.message, e.toString())
                    }
                }
            }
        } catch (e: Exception) {
            ClawBotLog.e(TAG, "Failed to parse request parameters", e)
            result.error("INVALID_PARAMETERS", e.message, e.toString())
        }
    }

    private fun buildRequest(
        url: String,
        method: String,
        headers: Map<*, *>?,
        params: Map<*, *>?,
        body: String?,
        filePaths: List<*>?
    ): Request {
        val builder = OkHttpManager.newBuilder()
            .url(url)

        // ✅ Processing file upload
        if (filePaths != null && filePaths.isNotEmpty() && isMultipartContent(headers)) {
            val multipartBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
            
            filePaths.forEach { path ->
                if (path is String) {
                    val file = File(path)
                    if (file.exists()) {
                        val requestBody = file.asRequestBody("image/*".toMediaTypeOrNull())
                        multipartBuilder.addFormDataPart(
                            "files",
                            file.name,
                            requestBody
                        )
                    }
                }
            }
            
            builder.setRequestBody(multipartBuilder.build())
            builder.post()
        } else {
            // Add request method
            when (method.uppercase()) {
                "GET" -> builder.get()
                "POST" -> builder.post()
                "PUT" -> builder.put()
                "DELETE" -> builder.delete()
                "PATCH" -> builder.patch()
            }

            // Add the request body
            if (body != null) {
                when {
                    isJsonContent(headers) -> builder.setJsonBody(body)
                    else -> builder.setRequestBody(
                        okhttp3.RequestBody.create(
                            "text/plain".toMediaTypeOrNull(),
                            body
                        )
                    )
                }
            }
        }

        // Add head information
        headers?.forEach { (key, value) ->
            if (key is String && value is String) {
                builder.addHeader(key, value)
            }
        }

        // Add query parameters
        params?.forEach { (key, value) ->
            if (key is String && value is String) {
                builder.addParam(key, value)
            }
        }

        return builder.build()
    }

    // ✅ Added: Check if it is a multipart request
    private fun isMultipartContent(headers: Map<*, *>?): Boolean {
        headers?.forEach { (key, value) ->
            if (key is String && value is String && key.equals("content-type", ignoreCase = true)) {
                return value.contains("multipart/form-data")
            }
        }
        return false
    }

    private fun isJsonContent(headers: Map<*, *>?): Boolean {
        headers?.forEach { (key, value) ->
            if (key is String && value is String && key.equals("content-type", ignoreCase = true)) {
                return value.contains("application/json")
            }
        }
        return false
    }

    fun clear() {
        channel?.setMethodCallHandler(null)
        channel = null
    }
}
